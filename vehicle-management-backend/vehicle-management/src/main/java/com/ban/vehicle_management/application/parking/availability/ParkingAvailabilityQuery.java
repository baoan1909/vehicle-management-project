package com.ban.vehicle_management.application.parking.availability;

import com.ban.vehicle_management.application.parking.capacityallocation.port.out.SubscriptionCapacityAllocationPortOut;
import com.ban.vehicle_management.application.parking.checkinspacehold.port.out.CheckInSpaceHoldPortOut;
import com.ban.vehicle_management.application.parking.customerreservation.port.out.CustomerReservationPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.domain.parking.availability.model.ParkingAvailabilitySnapshot;
import com.ban.vehicle_management.domain.parking.availability.policy.ParkingAvailabilityPolicy;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class ParkingAvailabilityQuery {
    private final Object readSnapshotKey = new Object();
    private record SourceKey(String kind, UUID id, LocalDate date) {}

    /** Reuse source reads only inside a read-only transaction; writes always recheck the database. */
    @SuppressWarnings("unchecked")
    private <T> T source(String kind, UUID id, LocalDate date, java.util.function.Supplier<T> loader) {
        if (!org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                || !org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) return loader.get();
        var values = (java.util.Map<SourceKey, Object>) org.springframework.transaction.support.TransactionSynchronizationManager.getResource(readSnapshotKey);
        if (values == null) {
            values = new java.util.HashMap<>();
            var transactionValues = values;
            org.springframework.transaction.support.TransactionSynchronizationManager.bindResource(readSnapshotKey, values);
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization() {
                @Override public void suspend() {
                    org.springframework.transaction.support.TransactionSynchronizationManager.unbindResourceIfPossible(readSnapshotKey);
                }
                @Override public void resume() {
                    org.springframework.transaction.support.TransactionSynchronizationManager.bindResource(readSnapshotKey, transactionValues);
                }
                @Override public void afterCompletion(int status) {
                    org.springframework.transaction.support.TransactionSynchronizationManager.unbindResourceIfPossible(readSnapshotKey);
                }
            });
        }
        return (T) values.computeIfAbsent(new SourceKey(kind, id, date), ignored -> loader.get());
    }

    private java.util.List<com.ban.vehicle_management.domain.parking.capacityallocation.model.SubscriptionRenewalHold> liveRenewals(UUID zoneId) {
        return renewalHolds == null ? java.util.List.of() : source("renewals", zoneId, null,
                () -> renewalHolds.findLiveByZone(zoneId, java.time.Instant.now()));
    }

    private long reservationCount(UUID zoneId, UUID typeId) {
        if (reservationPortOut == null) return 0;
        if (!org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly())
            return typeId == null ? reservationPortOut.countActiveByZone(zoneId, java.time.Instant.now())
                    : reservationPortOut.countActiveByZoneAndVehicleType(zoneId, typeId, java.time.Instant.now());
        return source("reservations", zoneId, null, () -> reservationPortOut.findActiveByZone(zoneId, java.time.Instant.now())).stream()
                .filter(item -> typeId == null || typeId.equals(item.getVehicleTypeId())).count();
    }

    private com.ban.vehicle_management.application.parking.capacityallocation.port.out.SubscriptionRenewalHoldPortOut renewalHolds;
    @org.springframework.beans.factory.annotation.Autowired
    public void setRenewalHolds(com.ban.vehicle_management.application.parking.capacityallocation.port.out.SubscriptionRenewalHoldPortOut value) { renewalHolds = value; }

    public boolean hasRenewalCommitment(UUID zoneId, UUID spaceId) {
        return liveRenewals(zoneId).stream()
                .anyMatch(hold -> spaceId.equals(hold.getParkingSpaceId()));
    }

    private long renewalCount(UUID zoneId, UUID typeId, LocalDate date) {
        return liveRenewals(zoneId).stream()
                .filter(hold -> hold.getParkingSpaceId() == null && (typeId == null || typeId.equals(hold.getVehicleTypeId())))
                .filter(hold -> !date.isBefore(hold.getEffectiveFrom()) && !date.isAfter(hold.getEffectiveTo())).count();
    }

    private final ParkingSessionPortOut sessionPortOut;
    private final ParkingSpacePortOut spacePortOut;
    private final ParkingSpaceAllocationPortOut spaceAllocationPortOut;
    private final SubscriptionCapacityAllocationPortOut capacityAllocationPortOut;
    private final ParkingAvailabilityPolicy policy = new ParkingAvailabilityPolicy();
    private CustomerReservationPortOut reservationPortOut;
    private CheckInSpaceHoldPortOut checkInSpaceHoldPortOut;
    private com.ban.vehicle_management.application.parking.parkinglayout.port.out.ParkingLayoutPortOut layoutPortOut;
    private final com.ban.vehicle_management.domain.parking.zone.policy.ZoneVehicleCapacityPolicy vehiclePolicy =
            new com.ban.vehicle_management.domain.parking.zone.policy.ZoneVehicleCapacityPolicy();

    @org.springframework.beans.factory.annotation.Autowired
    public void setLayoutPortOut(com.ban.vehicle_management.application.parking.parkinglayout.port.out.ParkingLayoutPortOut value) {
        this.layoutPortOut = value;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public void setReservationPortOut(CustomerReservationPortOut reservationPortOut) {
        this.reservationPortOut = reservationPortOut;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public void setCheckInSpaceHoldPortOut(CheckInSpaceHoldPortOut checkInSpaceHoldPortOut) {
        this.checkInSpaceHoldPortOut = checkInSpaceHoldPortOut;
    }

    public ParkingAvailabilityQuery(ParkingSessionPortOut sessionPortOut,
            ParkingSpacePortOut spacePortOut,
            ParkingSpaceAllocationPortOut spaceAllocationPortOut,
            SubscriptionCapacityAllocationPortOut capacityAllocationPortOut) {
        this.sessionPortOut = sessionPortOut;
        this.spacePortOut = spacePortOut;
        this.spaceAllocationPortOut = spaceAllocationPortOut;
        this.capacityAllocationPortOut = capacityAllocationPortOut;
    }

    public ParkingAvailabilitySnapshot get(Zone zone, LocalDate businessDate) {
        return zone.getTrackingMode() == TrackingMode.SPACE
                ? getSpace(zone, null, businessDate)
                : getCapacity(zone, null, businessDate);
    }

    public ParkingAvailabilitySnapshot get(Zone zone, UUID vehicleTypeId, LocalDate businessDate) {
        return zone.getTrackingMode() == TrackingMode.SPACE
                ? getSpace(zone, vehicleTypeId, businessDate) : getCapacity(zone, vehicleTypeId, businessDate);
    }

    public boolean acceptsNew(Zone zone, UUID vehicleTypeId) {
        return vehiclePolicy.acceptsNew(zone, vehicleTypeId)
                && (zone.getTrackingMode() != TrackingMode.SPACE || layoutPortOut == null
                    || source("published", zone.getZoneId(), null, () -> layoutPortOut.findPublishedByZoneId(zone.getZoneId())).isPresent());
    }

    public ParkingAvailabilitySnapshot getForExistingRight(Zone zone, UUID vehicleTypeId, LocalDate date) {
        var configurations = zone.getVehicleTypeConfigurations();
        if (zone.getTrackingMode() == TrackingMode.CAPACITY && configurations != null
                && configurations.get(vehicleTypeId) != null
                && configurations.get(vehicleTypeId).getConfiguredCapacity() == null) {
            return get(zone, date);
        }
        return get(zone, vehicleTypeId, date);
    }

    public void requireNewAdmission(Zone zone, UUID vehicleTypeId) {
        vehiclePolicy.requireNewAdmission(zone, vehicleTypeId);
        if (zone.getTrackingMode() == TrackingMode.SPACE && layoutPortOut != null
                && !layoutPortOut.existsPublishedLayoutForZone(zone.getZoneId()))
            throw new com.ban.vehicle_management.shared.exception.ConflictException("Khu vực chưa có sơ đồ xuất bản để nhận xe.");
    }

    public List<ParkingSpace> publishedSpaces(Zone zone, UUID vehicleTypeId) {
        List<ParkingSpace> spaces = source("spaces", zone.getZoneId(), null, () -> spacePortOut.findByZoneIdAndLifecycleStatus(zone.getZoneId(), "ACTIVE"));
        if (layoutPortOut != null) {
            var published = source("published", zone.getZoneId(), null, () -> layoutPortOut.findPublishedByZoneId(zone.getZoneId()));
            if (published.isEmpty()) return List.of();
            var items = source("layoutItems", published.get().getLayoutVersionId(), null, () -> layoutPortOut.findLayoutItemsByVersionId(published.get().getLayoutVersionId()));
            var ids = items.stream().filter(item -> item.getParkingSpaceId() != null)
                    .filter(item -> vehicleTypeId == null || vehicleTypeId.equals(item.getVehicleTypeId()))
                    .map(item -> item.getParkingSpaceId()).collect(Collectors.toSet());
            spaces = spaces.stream().filter(space -> ids.contains(space.getParkingSpaceId())).toList();
        }
        return vehicleTypeId == null ? spaces : spaces.stream()
                .filter(space -> vehicleTypeId.equals(space.getVehicleTypeId())).toList();
    }

    public long maxCommittedCapacity(UUID zoneId, UUID vehicleTypeId) {
        return capacityAllocationPortOut.maxConcurrentReservations(zoneId, vehicleTypeId);
    }

    public long currentCapacityCommitments(Zone zone, UUID typeId, LocalDate date) {
        var rights = source("capacityRights", zone.getZoneId(), date, () -> capacityAllocationPortOut.findEffectiveByZoneId(zone.getZoneId(), date)).stream()
                .filter(right -> typeId.equals(right.getVehicleTypeId())).toList();
        var subscriptions = rights.stream().map(right -> right.getSubscriptionId()).collect(Collectors.toSet());
        long unreservedSessions = source("zoneSessions", zone.getZoneId(), null, () -> sessionPortOut.findOpenByZoneId(zone.getZoneId())).stream()
                .filter(session -> typeId.equals(session.getVehicleTypeId()))
                .filter(session -> session.getSubscriptionId() == null || !subscriptions.contains(session.getSubscriptionId())).count();
        long reservations = reservationPortOut == null ? 0 : reservationPortOut.countActiveByZoneAndVehicleType(
                zone.getZoneId(), typeId, java.time.Instant.now());
        return rights.size() + unreservedSessions + reservations + renewalCount(zone.getZoneId(), typeId, date);
    }

    public boolean hasActiveCheckInHold(UUID zoneId, UUID spaceId) {
        return checkInSpaceHoldPortOut != null && checkInSpaceHoldPortOut
                .findHeldSpaceIdsByZone(zoneId, java.time.Instant.now()).contains(spaceId);
    }

    public boolean hasActiveReservation(UUID spaceId) {
        return reservationPortOut != null && reservationPortOut.existsActiveBySpace(spaceId, java.time.Instant.now());
    }

    public long maxCommittedCapacity(UUID zoneId) {
        return capacityAllocationPortOut.maxConcurrentReservations(zoneId);
    }

    private ParkingAvailabilitySnapshot getCapacity(Zone zone, UUID vehicleTypeId, LocalDate date) {
        var entitlements = source("capacityRights", zone.getZoneId(), date, () -> capacityAllocationPortOut.findEffectiveByZoneId(zone.getZoneId(), date)).stream()
                .filter(item -> vehicleTypeId == null || vehicleTypeId.equals(item.getVehicleTypeId())).toList();
        Set<UUID> validSubscriptionIds = entitlements.stream()
                .map(item -> item.getSubscriptionId()).collect(Collectors.toSet());
        List<ParkingSession> sessions = source("zoneSessions", zone.getZoneId(), null, () -> sessionPortOut.findOpenByZoneId(zone.getZoneId())).stream()
                .filter(item -> vehicleTypeId == null || vehicleTypeId.equals(item.getVehicleTypeId())).toList();
        long registered = sessions.stream().filter(this::registered).count();
        long visitor = sessions.size() - registered;
        long registeredEntitled = sessions.stream()
                .filter(this::registered)
                .filter(item -> item.getSubscriptionId() != null
                        && validSubscriptionIds.contains(item.getSubscriptionId()))
                .count();
        ParkingAvailabilitySnapshot snapshot = policy.calculateCapacity(zone.getZoneId(),
                vehicleTypeId == null ? value(zone.getCapacity()) : vehiclePolicy.configuredCapacity(zone, vehicleTypeId),
                vehicleTypeId == null ? value(zone.getUnavailableCapacity()) : vehiclePolicy.unavailableCapacity(zone, vehicleTypeId), entitlements.size(), registered,
                registeredEntitled, visitor);
        long held = reservationCount(zone.getZoneId(), vehicleTypeId);
        return new ParkingAvailabilitySnapshot(snapshot.zoneId(), snapshot.configuredCapacity(),
                snapshot.unavailableCapacity(), snapshot.effectiveCapacity(),
                snapshot.subscriptionReserved(), snapshot.occupiedRegistered(),
                snapshot.occupiedVisitor(), snapshot.physicalAvailable(),
                Math.max(0, snapshot.visitorAvailable() - held - renewalCount(zone.getZoneId(), vehicleTypeId, date)),
                snapshot.availableSpaceCount(), snapshot.reservedSpaceCount(),
                snapshot.occupiedSpaceCount(), snapshot.maintenanceSpaceCount());
    }

    private ParkingAvailabilitySnapshot getSpace(Zone zone, UUID vehicleTypeId, LocalDate date) {
        List<ParkingSpace> spaces = publishedSpaces(zone, vehicleTypeId);
        List<UUID> ids = publishedSpaces(zone, null).stream().map(ParkingSpace::getParkingSpaceId).toList();
        Set<UUID> selectedIds = spaces.stream().map(ParkingSpace::getParkingSpaceId).collect(Collectors.toSet());
        Set<UUID> allocated = ids.isEmpty() ? Set.of()
                : source("spaceRights", zone.getZoneId(), date, () -> spaceAllocationPortOut.findActiveAllocationsForSpacesOnDate(ids, date)).stream()
                        .filter(item -> selectedIds.contains(item.getParkingSpaceId()))
                        .map(item -> item.getParkingSpaceId()).collect(Collectors.toSet());
        List<ParkingSession> sessions = source("spaceSessions", zone.getZoneId(), null, () -> sessionPortOut.findOpenByParkingSpaceIds(ids)).stream()
                .filter(item -> selectedIds.contains(item.getParkingSpaceId())).toList();
        long registered = sessions.stream().filter(this::registered).count();
        long visitor = sessions.size() - registered;
        Set<UUID> occupiedIds = sessions.stream().map(ParkingSession::getParkingSpaceId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Set<UUID> heldIds = checkInSpaceHoldPortOut == null ? Set.of()
                : Set.copyOf(source("checkInHolds", zone.getZoneId(), null, () -> checkInSpaceHoldPortOut.findHeldSpaceIdsByZone(
                        zone.getZoneId(), java.time.Instant.now())));
        Set<UUID> renewalSpaces = liveRenewals(zone.getZoneId()).stream().map(hold -> hold.getParkingSpaceId()).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        long available = spaces.stream().filter(space -> space.getStatus() == ParkingSpaceStatus.AVAILABLE)
                .filter(space -> !allocated.contains(space.getParkingSpaceId()))
                .filter(space -> !occupiedIds.contains(space.getParkingSpaceId()))
                .filter(space -> !heldIds.contains(space.getParkingSpaceId()))
                .filter(space -> !renewalSpaces.contains(space.getParkingSpaceId())).count();
        long reserved = spaces.stream().filter(space -> space.getStatus() == ParkingSpaceStatus.RESERVED).count();
        long maintenance = spaces.stream().filter(space -> space.getStatus() == ParkingSpaceStatus.MAINTENANCE).count();
        return policy.calculateSpace(zone.getZoneId(), spaces.size(), available, reserved,
                registered, visitor, maintenance, allocated.size());
    }

    private boolean registered(ParkingSession session) {
        return session.getSubscriptionId() != null || session.getCustomerVehicleId() != null;
    }

    private long value(Integer number) {
        return number == null ? 0 : number.longValue();
    }
}
