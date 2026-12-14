package com.ban.vehicle_management.infrastructure.persistence.adapter.parking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.infrastructure.mapper.parking.ParkingLotPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.ParkingLotEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingLotRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.GateRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.LaneRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ZoneRepository;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.enumeration.parking.LayoutStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class ParkingLotPersistenceAdapterTest {

    @Mock
    private ParkingLotRepository parkingLotRepository;

    @Mock
    private ParkingLotPersistenceMapper parkingLotPersistenceMapper;

    @Mock
    private ZoneRepository zoneRepository;

    @Mock
    private GateRepository gateRepository;

    @Mock
    private LaneRepository laneRepository;

    @InjectMocks
    private ParkingLotPersistenceAdapter parkingLotPersistenceAdapter;











    @Test
    void shouldCheckActiveZones() {
        UUID parkingLotId = UUID.randomUUID();
        when(zoneRepository.existsByParkingLotIdAndStatus(parkingLotId, ZoneStatus.ACTIVE)).thenReturn(true);

        boolean hasActiveZones = parkingLotPersistenceAdapter.hasActiveZones(parkingLotId);

        assertTrue(hasActiveZones);
        verify(zoneRepository).existsByParkingLotIdAndStatus(parkingLotId, ZoneStatus.ACTIVE);
    }

    @Test
    void shouldAllowActivationWhenTopologyIsActiveAndNoSpaceZoneNeedsPublishedLayout() {
        UUID parkingLotId = UUID.randomUUID();
        when(parkingLotRepository.hasPublishedCatalogForActivation(parkingLotId)).thenReturn(true);
        when(parkingLotRepository.hasEnabledPublishedVehicleTypes(parkingLotId)).thenReturn(true);
        when(parkingLotRepository.hasEnabledPublishedTicketTypes(parkingLotId)).thenReturn(true);
        when(zoneRepository.existsByParkingLotIdAndStatus(parkingLotId, ZoneStatus.ACTIVE)).thenReturn(true);
        when(gateRepository.existsActiveGateByParkingLotId(parkingLotId)).thenReturn(true);
        when(laneRepository.existsActiveByParkingLotIdAndDirection(parkingLotId, LaneDirection.IN)).thenReturn(true);
        when(laneRepository.existsActiveByParkingLotIdAndDirection(parkingLotId, LaneDirection.OUT)).thenReturn(true);
        when(zoneRepository.existsByParkingLotIdAndStatusAndTrackingModeAndLayoutStatusNot(
                parkingLotId,
                ZoneStatus.ACTIVE,
                TrackingMode.SPACE,
                LayoutStatus.PUBLISHED
        )).thenReturn(false);

        assertTrue(parkingLotPersistenceAdapter.isReadyForActivation(parkingLotId));
    }

    @Test
    void shouldRejectActivationWhenActiveSpaceZoneHasNoPublishedLayout() {
        UUID parkingLotId = UUID.randomUUID();
        when(parkingLotRepository.hasPublishedCatalogForActivation(parkingLotId)).thenReturn(true);
        when(parkingLotRepository.hasEnabledPublishedVehicleTypes(parkingLotId)).thenReturn(true);
        when(parkingLotRepository.hasEnabledPublishedTicketTypes(parkingLotId)).thenReturn(true);
        when(zoneRepository.existsByParkingLotIdAndStatus(parkingLotId, ZoneStatus.ACTIVE)).thenReturn(true);
        when(gateRepository.existsActiveGateByParkingLotId(parkingLotId)).thenReturn(true);
        when(laneRepository.existsActiveByParkingLotIdAndDirection(parkingLotId, LaneDirection.IN)).thenReturn(true);
        when(laneRepository.existsActiveByParkingLotIdAndDirection(parkingLotId, LaneDirection.OUT)).thenReturn(true);
        when(zoneRepository.existsByParkingLotIdAndStatusAndTrackingModeAndLayoutStatusNot(
                parkingLotId,
                ZoneStatus.ACTIVE,
                TrackingMode.SPACE,
                LayoutStatus.PUBLISHED
        )).thenReturn(true);

        assertFalse(parkingLotPersistenceAdapter.isReadyForActivation(parkingLotId));
    }
    @Test
    void readinessRequiresBothCatalogTypesEvenWhenPricingAndTopologyAreReady() {
        var missingVehicles = new com.ban.vehicle_management.application.parking.parkinglot.model.result.ParkingLotActivationReadiness(
                true, true, true, true, true, true, false, true);
        var missingTickets = new com.ban.vehicle_management.application.parking.parkinglot.model.result.ParkingLotActivationReadiness(
                true, true, true, true, true, true, true, false);
        assertFalse(missingVehicles.ready());
        assertFalse(missingTickets.ready());
        assertTrue(missingVehicles.missingItems().stream().anyMatch(item -> item.contains("phương tiện")));
        assertTrue(missingTickets.missingItems().stream().anyMatch(item -> item.contains("loại vé")));
    }

}
