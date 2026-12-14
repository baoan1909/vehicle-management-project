package com.ban.vehicle_management.application.catalog.vehicletype.usecase;

import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import com.ban.vehicle_management.domain.catalog.revision.policy.CatalogRevisionPolicy;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.catalog.authorization.CatalogAccessGuard;
import com.ban.vehicle_management.application.catalog.vehicletype.model.VehicleTypeDeactivationImpact;
import com.ban.vehicle_management.application.catalog.vehicletype.port.in.VehicleTypePortIn;
import com.ban.vehicle_management.application.catalog.vehicletype.port.out.VehicleTypePortOut;
import com.ban.vehicle_management.domain.catalog.vehicletype.model.VehicleType;
import com.ban.vehicle_management.domain.catalog.vehicletype.policy.VehicleTypePolicy;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VehicleTypeUseCaseImpl implements VehicleTypePortIn {

    @Override
    @Transactional(readOnly = true)
    public List<VehicleType> getVehicleTypes(Boolean isActive, CatalogLifecycleStatus lifecycleStatus) {
        return getVehicleTypes(isActive).stream()
                .filter(item -> lifecycleStatus == null || item.getLifecycleStatus() == lifecycleStatus)
                .toList();
    }

    private static final String VEHICLE_TYPE_CREATE_ALL = "VEHICLE_TYPE_CREATE_ALL";
    private static final String VEHICLE_TYPE_READ_ALL = "VEHICLE_TYPE_READ_ALL";
    private static final String VEHICLE_TYPE_UPDATE_ALL = "VEHICLE_TYPE_UPDATE_ALL";
    private static final String VEHICLE_TYPE_DELETE_ALL = "VEHICLE_TYPE_DELETE_ALL";
    private static final String PARKING_SESSION_CHECK_IN_ALL = "PARKING_SESSION_CHECK_IN_ALL";
    private static final String PARKING_SESSION_CHECK_OUT_ALL = "PARKING_SESSION_CHECK_OUT_ALL";

    private final CurrentAccountPortIn currentAccountPortIn;
    private final VehicleTypePortOut vehicleTypePort;
    private final CatalogAccessGuard catalogAccessGuard;
    private final VehicleTypePolicy vehicleTypePolicy = new VehicleTypePolicy();

    public VehicleTypeUseCaseImpl(CurrentAccountPortIn currentAccountPortIn, VehicleTypePortOut vehicleTypePort,
                                  CatalogAccessGuard catalogAccessGuard) {
        this.currentAccountPortIn = currentAccountPortIn;
        this.vehicleTypePort = vehicleTypePort;
        this.catalogAccessGuard = catalogAccessGuard;
    }

    @Override
    @Transactional
    public VehicleType createVehicleType(VehicleType vehicleType) {
        return createVehicleType(vehicleType, null);
    }

    @Override
    @Transactional
    public VehicleType createVehicleType(VehicleType vehicleType, UUID parkingLotId) {
        currentAccountPortIn.requirePermission(VEHICLE_TYPE_CREATE_ALL);
        vehicleType.setLifecycleStatus(CatalogLifecycleStatus.DRAFT);
        vehicleTypePolicy.initialize(vehicleType);
        vehicleType.setOrganizationId(catalogAccessGuard.writableOrganizationId(parkingLotId));

        if (vehicleTypePort.existsByCodeInOrganization(vehicleType.getCode(), vehicleType.getOrganizationId())) {
            throw new ConflictException("Vehicle type code already exists");
        }

        vehicleType.setCanonicalVehicleTypeId(resolveCanonicalVehicleTypeId(vehicleType));
        vehicleType.setVehicleTypeId(UUID.randomUUID());
        return vehicleTypePort.save(vehicleType);
    }

    @Override
    @Transactional
    public VehicleType updateVehicleType(UUID vehicleTypeId, VehicleType vehicleType) {
        return updateVehicleType(vehicleTypeId, vehicleType, null);
    }

    @Override
    @Transactional
    public VehicleType updateVehicleType(UUID vehicleTypeId, VehicleType vehicleType, UUID parkingLotId) {
        return updateRevision(vehicleTypeId, vehicleType, parkingLotId, false);
    }

    @Override
    @Transactional
    public VehicleType applyRevision(UUID vehicleTypeId, VehicleType vehicleType, ApprovalRequest approval) {
        CatalogRevisionPolicy.requireTarget(approval, CatalogRevisionKind.VEHICLE_TYPE, vehicleTypeId);
        currentAccountPortIn.requirePermission("PARKING_SCOPE_PARTNER");
        return updateRevision(vehicleTypeId, vehicleType, null, true);
    }

    private VehicleType updateRevision(UUID vehicleTypeId, VehicleType vehicleType, UUID parkingLotId, boolean approvedRevision) {
        currentAccountPortIn.requirePermission(VEHICLE_TYPE_UPDATE_ALL);
        VehicleType existingVehicleType = lockWritableVehicleType(vehicleTypeId, parkingLotId);

        if (approvedRevision && !(existingVehicleType.getLifecycleStatus() == CatalogLifecycleStatus.ACTIVE)) {
            throw new ConflictException("Bản đang áp dụng đã thay đổi. Hãy tải lại danh sách.");
        }
        if (!approvedRevision && existingVehicleType.getLifecycleStatus() == CatalogLifecycleStatus.ACTIVE) {
            throw new ConflictException("Loại phương tiện đang áp dụng không thể chỉnh sửa. Hãy tạo bản nháp mới.");
        }

        if (!approvedRevision && vehicleType.getIsActive() != null
                && !vehicleType.getIsActive().equals(existingVehicleType.getIsActive())) {
            throw new BadRequestException("Use the dedicated vehicle type activation or deactivation action");
        }
        existingVehicleType.setCode(vehicleType.getCode());
        existingVehicleType.setName(vehicleType.getName());
        existingVehicleType.setDescription(vehicleType.getDescription());

        vehicleTypePolicy.initialize(existingVehicleType);

        if (vehicleTypePort.existsByCodeInOrganizationExcludingId(existingVehicleType.getCode(),
                existingVehicleType.getOrganizationId(), vehicleTypeId)) {
            throw new ConflictException("Vehicle type code already exists");
        }

        return vehicleTypePort.save(existingVehicleType);
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleType getVehicleTypeById(UUID vehicleTypeId) {
        currentAccountPortIn.requirePermission(VEHICLE_TYPE_READ_ALL);
        return findExistingVehicleType(vehicleTypeId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleType> getVehicleTypes(Boolean isActive) {
        requireCatalogReadForOperation();
        return vehicleTypePort.findAll(isActive, catalogAccessGuard.visibleOrganizationIds());
    }

    @Override
    @Transactional
    public void deleteVehicleType(UUID vehicleTypeId) {
        deactivateVehicleType(vehicleTypeId, false);
    }

    @Override
    @Transactional
    public void deactivateVehicleType(UUID vehicleTypeId, boolean cascadePriceRules) {
        currentAccountPortIn.requirePermission(VEHICLE_TYPE_DELETE_ALL);
        VehicleType existingVehicleType = lockWritableVehicleType(vehicleTypeId, null);
        if (existingVehicleType.getLifecycleStatus() == CatalogLifecycleStatus.INACTIVE) {
            return;
        }

        VehicleTypeDeactivationImpact impact = buildDeactivationImpact(vehicleTypeId);
        rejectOperationalBlockers(impact);
        if (impact.requiresPriceRuleCascade() && !cascadePriceRules) {
            throw new ConflictException("Vehicle type is used by active price rules; confirm cascading deactivation");
        }
        if (impact.requiresPriceRuleCascade()) {
            vehicleTypePort.deactivateActivePriceRules(vehicleTypeId);
        }
        vehicleTypePort.detachVehicleTypeFromZones(vehicleTypeId);

        vehicleTypePolicy.deactivate(existingVehicleType);
        vehicleTypePort.save(existingVehicleType);
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleTypeDeactivationImpact getDeactivationImpact(UUID vehicleTypeId) {
        currentAccountPortIn.requirePermission(VEHICLE_TYPE_UPDATE_ALL);
        findExistingVehicleType(vehicleTypeId);
        return buildDeactivationImpact(vehicleTypeId);
    }

    @Override
    @Transactional
    public VehicleType activateVehicleType(UUID vehicleTypeId) {
        currentAccountPortIn.requirePermission(VEHICLE_TYPE_UPDATE_ALL);
        VehicleType existingVehicleType = lockWritableVehicleType(vehicleTypeId, null);
        if (Boolean.TRUE.equals(existingVehicleType.getIsActive())) {
            return existingVehicleType;
        }

        vehicleTypePolicy.activate(existingVehicleType);
        existingVehicleType.setCanonicalVehicleTypeId(resolveCanonicalVehicleTypeId(existingVehicleType));
        if (vehicleTypePort.existsByCodeInOrganizationExcludingId(existingVehicleType.getCode(),
                existingVehicleType.getOrganizationId(), vehicleTypeId)) {
            throw new ConflictException("Vehicle type code already exists");
        }

        return vehicleTypePort.save(existingVehicleType);
    }

    private UUID resolveCanonicalVehicleTypeId(VehicleType vehicleType) {
        VehicleType canonical = (vehicleType.getCanonicalVehicleTypeId() == null
                ? vehicleTypePort.findCanonicalByCode(vehicleType.getCode())
                : vehicleTypePort.findById(vehicleType.getCanonicalVehicleTypeId()))
                .orElseThrow(() -> new BadRequestException("Select a supported canonical vehicle type"));
        VehicleType reference = vehicleTypePort.findCanonicalByCode(canonical.getCode())
                .filter(item -> item.getVehicleTypeId().equals(canonical.getVehicleTypeId()))
                .orElseThrow(() -> new BadRequestException("Canonical vehicle type must be an active system reference"));
        return reference.getVehicleTypeId();
    }

    private VehicleType findExistingVehicleType(UUID vehicleTypeId) {
        VehicleType vehicleType = vehicleTypePort.findById(vehicleTypeId)
                .orElseThrow(() -> new NotFoundException("Vehicle type not found"));
        catalogAccessGuard.ensureReadable(vehicleType.getOrganizationId());
        return vehicleType;
    }

    private void requireCatalogReadForOperation() {
        if (currentAccountPortIn.hasPermission(VEHICLE_TYPE_READ_ALL)
                || currentAccountPortIn.hasPermission(PARKING_SESSION_CHECK_IN_ALL)
                || currentAccountPortIn.hasPermission(PARKING_SESSION_CHECK_OUT_ALL)) {
            return;
        }

        currentAccountPortIn.requirePermission(VEHICLE_TYPE_READ_ALL);
    }

    private VehicleTypeDeactivationImpact buildDeactivationImpact(UUID vehicleTypeId) {
        return new VehicleTypeDeactivationImpact(
                vehicleTypePort.countActivePriceRules(vehicleTypeId),
                vehicleTypePort.countActiveCustomerVehicles(vehicleTypeId),
                vehicleTypePort.countServiceObligationSubscriptions(vehicleTypeId, LocalDate.now()),
                vehicleTypePort.countOpenParkingSessions(vehicleTypeId),
                vehicleTypePort.countAssignedZones(vehicleTypeId)
        );
    }

    private void rejectOperationalBlockers(VehicleTypeDeactivationImpact impact) {
        if (impact.activeSubscriptionCount() > 0) {
            throw new ConflictException("Vehicle type still has active or paid subscriptions");
        }
        if (impact.openParkingSessionCount() > 0) {
            throw new ConflictException("Vehicle type still has open parking sessions");
        }
    }

    private VehicleType lockWritableVehicleType(UUID id, UUID parkingLotId) {
        UUID organizationId = vehicleTypePort.findOrganizationIdById(id)
                .orElseThrow(() -> new NotFoundException("VehicleType not found"));
        if (parkingLotId == null) catalogAccessGuard.ensureWritable(organizationId);
        else catalogAccessGuard.ensureWritable(organizationId, parkingLotId);
        VehicleType item = vehicleTypePort.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("VehicleType not found"));
        if (!organizationId.equals(item.getOrganizationId())) {
            throw new ConflictException("Cấu hình đã thay đổi phạm vi. Hãy tải lại trước khi tiếp tục.");
        }
        return item;
    }
}

