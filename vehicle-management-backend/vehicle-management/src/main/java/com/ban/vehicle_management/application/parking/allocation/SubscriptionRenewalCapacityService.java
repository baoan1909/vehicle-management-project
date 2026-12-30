package com.ban.vehicle_management.application.parking.allocation;

import com.ban.vehicle_management.application.parking.availability.ParkingVehicleAdmissionPortIn;
import com.ban.vehicle_management.application.parking.availability.ParkingAvailabilityQuery;
import com.ban.vehicle_management.application.parking.capacityallocation.port.out.SubscriptionCapacityAllocationPortOut;
import com.ban.vehicle_management.application.parking.capacityallocation.port.out.SubscriptionRenewalHoldPortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.parking.capacityallocation.model.SubscriptionRenewalHold;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.parking.zone.policy.ZoneVehicleCapacityPolicy;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @RequiredArgsConstructor
public class SubscriptionRenewalCapacityService {
    private final SubscriptionCapacityAllocationPortOut capacities;
    private final ParkingSpaceAllocationPortOut allocations;
    private final ParkingSpacePortOut spaces;
    private final ZonePortOut zones;
    private final SubscriptionRenewalHoldPortOut holds;
    private final ParkingVehicleAdmissionPortIn admission;
    private final ParkingAvailabilityQuery availability;
    private final ZoneVehicleCapacityPolicy capacityPolicy = new ZoneVehicleCapacityPolicy();

    private record Source(UUID zoneId, UUID typeId, UUID spaceId) {}

    private Source source(Subscription subscription) {
        var capacity = capacities.findLiveBySubscriptionId(subscription.getSubscriptionId());
        if (capacity.isPresent()) return new Source(capacity.get().getZoneId(), capacity.get().getVehicleTypeId(), null);
        var source = allocations.findActiveAllocationsBySubscription(subscription.getSubscriptionId()).stream()
                .filter(a -> a.getEffectiveTo() != null && !a.getEffectiveTo().isBefore(subscription.getEffectiveTo()))
                .findFirst().orElseThrow(() -> new ConflictException("Vé chưa có phần chỗ hợp lệ để gia hạn."));
        var space = spaces.findById(source.getParkingSpaceId()).orElseThrow();
        return new Source(space.getZoneId(), space.getVehicleTypeId(), space.getParkingSpaceId());
    }

    public void requireOffered(Subscription subscription) {
        Source source = source(subscription);
        admission.requireNew(zones.findById(source.zoneId()).orElseThrow(), source.typeId());
    }

    @Transactional
    public void reserve(Subscription subscription, UUID renewalId, LocalDate from, LocalDate to, Instant expiresAt) {
        Source source = source(subscription);
        Zone zone = zones.findByIdForUpdate(source.zoneId()).orElseThrow();
        admission.requireNew(zone, source.typeId());
        if (source.spaceId() == null) {
            long limit = capacityPolicy.configuredCapacity(zone, source.typeId()) - capacityPolicy.unavailableCapacity(zone, source.typeId());
            if (capacities.maxConcurrentReservations(zone.getZoneId(), source.typeId(), from, to, null) >= limit)
                throw new ConflictException("Không đủ sức chứa của loại xe trong kỳ gia hạn.");
        } else {
            spaces.findByIdForUpdate(source.spaceId()).orElseThrow();
            if (availability.publishedSpaces(zone, source.typeId()).stream().noneMatch(s -> source.spaceId().equals(s.getParkingSpaceId()))
                    || allocations.existsOverlappingAllocation(source.spaceId(), from, to, null))
                throw new ConflictException("Ô đã được cấp cho quyền khác trong kỳ gia hạn.");
        }
        SubscriptionRenewalHold hold = new SubscriptionRenewalHold();
        hold.setHoldId(UUID.randomUUID()); hold.setRenewalId(renewalId); hold.setZoneId(zone.getZoneId());
        hold.setVehicleTypeId(source.typeId()); hold.setParkingSpaceId(source.spaceId());
        hold.setEffectiveFrom(from); hold.setEffectiveTo(to); hold.setEstablishedAt(Instant.now());
        hold.setExpiresAt(expiresAt); hold.setStatus("HELD"); holds.save(hold);
    }

    @Transactional
    public void consume(Subscription subscription, UUID renewalId, LocalDate from, LocalDate to) {
        var candidates = holds.findByRenewalId(renewalId);
        if (candidates.size() != 1) throw new ConflictException("Kỳ gia hạn chưa có lượt giữ chỗ hợp lệ. Cần kiểm tra thanh toán.");
        var hold = candidates.getFirst();
        Zone zone = zones.findByIdForUpdate(hold.getZoneId()).orElseThrow();
        if (!"HELD".equals(hold.getStatus()) || !hold.getExpiresAt().isAfter(Instant.now())
                || !from.equals(hold.getEffectiveFrom()) || !to.equals(hold.getEffectiveTo())
                || !subscription.getParkingLotId().equals(zone.getParkingLotId()))
            throw new ConflictException("Lượt giữ chỗ cho kỳ gia hạn đã hết hạn hoặc không khớp.");
        admission.requireExistingRight(zone, hold.getVehicleTypeId(), hold.getEstablishedAt());
        hold.setStatus("CONSUMED"); holds.save(hold);
    }
}
