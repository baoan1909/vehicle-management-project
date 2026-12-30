package com.ban.vehicle_management.infrastructure.persistence.adapter.parking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.infrastructure.mapper.parking.ZonePersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.ZoneEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog.VehicleTypeRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.GateRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingLotRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingSessionRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ZoneRepository;
import com.ban.vehicle_management.shared.enumeration.parking.GateStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSessionStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class ZonePersistenceAdapterTest {

    @Mock
    private ZoneRepository zoneRepository;

    @Mock
    private ParkingLotRepository parkingLotRepository;

    @Mock
    private VehicleTypeRepository vehicleTypeRepository;

    @Mock
    private ParkingSessionRepository parkingSessionRepository;

    @Mock
    private ZonePersistenceMapper zonePersistenceMapper;

    @InjectMocks
    private ZonePersistenceAdapter zonePersistenceAdapter;

    @Mock
    private GateRepository gateRepository;













    @Test
    void shouldReturnTrueWhenVehicleTypeIdIsNull() {
        boolean exists = zonePersistenceAdapter.existsActiveVehicleTypeById(null);

        assertTrue(exists);
        verify(vehicleTypeRepository, never()).existsByVehicleTypeIdAndIsActiveTrue(any());
    }





    @Test
    void shouldCheckOpenSessions() {
        UUID zoneId = UUID.randomUUID();

        when(parkingSessionRepository.existsByZoneIdAndStatusIn(zoneId, java.util.List.of(ParkingSessionStatus.OPEN, ParkingSessionStatus.LOST_CARD))).thenReturn(true);

        boolean hasOpenSessions = zonePersistenceAdapter.hasOpenSessions(zoneId);

        assertTrue(hasOpenSessions);
        verify(parkingSessionRepository).existsByZoneIdAndStatusIn(zoneId, java.util.List.of(ParkingSessionStatus.OPEN, ParkingSessionStatus.LOST_CARD));
    }

    @Test
    void shouldCheckActiveGates() {
        UUID zoneId = UUID.randomUUID();

        when(gateRepository.existsByZoneIdAndStatus(zoneId, GateStatus.ACTIVE)).thenReturn(true);

        boolean hasActiveGates = zonePersistenceAdapter.hasActiveGates(zoneId);

        assertTrue(hasActiveGates);
        verify(gateRepository).existsByZoneIdAndStatus(zoneId, GateStatus.ACTIVE);
    }
}
