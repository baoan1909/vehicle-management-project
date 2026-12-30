package com.ban.vehicle_management.application.parking.allocation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ban.vehicle_management.application.accesscontrol.subscription.mapper.SubscriptionRegistrationHoldMapper;
import com.ban.vehicle_management.application.parking.availability.ParkingVehicleAdmissionPortIn;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.application.people.customervehicle.port.out.CustomerVehiclePortOut;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.people.customervehicle.model.CustomerVehicle;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.domain.parking.parkingspaceallocation.model.ParkingSpaceAllocation;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceAllocationStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SubscriptionRegistrationHoldAdmissionTest {
    @Mock SubscriptionParkingAllocationService allocationService;
    @Mock ZonePortOut zonePortOut;
    @Mock ParkingSpacePortOut spacePortOut;
    @Mock ParkingSpaceAllocationPortOut allocationPortOut;
    @Mock ParkingSessionPortOut sessionPortOut;
    @Mock CustomerVehiclePortOut vehiclePortOut;
    @Mock SubscriptionRegistrationHoldMapper mapper;
    @Mock ParkingVehicleAdmissionPortIn admission;
    @InjectMocks SubscriptionRegistrationHoldService service;
    private Subscription request;
    private ParkingSpaceAllocation hold;
    private Zone zone;
    private ParkingSpace space;
    private final UUID requestId = UUID.randomUUID(), typeId = UUID.randomUUID();

    @BeforeEach
    void fixture() {
        service.setVehicleAdmission(admission);
        request = new Subscription(); request.setCustomerId(UUID.randomUUID()); request.setCustomerVehicleId(UUID.randomUUID());
        request.setParkingLotId(UUID.randomUUID()); request.setTicketTypeId(UUID.randomUUID());
        request.setRequestedEffectiveFrom(LocalDate.of(2027, 1, 1)); request.setEffectiveFrom(request.getRequestedEffectiveFrom()); request.setEffectiveTo(request.getEffectiveFrom().plusDays(29));
        zone = new Zone(); zone.setZoneId(UUID.randomUUID()); zone.setParkingLotId(request.getParkingLotId()); zone.setTrackingMode(TrackingMode.SPACE); zone.setStatus(ZoneStatus.ACTIVE);
        space = new ParkingSpace(); space.setParkingSpaceId(UUID.randomUUID()); space.setZoneId(zone.getZoneId()); space.setVehicleTypeId(typeId);
        hold = new ParkingSpaceAllocation(); hold.setAllocationId(UUID.randomUUID()); hold.setParkingSpaceId(space.getParkingSpaceId());
        hold.setRegistrationRequestId(requestId); hold.setRegistrationCustomerVehicleId(request.getCustomerVehicleId()); hold.setRegistrationTicketTypeId(request.getTicketTypeId());
        hold.setEffectiveFrom(request.getEffectiveFrom()); hold.setEffectiveTo(request.getEffectiveTo());
        hold.setAllocationStatus(ParkingSpaceAllocationStatus.HELD); hold.setCreatedAt(Instant.now().minusSeconds(120)); hold.setHoldExpiresAt(Instant.now().plusSeconds(300));
        var vehicle = new CustomerVehicle(); vehicle.setCustomerId(request.getCustomerId());
        when(vehiclePortOut.findById(request.getCustomerVehicleId())).thenReturn(Optional.of(vehicle));
        when(spacePortOut.findById(space.getParkingSpaceId())).thenReturn(Optional.of(space));
        when(zonePortOut.findById(zone.getZoneId())).thenReturn(Optional.of(zone));
    }

    @Test
    void expiredFormHoldCanRetryAsANewRequestWithoutTakingAnOutOfOrderZoneLock() {
        hold.setHoldExpiresAt(Instant.now().minusSeconds(1));
        when(allocationPortOut.findByRegistrationRequestId(requestId)).thenReturn(Optional.of(hold));
        assertFalse(service.hasValidRequestHold(request, requestId));
        verify(zonePortOut, never()).findByIdForUpdate(any());
        verify(allocationPortOut, never()).findByIdForUpdate(any());
    }

    @Test
    void livePreflightValidatesItsOwnerAndCutoffButLeavesLockOrderingToTheHoldCommand() {
        when(allocationPortOut.findByRegistrationRequestId(requestId)).thenReturn(Optional.of(hold));
        assertTrue(service.hasValidRequestHold(request, requestId));
        verify(admission).requireExistingRight(zone, typeId, hold.getCreatedAt());
        verify(zonePortOut, never()).findByIdForUpdate(any());
    }

    @Test
    void stoppedTypeCanFinishItsExistingHoldWithoutExtendingTheOriginalDeadline() {
        Instant originalDeadline = hold.getHoldExpiresAt();
        when(allocationService.registrationZones(request, typeId)).thenReturn(List.of(zone));
        when(zonePortOut.findByIdForUpdate(zone.getZoneId())).thenReturn(Optional.of(zone));
        when(allocationPortOut.findByRegistrationRequestIdForUpdate(requestId)).thenReturn(Optional.of(hold));
        when(admission.stopped(zone, typeId)).thenReturn(true);
        service.hold(request, typeId, requestId, space.getParkingSpaceId(), originalDeadline.plusSeconds(600));
        assertEquals(originalDeadline, hold.getHoldExpiresAt());
        verify(admission).requireExistingRight(zone, typeId, hold.getCreatedAt());
        verify(allocationPortOut, never()).save(any());
    }
}
