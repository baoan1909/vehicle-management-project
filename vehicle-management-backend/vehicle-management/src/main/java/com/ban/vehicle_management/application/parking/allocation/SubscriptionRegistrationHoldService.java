package com.ban.vehicle_management.application.parking.allocation;

import com.ban.vehicle_management.application.accesscontrol.subscription.mapper.SubscriptionRegistrationHoldMapper;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRegistrationSpaces;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.application.people.customervehicle.port.out.CustomerVehiclePortOut;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.domain.parking.parkingspace.policy.ParkingSpacePolicy;
import com.ban.vehicle_management.domain.parking.parkingspaceallocation.model.ParkingSpaceAllocation;
import com.ban.vehicle_management.domain.parking.parkingspaceallocation.policy.ParkingSpaceAllocationPolicy;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceAllocationStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Short-lived form leases use the same rows, locks and exclusion constraint as submitted tickets. */
@Service
@RequiredArgsConstructor
public class SubscriptionRegistrationHoldService {
    private com.ban.vehicle_management.application.parking.availability.ParkingVehicleAdmissionPortIn vehicleAdmission;

    @org.springframework.beans.factory.annotation.Autowired
    public void setVehicleAdmission(com.ban.vehicle_management.application.parking.availability.ParkingVehicleAdmissionPortIn value) {
        vehicleAdmission = value;
    }

    private final SubscriptionParkingAllocationService allocationService;
    private final ZonePortOut zonePortOut;
    private final ParkingSpacePortOut spacePortOut;
    private final ParkingSpaceAllocationPortOut allocationPortOut;
    private final ParkingSessionPortOut sessionPortOut;
    private final CustomerVehiclePortOut vehiclePortOut;
    private final SubscriptionRegistrationHoldMapper mapper;
    private final ParkingSpaceAllocationPolicy allocationPolicy = new ParkingSpaceAllocationPolicy();
    private final ParkingSpacePolicy spacePolicy = new ParkingSpacePolicy();

    @Transactional
    public SubscriptionRegistrationSpaces hold(Subscription request, UUID vehicleTypeId, UUID requestId,
            UUID requestedSpaceId, Instant expiresAt) {
        if (requestId == null) throw new BadRequestException("registrationRequestId must not be null");
        // Lock every compatible zone in a stable order before reading any candidate spaces.
        List<Zone> zones = new ArrayList<>();
        for (Zone candidate : allocationService.registrationZones(request, vehicleTypeId).stream()
                .sorted(Comparator.comparing(Zone::getZoneId)).toList()) {
            zonePortOut.findByIdForUpdate(candidate.getZoneId())
                    .filter(zone -> zone.getStatus() == ZoneStatus.ACTIVE && zone.getTrackingMode() == TrackingMode.SPACE)
                    .ifPresent(zones::add);
        }
        if (zones.isEmpty()) {
            if (requestedSpaceId != null) throw new BadRequestException("This parking lot has no selectable spaces");
            return new SubscriptionRegistrationSpaces(false, List.of());
        }
        // Initial requests and renewals acquire locks in the same order, including concurrent retries.
        ParkingSpaceAllocation existing = allocationPortOut.findByRegistrationRequestIdForUpdate(requestId).orElse(null);
        if (existing != null) requireMatchingContext(existing, request);
        if (existing != null && vehicleAdmission != null) {
            ParkingSpace heldSpace = spacePortOut.findById(existing.getParkingSpaceId()).orElseThrow();
            Zone heldZone = zonePortOut.findByIdForUpdate(heldSpace.getZoneId()).orElseThrow();
            if (vehicleAdmission.stopped(heldZone, vehicleTypeId)) {
                requireLive(existing);
                vehicleAdmission.requireExistingRight(heldZone, vehicleTypeId, existing.getCreatedAt());
                if (requestedSpaceId != null && !requestedSpaceId.equals(heldSpace.getParkingSpaceId()))
                    throw new ConflictException("Loại xe đã ngừng nhận mới. Chỉ có thể hoàn tất ô đã giữ trong thời hạn gốc.");
                return mapper.withHold(allocationService.previewRegistrationSpaces(request, vehicleTypeId,
                        existing.getAllocationId(), heldSpace.getParkingSpaceId()), existing, heldSpace);
            }
        }
        UUID excludedId = existing == null ? null : existing.getAllocationId();
        List<ParkingSpace> spaces = new ArrayList<>();
        for (Zone zone : zones) spaces.addAll(spacePortOut.findByZoneIdAndLifecycleStatus(zone.getZoneId(), "ACTIVE"));
        spaces.sort(Comparator.comparing(ParkingSpace::getCode, Comparator.nullsLast(String::compareTo))
                .thenComparing(ParkingSpace::getParkingSpaceId));
        // Automatic renewal keeps its current space when possible.
        if (requestedSpaceId == null && existing != null) {
            UUID heldId = existing.getParkingSpaceId();
            spaces.sort(Comparator.comparing(space -> !space.getParkingSpaceId().equals(heldId)));
        }
        Instant now = Instant.now();
        for (ParkingSpace candidate : spaces) {
            if (requestedSpaceId != null && !requestedSpaceId.equals(candidate.getParkingSpaceId())) continue;
            ParkingSpace space = spacePortOut.findByIdForUpdate(candidate.getParkingSpaceId()).orElse(null);
            if (!compatible(space, vehicleTypeId)) continue;
            Zone candidateZone = zones.stream().filter(zone -> zone.getZoneId().equals(space.getZoneId())).findFirst().orElseThrow();
            if (vehicleAdmission != null && !vehicleAdmission.acceptsNew(candidateZone, vehicleTypeId)) continue;
            if (!allocationService.isPublishedAvailable(candidateZone, space, vehicleTypeId)) continue;
            for (ParkingSpaceAllocation expired : allocationPortOut.findExpiredHolds(space.getParkingSpaceId(), now)) {
                if (!expired.getAllocationId().equals(excludedId)) {
                    allocationPolicy.cancel(expired);
                    allocationPortOut.save(expired);
                }
            }
            if (sessionPortOut.existsOpenByParkingSpaceId(space.getParkingSpaceId())
                    || allocationPortOut.existsOverlappingAllocation(space.getParkingSpaceId(),
                            request.getEffectiveFrom(), request.getEffectiveTo(), excludedId)) continue;
            UUID previousSpaceId = existing == null ? null : existing.getParkingSpaceId();
            ParkingSpaceAllocation allocation = existing == null ? new ParkingSpaceAllocation() : existing;
            if (allocation.getAllocationId() == null) allocation.setAllocationId(UUID.randomUUID());
            allocation.setRegistrationRequestId(requestId);
            allocation.setRegistrationCustomerVehicleId(request.getCustomerVehicleId());
            allocation.setRegistrationTicketTypeId(request.getTicketTypeId());
            allocation.setParkingSpaceId(space.getParkingSpaceId());
            allocation.setEffectiveFrom(request.getEffectiveFrom());
            allocation.setEffectiveTo(request.getEffectiveTo());
            allocation.setAllocationStatus(ParkingSpaceAllocationStatus.HELD);
            allocation.setHoldExpiresAt(expiresAt);
            allocationPolicy.initialize(allocation);
            allocation = allocationPortOut.save(allocation);
            spacePolicy.setAutomaticStatus(space, ParkingSpaceStatus.RESERVED, null);
            spacePortOut.save(space);
            if (previousSpaceId != null && !previousSpaceId.equals(space.getParkingSpaceId())) {
                allocationService.recomputeSpace(previousSpaceId);
            }
            var availability = allocationService.previewRegistrationSpaces(request, vehicleTypeId,
                    allocation.getAllocationId(), space.getParkingSpaceId());
            return mapper.withHold(availability, allocation, space);
        }
        throw new ConflictException(requestedSpaceId == null
                ? "Không còn ô trống phù hợp để tạm giữ trong thời hạn vé đã chọn."
                : "Ô này đang được người khác giữ hoặc không còn trống. Vui lòng chọn ô khác.");
    }

    @Transactional
    public void claim(Subscription subscription, UUID holdId, UUID requestedSpaceId, Instant expiresAt) {
        ParkingSpaceAllocation allocation = lockHoldAfterZone(holdId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy chỗ tạm giữ"));
        requireMatchingContext(allocation, subscription);
        if (allocation.getAllocationStatus() != ParkingSpaceAllocationStatus.HELD
                || allocation.getHoldExpiresAt() == null || !allocation.getHoldExpiresAt().isAfter(Instant.now())) {
            throw new ConflictException("Chỗ tạm giữ đã hết hạn. Vui lòng chọn lại vị trí.");
        }
        if (requestedSpaceId != null && !requestedSpaceId.equals(allocation.getParkingSpaceId())) {
            throw new BadRequestException("Vị trí đăng ký không khớp với chỗ đang tạm giữ");
        }
        ParkingSpace space = spacePortOut.findById(allocation.getParkingSpaceId()).orElseThrow();
        Zone zone = zonePortOut.findByIdForUpdate(space.getZoneId()).orElseThrow();
        if (vehicleAdmission != null) {
            vehicleAdmission.requireExistingRight(zone, space.getVehicleTypeId(), allocation.getCreatedAt());
            if (vehicleAdmission.stopped(zone, space.getVehicleTypeId()) && expiresAt.isAfter(allocation.getHoldExpiresAt()))
                expiresAt = allocation.getHoldExpiresAt();
        }
        allocation.setSubscriptionId(subscription.getSubscriptionId());
        allocation.setRegistrationRequestId(null);
        allocation.setRegistrationCustomerVehicleId(null);
        allocation.setRegistrationTicketTypeId(null);
        allocation.setHoldExpiresAt(expiresAt);
        allocationPolicy.validateState(allocation);
        allocationPortOut.save(allocation);
    }

    @Transactional
    public void release(UUID customerId, UUID holdId) {
        ParkingSpaceAllocation allocation = lockHoldAfterZone(holdId).orElse(null);
        if (allocation == null || allocation.getSubscriptionId() != null) return;
        requireOwner(allocation, customerId);
        if (allocation.getAllocationStatus() != ParkingSpaceAllocationStatus.HELD) return;
        allocationPolicy.cancel(allocation);
        allocationPortOut.save(allocation);
        allocationService.recomputeSpace(allocation.getParkingSpaceId());
    }

    private boolean compatible(ParkingSpace space, UUID vehicleTypeId) {
        return space != null && "ACTIVE".equals(space.getLifecycleStatus())
                && space.getStatus() != ParkingSpaceStatus.MAINTENANCE && space.getStatus() != ParkingSpaceStatus.OCCUPIED
                && vehicleTypeId.equals(space.getVehicleTypeId());
    }

    @Transactional
    public boolean hasValidHold(Subscription request, UUID holdId) {
        if (holdId == null) return false;
        ParkingSpaceAllocation allocation = lockHoldAfterZone(holdId).orElseThrow(
                () -> new NotFoundException("Không tìm thấy chỗ tạm giữ"));
        requirePartialContext(allocation, request);
        requireLive(allocation);
        ParkingSpace space = spacePortOut.findById(allocation.getParkingSpaceId()).orElseThrow();
        Zone zone = zonePortOut.findByIdForUpdate(space.getZoneId()).orElseThrow();
        if (vehicleAdmission != null) vehicleAdmission.requireExistingRight(zone, space.getVehicleTypeId(), allocation.getCreatedAt());
        return true;
    }

    public boolean hasValidRequestHold(Subscription request, UUID requestId) {
        if (requestId == null) return false;
        var existing = allocationPortOut.findByRegistrationRequestId(requestId);
        if (existing.isEmpty()) return false;
        var allocation = existing.get();
        requirePartialContext(allocation, request);
        if (allocation.getAllocationStatus() != ParkingSpaceAllocationStatus.HELD || allocation.getHoldExpiresAt() == null
                || !allocation.getHoldExpiresAt().isAfter(Instant.now())) return false;
        var space = spacePortOut.findById(allocation.getParkingSpaceId()).orElseThrow();
        var zone = zonePortOut.findById(space.getZoneId()).orElseThrow();
        if (vehicleAdmission != null) vehicleAdmission.requireExistingRight(zone, space.getVehicleTypeId(), allocation.getCreatedAt());
        // The hold command takes every candidate zone lock in sorted order and rechecks this row.
        return true;
    }

    private java.util.Optional<ParkingSpaceAllocation> lockHoldAfterZone(UUID holdId) {
        var snapshot = allocationPortOut.findById(holdId);
        if (snapshot.isEmpty()) return snapshot;
        ParkingSpace space = spacePortOut.findById(snapshot.get().getParkingSpaceId()).orElseThrow();
        zonePortOut.findByIdForUpdate(space.getZoneId()).orElseThrow();
        return allocationPortOut.findByIdForUpdate(holdId);
    }

    private void requirePartialContext(ParkingSpaceAllocation allocation, Subscription request) {
        requireOwner(allocation, request.getCustomerId());
        boolean sameLot = spacePortOut.findById(allocation.getParkingSpaceId()).flatMap(space -> zonePortOut.findById(space.getZoneId()))
                .map(zone -> request.getParkingLotId().equals(zone.getParkingLotId())).orElse(false);
        if (!sameLot || !Objects.equals(allocation.getRegistrationCustomerVehicleId(), request.getCustomerVehicleId())
                || !Objects.equals(allocation.getRegistrationTicketTypeId(), request.getTicketTypeId())
                || !Objects.equals(allocation.getEffectiveFrom(), request.getRequestedEffectiveFrom()))
            throw new ConflictException("Thông tin đăng ký không khớp với chỗ đã giữ.");
    }

    private void requireLive(ParkingSpaceAllocation allocation) {
        if (allocation.getAllocationStatus() != ParkingSpaceAllocationStatus.HELD || allocation.getHoldExpiresAt() == null
                || !allocation.getHoldExpiresAt().isAfter(Instant.now()))
            throw new ConflictException("Chỗ tạm giữ đã hết hạn. Vui lòng chọn lại vị trí.");
    }

    private void requireMatchingContext(ParkingSpaceAllocation allocation, Subscription request) {
        requireOwner(allocation, request.getCustomerId());
        boolean sameLot = spacePortOut.findById(allocation.getParkingSpaceId())
                .flatMap(space -> zonePortOut.findById(space.getZoneId()))
                .map(zone -> request.getParkingLotId().equals(zone.getParkingLotId())).orElse(false);
        if (!sameLot || !Objects.equals(allocation.getRegistrationCustomerVehicleId(), request.getCustomerVehicleId())
                || !Objects.equals(allocation.getRegistrationTicketTypeId(), request.getTicketTypeId())
                || !Objects.equals(allocation.getEffectiveFrom(), request.getEffectiveFrom())
                || !Objects.equals(allocation.getEffectiveTo(), request.getEffectiveTo())) {
            throw new ConflictException("Thông tin đăng ký đã thay đổi. Vui lòng lấy chỗ tạm giữ mới.");
        }
    }

    private void requireOwner(ParkingSpaceAllocation allocation, UUID customerId) {
        if (allocation.getSubscriptionId() != null || allocation.getRegistrationCustomerVehicleId() == null
                || vehiclePortOut.findById(allocation.getRegistrationCustomerVehicleId())
                        .filter(vehicle -> customerId.equals(vehicle.getCustomerId())).isEmpty()) {
            throw new NotFoundException("Không tìm thấy chỗ tạm giữ của bạn");
        }
    }
}
