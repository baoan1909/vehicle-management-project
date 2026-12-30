package com.ban.vehicle_management.application.parking.availability;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ban.vehicle_management.application.parking.capacityallocation.port.out.SubscriptionCapacityAllocationPortOut;
import com.ban.vehicle_management.application.parking.parkinglayout.port.out.ParkingLayoutPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.domain.parking.capacityallocation.model.SubscriptionCapacityAllocation;
import com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingLayoutVersion;
import com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingSpaceLayoutItem;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleConfiguration;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSessionStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class ParkingVehicleAvailabilityQueryTest {
    @Mock ParkingSessionPortOut sessions;
    @Mock ParkingSpacePortOut spaces;
    @Mock ParkingSpaceAllocationPortOut allocations;
    @Mock SubscriptionCapacityAllocationPortOut capacities;
    @Mock ParkingLayoutPortOut layouts;
    @InjectMocks ParkingAvailabilityQuery query;
    private final UUID car = UUID.randomUUID(), bike = UUID.randomUUID();
    private final LocalDate date = LocalDate.of(2026, 12, 30);

    @Test
    void aFullCarQuotaIncludingLostCardVehicleDoesNotConsumeTheMotorbikeQuota() {
        Zone zone = capacityZone();
        ParkingSession parked = new ParkingSession(); parked.setVehicleTypeId(car); parked.setStatus(ParkingSessionStatus.LOST_CARD);
        when(sessions.findOpenByZoneId(zone.getZoneId())).thenReturn(List.of(parked));
        assertEquals(0, query.get(zone, car, date).visitorAvailable());
        assertEquals(1, query.get(zone, bike, date).visitorAvailable());
        assertEquals(1, query.currentCapacityCommitments(zone, car, date));
    }

    @Test
    void allocatedSubscriptionConsumesTheSameCapacityWhenItsVehicleArrives() {
        Zone zone = capacityZone(); UUID subscriptionId = UUID.randomUUID();
        var entitlement = new SubscriptionCapacityAllocation(); entitlement.setVehicleTypeId(car); entitlement.setSubscriptionId(subscriptionId);
        when(capacities.findEffectiveByZoneId(zone.getZoneId(), date)).thenReturn(List.of(entitlement));
        var parked = new ParkingSession(); parked.setVehicleTypeId(car); parked.setSubscriptionId(subscriptionId);
        when(sessions.findOpenByZoneId(zone.getZoneId())).thenReturn(List.of(), List.of(parked));
        var before = query.get(zone, car, date);
        var after = query.get(zone, car, date);
        assertEquals(1, before.physicalAvailable()); assertEquals(0, before.visitorAvailable());
        assertEquals(0, after.physicalAvailable()); assertEquals(0, after.visitorAvailable());
        assertEquals(1, after.subscriptionReserved());
    }

    @Test
    void onlyFiftyBoundPublishedSlotsCountDespiteHundredQuotaAndExtraPhysicalRows() {
        Zone zone = capacityZone(); zone.setTrackingMode(TrackingMode.SPACE);
        zone.setVehicleTypeConfigurations(Map.of(car, new ZoneVehicleConfiguration(100, 0, true, null)));
        List<ParkingSpace> physical = new ArrayList<>(); List<ParkingSpaceLayoutItem> published = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            var space = new ParkingSpace(); space.setParkingSpaceId(UUID.randomUUID()); space.setVehicleTypeId(car); space.setStatus(ParkingSpaceStatus.AVAILABLE);
            physical.add(space);
            if (i < 50) { var item = new ParkingSpaceLayoutItem(); item.setParkingSpaceId(space.getParkingSpaceId()); item.setVehicleTypeId(car); published.add(item); }
        }
        var version = new ParkingLayoutVersion(); version.setLayoutVersionId(UUID.randomUUID());
        when(spaces.findByZoneIdAndLifecycleStatus(zone.getZoneId(), "ACTIVE")).thenReturn(physical);
        when(layouts.findPublishedByZoneId(zone.getZoneId())).thenReturn(Optional.of(version));
        when(layouts.findLayoutItemsByVersionId(version.getLayoutVersionId())).thenReturn(published);
        query.setLayoutPortOut(layouts);
        assertEquals(50, query.get(zone, car, date).configuredCapacity());
        assertEquals(50, query.get(zone, car, date).visitorAvailable());
    }

    @Test
    void publicTypedSnapshotsReuseSourcesWithinOneReadOnlyTransactionAndReleaseThemAfterward() {
        Zone zone = capacityZone();
        TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
        TransactionSynchronizationManager.initSynchronization();
        try {
            query.get(zone, car, date); query.get(zone, bike, date);
            verify(sessions, times(1)).findOpenByZoneId(zone.getZoneId());
            verify(capacities, times(1)).findEffectiveByZoneId(zone.getZoneId(), date);
        } finally {
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCompletion(0));
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
        }
        query.get(zone, car, date);
        verify(sessions, times(2)).findOpenByZoneId(zone.getZoneId());
    }

    private Zone capacityZone() {
        Zone zone = new Zone(); zone.setZoneId(UUID.randomUUID()); zone.setTrackingMode(TrackingMode.CAPACITY);
        zone.setVehicleTypeConfigurations(Map.of(car, new ZoneVehicleConfiguration(1, 0, true, null), bike, new ZoneVehicleConfiguration(1, 0, true, null)));
        return zone;
    }
}
