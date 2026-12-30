package com.ban.vehicle_management.application.parking.zone.usecase;

import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.parking.availability.ParkingAvailabilityQuery;
import com.ban.vehicle_management.application.parking.realtime.ParkingRealtimeAfterCommit;
import com.ban.vehicle_management.application.parking.realtime.model.ParkingRealtimeEvent;
import com.ban.vehicle_management.application.parking.realtime.port.out.ParkingRealtimePublisherPortOut;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.parkinglevel.port.out.ParkingLevelPortOut;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.zone.port.in.ZonePortIn;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.domain.parking.parkinglevel.model.ParkingLevel;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.parking.zone.policy.ZonePolicy;
import com.ban.vehicle_management.domain.parking.availability.policy.ParkingAvailabilityPolicy;
import com.ban.vehicle_management.shared.enumeration.parking.LayoutStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.IdentifierGenerationUtils;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.Map;
import java.time.Instant;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ZoneUseCaseImpl implements ZonePortIn {
    private com.ban.vehicle_management.application.audit.auditlog.port.out.AuditLogPortOut configAudit;
    @Autowired
    public void setConfigAudit(com.ban.vehicle_management.application.audit.auditlog.port.out.AuditLogPortOut value) { configAudit = value; }
    private com.ban.vehicle_management.application.catalog.vehicletype.port.out.VehicleTypePortOut vehicleTypes;

    @org.springframework.beans.factory.annotation.Autowired
    public void setVehicleTypes(com.ban.vehicle_management.application.catalog.vehicletype.port.out.VehicleTypePortOut value) {
        vehicleTypes = value;
    }

    private final ZonePortOut zonePortOut;
    private final ParkingLotPortOut parkingLotPortOut;
    private final ParkingLevelPortOut parkingLevelPortOut;
    private final ParkingSpacePortOut parkingSpacePortOut;
    private final OrganizationAccessGuard organizationAccessGuard;
    private final CurrentAccountPortIn currentAccountPortIn;
    private final ParkingAvailabilityQuery availabilityQuery;
    private final ParkingRealtimePublisherPortOut parkingRealtimePublisher;
    private final ZonePolicy zonePolicy = new ZonePolicy();
    private final ParkingAvailabilityPolicy availabilityPolicy = new ParkingAvailabilityPolicy();

    @Autowired
    public ZoneUseCaseImpl(
            ZonePortOut zonePortOut,
            ParkingLotPortOut parkingLotPortOut,
            ParkingLevelPortOut parkingLevelPortOut,
            ParkingSpacePortOut parkingSpacePortOut,
            OrganizationAccessGuard organizationAccessGuard,
            CurrentAccountPortIn currentAccountPortIn,
            ParkingAvailabilityQuery availabilityQuery,
            ParkingRealtimePublisherPortOut parkingRealtimePublisher
    ) {
        this.zonePortOut = zonePortOut;
        this.parkingLotPortOut = parkingLotPortOut;
        this.parkingLevelPortOut = parkingLevelPortOut;
        this.parkingSpacePortOut = parkingSpacePortOut;
        this.organizationAccessGuard = organizationAccessGuard;
        this.currentAccountPortIn = currentAccountPortIn;
        this.availabilityQuery = availabilityQuery;
        this.parkingRealtimePublisher = parkingRealtimePublisher;
    }

    public ZoneUseCaseImpl(ZonePortOut zonePortOut, ParkingLotPortOut parkingLotPortOut,
            ParkingLevelPortOut parkingLevelPortOut, ParkingSpacePortOut parkingSpacePortOut,
            OrganizationAccessGuard organizationAccessGuard) {
        this(zonePortOut, parkingLotPortOut, parkingLevelPortOut, parkingSpacePortOut,
                organizationAccessGuard, null, null, null);
    }

    // Kept for focused legacy unit tests that exercise only the domain policy.
    public ZoneUseCaseImpl(ZonePortOut zonePortOut) {
        this(zonePortOut, null, null, null, null, null, null, null);
    }

    @Override
    @Transactional
    public Zone createZone(Zone zone) {
        ensureCanConfigureParkingLot(zone.getParkingLotId());
        UUID zoneId = UUID.randomUUID();
        zone.setZoneId(zoneId);
        zone.setCode(IdentifierGenerationUtils.generateZoneCode(zoneId));
        zonePolicy.initialize(zone);
        new com.ban.vehicle_management.domain.parking.zone.policy.ZoneVehicleCapacityPolicy()
                .configure(zone, zone, java.time.Instant.now());
        validateConfigurableParkingLot(zone.getParkingLotId());
        ensureLevelBelongsToParkingLot(zone.getParkingLotId(), zone.getParkingLevelId());
        normalizeAndValidateVehicleTypes(zone);
        validateTrackingModeCapacity(zone, null);

        if (zonePortOut.existsByParkingLotIdAndCode(zone.getParkingLotId(), zone.getCode())) {
            throw new ConflictException("Zone code already exists in this parking lot");
        }

        Zone saved = zonePortOut.save(zone);
        configurationChanged(saved, "CREATE_ZONE_VEHICLE_CAPACITY");
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Zone getZoneById(UUID zoneId) {
        Zone zone = findExistingZone(zoneId);
        if (zone.getVehicleTypeConfigurations() != null) {
            var impacts = new java.util.LinkedHashMap<UUID, com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleImpact>();
            zone.getVehicleTypeConfigurations().keySet().forEach(id -> impacts.put(id, zonePortOut.getVehicleImpact(zoneId, id)));
            zone.setVehicleTypeImpact(impacts);
        }
        return zone;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Zone> getZones(UUID parkingLotId, UUID vehicleTypeId, ZoneStatus status, String keyword) {
        ensureCanListParkingLotResources(parkingLotId);
        return zonePortOut.findAll(parkingLotId, vehicleTypeId, status, normalizeKeyword(keyword));
    }

    @Override
    @Transactional
    public Zone updateZone(UUID zoneId, Zone zone) {
        Zone existingZone = zonePortOut.findByIdForUpdate(zoneId).orElseGet(() -> getZoneById(zoneId));
        ensureCanConfigureParkingLot(existingZone.getParkingLotId());

        TrackingMode previousTrackingMode = existingZone.getTrackingMode();
        existingZone.setName(zone.getName());
        if (zone.getParkingLevelId() != null) {
            existingZone.setParkingLevelId(zone.getParkingLevelId());
        }
        if (zone.getTrackingMode() != null) {
            existingZone.setTrackingMode(zone.getTrackingMode());
        }
        if (existingZone.getTrackingMode() == TrackingMode.SPACE && zone.getCapacity() != null)
            existingZone.setCapacity(zone.getCapacity());

        zonePolicy.initialize(existingZone);
        new com.ban.vehicle_management.domain.parking.zone.policy.ZoneVehicleCapacityPolicy()
                .configure(existingZone, zone, java.time.Instant.now());
        ensureLevelBelongsToParkingLot(existingZone.getParkingLotId(), existingZone.getParkingLevelId());
        normalizeAndValidateVehicleTypes(existingZone);
        validateTrackingModeChange(existingZone, previousTrackingMode);
        validateCapacity(existingZone);
        validateTrackingModeCapacity(existingZone, previousTrackingMode);
        validateVehicleQuotas(existingZone);

        Zone saved = zonePortOut.save(existingZone);
        configurationChanged(saved, "UPDATE_ZONE_VEHICLE_CAPACITY");
        return saved;
    }

    private void configurationChanged(Zone zone, String action) {
        if (configAudit != null && currentAccountPortIn != null) {
            var audit = new com.ban.vehicle_management.domain.audit.auditlog.model.AuditLog();
            audit.setAuditLogId(UUID.randomUUID()); audit.setActorAccountId(currentAccountPortIn.getCurrentAccountIdOrThrow());
            audit.setAction(action); audit.setTargetSchema("parking"); audit.setTargetTable("zones"); audit.setTargetId(zone.getZoneId());
            audit.setNewData(Map.of("vehicleTypeConfigurations", zone.getVehicleTypeConfigurations(), "capacity", zone.getCapacity()));
            configAudit.save(audit);
        }
        if (parkingLotPortOut != null) parkingLotPortOut.findById(zone.getParkingLotId()).ifPresent(lot -> {
            int capacity = zonePortOut.findAll(zone.getParkingLotId(), null, null, null).stream()
                    .mapToInt(value -> value.getCapacity() == null ? 0 : value.getCapacity()).sum();
            lot.setTotalCapacity(capacity); parkingLotPortOut.save(lot);
        });
        if (parkingRealtimePublisher != null) ParkingRealtimeAfterCommit.publishAfterCommit(parkingRealtimePublisher,
                new ParkingRealtimeEvent("PARKING_AVAILABILITY_CHANGED", zone.getParkingLotId(), zone.getParkingLevelId(),
                        zone.getZoneId(), null, null, zone.getLayoutVersion(), Map.of("reason", "VEHICLE_CAPACITY_CONFIGURATION_CHANGED")));
    }

    @Override
    @Transactional
    public void deleteZone(UUID zoneId) {
        Zone existingZone = getZoneById(zoneId);
        ensureCanConfigureParkingLot(existingZone.getParkingLotId());

        if (existingZone.getStatus() == ZoneStatus.CLOSED) {
            return;
        }
        ensureNoActiveGates(zoneId);
        ensureNoOpenSessions(zoneId);

        zonePolicy.close(existingZone);
        zonePortOut.save(existingZone);
    }

    @Override
    @Transactional
    public Zone activateZone(UUID zoneId) {
        Zone existingZone = getZoneById(zoneId);
        ensureCanConfigureParkingLot(existingZone.getParkingLotId());

        validateConfigurableParkingLot(existingZone.getParkingLotId());
        normalizeAndValidateVehicleTypes(existingZone);

        zonePolicy.activate(existingZone);
        return zonePortOut.save(existingZone);
    }

    @Override
    @Transactional
    public Zone markZoneMaintenance(UUID zoneId) {
        Zone existingZone = getZoneById(zoneId);
        ensureCanConfigureParkingLot(existingZone.getParkingLotId());

        zonePolicy.markMaintenance(existingZone);
        return zonePortOut.save(existingZone);
    }

    @Override
    @Transactional
    public Zone closeZone(UUID zoneId) {
        Zone existingZone = getZoneById(zoneId);
        ensureCanConfigureParkingLot(existingZone.getParkingLotId());

        ensureNoActiveGates(zoneId);
        ensureNoOpenSessions(zoneId);

        zonePolicy.close(existingZone);
        return zonePortOut.save(existingZone);
    }

    @Override
    @Transactional
    public Zone updateUnavailableCapacity(UUID zoneId, Integer unavailableCapacity) {
        return updateUnavailableCapacity(zoneId, unavailableCapacity, null);
    }

    @Override
    @Transactional
    public Zone updateUnavailableCapacity(UUID zoneId, Integer unavailableCapacity, UUID vehicleTypeId) {
        if (currentAccountPortIn != null) {
            currentAccountPortIn.requirePermission("PARKING_SPACE_STATUS_UPDATE_ALL");
        }
        if (unavailableCapacity == null) {
            throw new BadRequestException("unavailableCapacity must not be null");
        }
        Zone zone = zonePortOut.findByIdForUpdate(zoneId)
                .orElseThrow(() -> new NotFoundException("Zone not found"));
        ensureCanOperateParkingLot(zone.getParkingLotId());
        if (zone.getTrackingMode() != TrackingMode.CAPACITY) {
            throw new BadRequestException("unavailableCapacity applies only to CAPACITY zones");
        }
        if (zone.getVehicleTypeConfigurations() != null && !zone.getVehicleTypeConfigurations().isEmpty()) {
            UUID selectedType = vehicleTypeId;
            if (selectedType == null && zone.getVehicleTypeConfigurations().size() == 1)
                selectedType = zone.getVehicleTypeConfigurations().keySet().iterator().next();
            var configuration = selectedType == null ? null : zone.getVehicleTypeConfigurations().get(selectedType);
            if (configuration == null) throw new BadRequestException("Vui lòng chọn loại xe cần điều chỉnh số lượng không sử dụng được.");
            if (configuration.getConfiguredCapacity() == null || unavailableCapacity < 0 || unavailableCapacity > configuration.getConfiguredCapacity())
                throw new BadRequestException("Số lượng không sử dụng được vượt hạn mức của loại xe.");
            configuration.setUnavailableCapacity(unavailableCapacity);
            validateVehicleQuotas(zone);
            zone.setUnavailableCapacity(zone.getVehicleTypeConfigurations().values().stream().mapToInt(c -> c.getUnavailableCapacity()).sum());
            return zonePortOut.save(zone);
        }
        if (availabilityQuery != null) {
            var current = availabilityQuery.get(zone, DateTimeUtils.toAppLocalDate(Instant.now()));
            availabilityPolicy.validateUnavailableCapacity(zone.getCapacity(), unavailableCapacity,
                    current.occupiedRegistered() + current.occupiedVisitor(),
                    availabilityQuery.maxCommittedCapacity(zone.getZoneId()));
        } else {
            availabilityPolicy.validateUnavailableCapacity(zone.getCapacity(), unavailableCapacity,
                    zonePortOut.countOpenSessions(zoneId), 0);
        }
        zone.setUnavailableCapacity(unavailableCapacity);
        Zone saved = zonePortOut.save(zone);
        if (availabilityQuery != null && parkingRealtimePublisher != null) {
            var value = availabilityQuery.get(saved, DateTimeUtils.toAppLocalDate(Instant.now()));
            ParkingRealtimeAfterCommit.publishAfterCommit(parkingRealtimePublisher,
                    new ParkingRealtimeEvent("PARKING_AVAILABILITY_CHANGED", saved.getParkingLotId(),
                            saved.getParkingLevelId(), saved.getZoneId(), null, null,
                            saved.getLayoutVersion(), Map.of(
                                    "physicalAvailable", String.valueOf(value.physicalAvailable()),
                                    "visitorAvailable", String.valueOf(value.visitorAvailable()),
                                    "occupiedRegistered", String.valueOf(value.occupiedRegistered()),
                                    "occupiedVisitor", String.valueOf(value.occupiedVisitor()),
                                    "subscriptionReserved", String.valueOf(value.subscriptionReserved()),
                                    "effectiveCapacity", String.valueOf(value.effectiveCapacity()))));
        }
        return saved;
    }

    private void validateConfigurableParkingLot(UUID parkingLotId) {
        if (!zonePortOut.existsConfigurableParkingLotById(parkingLotId)
                && !zonePortOut.existsActiveParkingLotById(parkingLotId)) {
            throw new NotFoundException("Configurable parking lot not found");
        }
    }

    private void validateVehicleType(UUID vehicleTypeId) {
        if (!zonePortOut.existsActiveVehicleTypeById(vehicleTypeId)) {
            throw new NotFoundException("Active vehicle type not found");
        }
    }

    private void validateCapacity(Zone zone) {
        long openSessions = zonePortOut.countOpenSessions(zone.getZoneId());
        if (zone.getCapacity() < openSessions) {
            throw new BadRequestException("capacity must not be less than current open sessions");
        }
    }

    /**
     * A zone must reference a level of the same parking lot. This application-layer
     * check runs before the {@code trg_zones_check_level_topology} database trigger
     * so callers receive a clear business error instead of a raw trigger failure.
     */
    private void ensureLevelBelongsToParkingLot(UUID parkingLotId, UUID parkingLevelId) {
        if (parkingLevelId == null || parkingLevelPortOut == null) {
            return;
        }
        ParkingLevel level = parkingLevelPortOut.findById(parkingLevelId)
                .orElseThrow(() -> new NotFoundException("Parking level not found"));
        if (!parkingLotId.equals(level.getParkingLotId())) {
            throw new BadRequestException("Zone level belongs to another parking lot");
        }
    }

    /**
     * Enforces tracking-mode capacity invariants without touching parking spaces,
     * allocations or sessions:
     * <ul>
     *   <li>CAPACITY: capacity is entered manually and must cover open sessions.</li>
     *   <li>SPACE: capacity must reflect the active spaces of the published layout;
     *   a new SPACE zone without a layout may keep capacity 0.</li>
     * </ul>
     * Unsafe mode transitions fail with 409 and a business message.
     */
    private void validateTrackingModeCapacity(Zone zone, TrackingMode previousTrackingMode) {
        if (zone.getTrackingMode() != TrackingMode.SPACE) {
            return;
        }
        long activeSpaces = availabilityQuery == null ? countActiveSpaces(zone.getZoneId())
                : availabilityQuery.publishedSpaces(zone, null).size();
        int capacity = zone.getCapacity() == null ? 0 : zone.getCapacity();
        if (activeSpaces == 0) {
            if (capacity != 0 && !isNewZone(zone.getZoneId())) {
                throw new ConflictException(
                        "SPACE zone without a published layout must keep capacity at 0 until the layout is published");
            }
            return;
        }
        if (capacity != activeSpaces) {
            if (previousTrackingMode != null && previousTrackingMode != TrackingMode.SPACE) {
                throw new ConflictException(
                        "Cannot switch to SPACE tracking mode: capacity must equal the number of active "
                                + "parking spaces from the published layout (" + activeSpaces + ")");
            }
            if (zone.getLayoutStatus() == LayoutStatus.PUBLISHED) {
                throw new ConflictException(
                        "SPACE zone capacity must reflect the number of active parking spaces "
                                + "from the published layout (" + activeSpaces + ")");
            }
        }
    }

    private long countActiveSpaces(UUID zoneId) {
        if (zoneId == null || parkingSpacePortOut == null) {
            return 0;
        }
        return parkingSpacePortOut.countByZoneIdAndLifecycleStatus(zoneId, "ACTIVE");
    }

    private boolean isNewZone(UUID zoneId) {
        return zoneId == null || zonePortOut.findById(zoneId).isEmpty();
    }

    private void ensureNoOpenSessions(UUID zoneId) {
        if (zonePortOut.hasOpenSessions(zoneId)) {
            throw new ConflictException("Zone has open parking sessions");
        }
    }

    private String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return keyword.trim();
    }

    private void ensureNoActiveGates(UUID zoneId) {
        if (zonePortOut.hasActiveGates(zoneId)) {
            throw new ConflictException("Zone has active gates");
        }
    }

    /**
     * vehicleTypeId is retained temporarily for backward-compatible clients;
     * vehicleTypeIds is the authoritative list used for zoning and check-in.
     */
    private void normalizeAndValidateVehicleTypes(Zone zone) {
        Set<UUID> vehicleTypeIds = zone.getVehicleTypeIds() == null
                ? new LinkedHashSet<>()
                : new LinkedHashSet<>(zone.getVehicleTypeIds());
        vehicleTypeIds.remove(null);
        if (vehicleTypeIds.isEmpty() && zone.getVehicleTypeId() != null) {
            vehicleTypeIds.add(zone.getVehicleTypeId());
        }
        if (vehicleTypeIds.isEmpty()) {
            throw new BadRequestException("Khu vực phải chọn ít nhất một loại xe được phép đỗ");
        }
        for (UUID vehicleTypeId : vehicleTypeIds) {
            var configuration = zone.getVehicleTypeConfigurations() == null ? null : zone.getVehicleTypeConfigurations().get(vehicleTypeId);
            if (configuration == null || Boolean.TRUE.equals(configuration.getAcceptingNew())) validateVehicleType(vehicleTypeId);
            if (vehicleTypes != null && parkingLotPortOut != null) {
                var type = vehicleTypes.findById(vehicleTypeId).orElseThrow(() -> new NotFoundException("Vehicle type not found"));
                var lot = parkingLotPortOut.findById(zone.getParkingLotId()).orElseThrow(() -> new NotFoundException("Parking lot not found"));
                if (!lot.getOrganizationId().equals(type.getOrganizationId()))
                    throw new BadRequestException("Loại xe không thuộc đơn vị quản lý bãi.");
            }
        }
        zone.setVehicleTypeIds(vehicleTypeIds);
        if (zone.getVehicleTypeId() == null || !vehicleTypeIds.contains(zone.getVehicleTypeId()))
            zone.setVehicleTypeId(vehicleTypeIds.iterator().next());
    }

    private void validateVehicleQuotas(Zone zone) {
        if (availabilityQuery == null || zone.getVehicleTypeConfigurations() == null) return;
        var date = com.ban.vehicle_management.shared.utils.DateTimeUtils.toAppLocalDate(java.time.Instant.now());
        for (var entry : zone.getVehicleTypeConfigurations().entrySet()) {
            Integer quota = entry.getValue().getConfiguredCapacity();
            if (quota == null) continue;
            if (zone.getTrackingMode() == TrackingMode.SPACE) {
                long published = availabilityQuery.publishedSpaces(zone, entry.getKey()).size();
                if (quota < published) throw new ConflictException("Hạn mức không được thấp hơn số ô đã xuất bản của loại xe " + entry.getKey());
            } else {
                long currentCommitments = availabilityQuery.currentCapacityCommitments(zone, entry.getKey(), date);
                long minimum = Math.max(currentCommitments, availabilityQuery.maxCommittedCapacity(zone.getZoneId(), entry.getKey()));
                if ((long) quota - entry.getValue().getUnavailableCapacity() < minimum)
                    throw new ConflictException("Hạn mức không đủ bảo toàn xe đang gửi, vé và lượt giữ chỗ của loại xe " + entry.getKey());
            }
        }
    }

    private void validateTrackingModeChange(Zone zone, TrackingMode previous) {
        if (previous == null || previous == zone.getTrackingMode()) return;
        for (UUID typeId : zone.getVehicleTypeIds()) {
            var impact = zonePortOut.getVehicleImpact(zone.getZoneId(), typeId);
            if (impact != null && impact.getOpenSessions() + impact.getSubscriptionRights() + impact.getReservations()
                    + impact.getCheckInHolds() + impact.getRenewalHolds() > 0)
                throw new ConflictException("Không thể đổi chế độ quản lý khi khu vực còn xe, quyền chỗ hoặc đặt chỗ chưa kết thúc.");
        }
    }

    private Zone findExistingZone(UUID zoneId) {
        Zone zone = zonePortOut.findById(zoneId)
                .orElseThrow(() -> new NotFoundException("Zone not found"));
        ensureCanAccessParkingLot(zone.getParkingLotId());
        return zone;
    }

    private void ensureCanListParkingLotResources(UUID parkingLotId) {
        if (organizationAccessGuard == null) {
            return;
        }
        if (parkingLotId == null && organizationAccessGuard.isCurrentParkingManager()) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Parking manager must select an assigned parking lot"
            );
        }
        if (parkingLotId != null) {
            ensureCanAccessParkingLot(parkingLotId);
        }
    }

    private void ensureCanAccessParkingLot(UUID parkingLotId) {
        if (organizationAccessGuard == null || parkingLotPortOut == null) {
            return;
        }
        if (parkingLotId == null) {
            throw new NotFoundException("Parking lot not found");
        }
        organizationAccessGuard.ensureCanAccessParkingLot(
                parkingLotPortOut.findById(parkingLotId)
                        .orElseThrow(() -> new NotFoundException("Parking lot not found"))
        );
    }

    private void ensureCanOperateParkingLot(UUID parkingLotId) {
        if (organizationAccessGuard == null || parkingLotPortOut == null) {
            return;
        }
        organizationAccessGuard.ensureCanOperateParkingLot(parkingLotPortOut.findById(parkingLotId)
                .orElseThrow(() -> new NotFoundException("Parking lot not found")));
    }

    private void ensureCanConfigureParkingLot(UUID parkingLotId) {
        if (organizationAccessGuard == null || parkingLotPortOut == null) {
            return;
        }
        if (parkingLotId == null) {
            throw new NotFoundException("Parking lot not found");
        }
        organizationAccessGuard.ensureCanConfigureParkingLot(
                parkingLotPortOut.findById(parkingLotId)
                        .orElseThrow(() -> new NotFoundException("Parking lot not found"))
        );
    }
}
