package com.ban.vehicle_management.infrastructure.persistence.adapter.parking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.domain.parking.lane.model.Lane;
import com.ban.vehicle_management.infrastructure.mapper.parking.LanePersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.LaneEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.GateRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.LaneRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingSessionRepository;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSessionStatus;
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
class LanePersistenceAdapterTest {

    @Mock
    private LaneRepository laneRepository;

    @Mock
    private GateRepository gateRepository;

    @Mock
    private ParkingSessionRepository parkingSessionRepository;

    @Mock
    private LanePersistenceMapper lanePersistenceMapper;

    @InjectMocks
    private LanePersistenceAdapter lanePersistenceAdapter;















    @Test
    void shouldCheckOpenSessionsInZone() {
        UUID zoneId = UUID.randomUUID();

        when(parkingSessionRepository.existsByZoneIdAndStatus(zoneId, ParkingSessionStatus.OPEN))
                .thenReturn(true);

        boolean result = lanePersistenceAdapter.hasOpenSessionsInZone(zoneId);

        assertTrue(result);
        verify(parkingSessionRepository).existsByZoneIdAndStatus(zoneId, ParkingSessionStatus.OPEN);
    }

    @Test
    void shouldCheckOtherActiveOutLaneInZone() {
        UUID zoneId = UUID.randomUUID();
        UUID excludedLaneId = UUID.randomUUID();

        when(laneRepository.existsOtherLaneInZoneByStatusAndDirection(
                zoneId,
                excludedLaneId,
                LaneStatus.ACTIVE,
                LaneDirection.OUT
        )).thenReturn(true);

        boolean result = lanePersistenceAdapter.hasOtherActiveOutLaneInZone(zoneId, excludedLaneId);

        assertTrue(result);
        verify(laneRepository).existsOtherLaneInZoneByStatusAndDirection(
                zoneId,
                excludedLaneId,
                LaneStatus.ACTIVE,
                LaneDirection.OUT
        );
    }
}