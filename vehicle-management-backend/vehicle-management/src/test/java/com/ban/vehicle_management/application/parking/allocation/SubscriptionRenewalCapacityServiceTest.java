package com.ban.vehicle_management.application.parking.allocation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ban.vehicle_management.application.parking.availability.ParkingAvailabilityQuery;
import com.ban.vehicle_management.application.parking.availability.ParkingVehicleAdmissionPortIn;
import com.ban.vehicle_management.application.parking.capacityallocation.port.out.SubscriptionCapacityAllocationPortOut;
import com.ban.vehicle_management.application.parking.capacityallocation.port.out.SubscriptionRenewalHoldPortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.parking.capacityallocation.model.SubscriptionCapacityAllocation;
import com.ban.vehicle_management.domain.parking.capacityallocation.model.SubscriptionRenewalHold;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleConfiguration;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SubscriptionRenewalCapacityServiceTest {
    @Mock SubscriptionCapacityAllocationPortOut capacities;
    @Mock ParkingSpaceAllocationPortOut allocations;
    @Mock ParkingSpacePortOut spaces;
    @Mock ZonePortOut zones;
    @Mock SubscriptionRenewalHoldPortOut holds;
    @Mock ParkingVehicleAdmissionPortIn admission;
    @Mock ParkingAvailabilityQuery availability;
    @InjectMocks SubscriptionRenewalCapacityService service;
    private final UUID typeId = UUID.randomUUID(), zoneId = UUID.randomUUID(), renewalId = UUID.randomUUID();
    private final LocalDate from = LocalDate.of(2027, 1, 1), to = from.plusDays(29);

    @Test
    void lastPlaceIsReservedForTheWholeRenewalInterval() {
        Subscription subscription = fixture();
        Instant expiry = Instant.now().plusSeconds(300);
        service.reserve(subscription, renewalId, from, to, expiry);
        ArgumentCaptor<SubscriptionRenewalHold> saved = ArgumentCaptor.forClass(SubscriptionRenewalHold.class);
        verify(holds).save(saved.capture());
        assertEquals(from, saved.getValue().getEffectiveFrom()); assertEquals(to, saved.getValue().getEffectiveTo());
        assertEquals(expiry, saved.getValue().getExpiresAt()); assertEquals(typeId, saved.getValue().getVehicleTypeId());
        verify(capacities).maxConcurrentReservations(zoneId, typeId, from, to, null);
    }

    @Test
    void fullFuturePeriodRejectsRenewalBeforeGrantingAnotherRight() {
        Subscription subscription = fixture();
        when(capacities.maxConcurrentReservations(zoneId, typeId, from, to, null)).thenReturn(1L);
        assertThrows(ConflictException.class, () -> service.reserve(subscription, renewalId, from, to, Instant.now().plusSeconds(300)));
        verify(holds, never()).save(any());
    }

    @Test
    void preStopHoldMayCompleteWithoutRequiringNewAdmissionOrExtendingItsTtl() {
        Subscription subscription = new Subscription(); subscription.setParkingLotId(UUID.randomUUID());
        Zone zone = new Zone(); zone.setParkingLotId(subscription.getParkingLotId());
        var hold = hold(Instant.now().plusSeconds(300));
        Instant expiry = hold.getExpiresAt();
        when(holds.findByRenewalId(renewalId)).thenReturn(List.of(hold));
        when(zones.findByIdForUpdate(zoneId)).thenReturn(Optional.of(zone));
        service.consume(subscription, renewalId, from, to);
        assertEquals("CONSUMED", hold.getStatus()); assertEquals(expiry, hold.getExpiresAt());
        verify(admission).requireExistingRight(zone, typeId, hold.getEstablishedAt());
        verify(admission, never()).requireNew(any(), any());
    }

    @Test
    void expiredOriginalHoldCannotComplete() {
        Subscription subscription = new Subscription(); subscription.setParkingLotId(UUID.randomUUID());
        when(holds.findByRenewalId(renewalId)).thenReturn(List.of(hold(Instant.now().minusSeconds(1))));
        when(zones.findByIdForUpdate(zoneId)).thenReturn(Optional.of(new Zone()));
        assertThrows(ConflictException.class, () -> service.consume(subscription, renewalId, from, to));
        verify(holds, never()).save(any());
    }

    private Subscription fixture() {
        Subscription subscription = new Subscription(); subscription.setSubscriptionId(UUID.randomUUID());
        var allocation = new SubscriptionCapacityAllocation(); allocation.setZoneId(zoneId); allocation.setVehicleTypeId(typeId);
        when(capacities.findLiveBySubscriptionId(subscription.getSubscriptionId())).thenReturn(Optional.of(allocation));
        Zone zone = new Zone(); zone.setZoneId(zoneId);
        zone.setVehicleTypeConfigurations(Map.of(typeId, new ZoneVehicleConfiguration(1, 0, true, null)));
        when(zones.findByIdForUpdate(zoneId)).thenReturn(Optional.of(zone));
        return subscription;
    }
    private SubscriptionRenewalHold hold(Instant expiry) {
        var hold = new SubscriptionRenewalHold(); hold.setZoneId(zoneId); hold.setVehicleTypeId(typeId); hold.setRenewalId(renewalId);
        hold.setEffectiveFrom(from); hold.setEffectiveTo(to); hold.setExpiresAt(expiry); hold.setEstablishedAt(Instant.now().minusSeconds(60));
        hold.setStatus("HELD"); return hold;
    }
}
