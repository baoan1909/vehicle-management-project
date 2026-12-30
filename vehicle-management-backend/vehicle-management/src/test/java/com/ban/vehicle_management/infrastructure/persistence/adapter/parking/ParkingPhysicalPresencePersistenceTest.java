package com.ban.vehicle_management.infrastructure.persistence.adapter.parking;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ban.vehicle_management.infrastructure.mapper.parking.ParkingSessionPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingSessionRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.ParkingSessionEntity;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSessionStatus;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ParkingPhysicalPresencePersistenceTest {
    @Mock ParkingSessionRepository parkingSessionRepository;
    @Mock ParkingSessionPersistenceMapper parkingSessionPersistenceMapper;
    @InjectMocks ParkingSessionPersistenceAdapter adapter;

    @Test
    void lostCardStillOccupiesItsZoneAndPreventsSlotRemoval() {
        UUID zone = UUID.randomUUID(), space = UUID.randomUUID();
        var statuses = List.of(ParkingSessionStatus.OPEN, ParkingSessionStatus.LOST_CARD);
        var row = new ParkingSessionEntity(); row.setStatus(ParkingSessionStatus.LOST_CARD);
        var session = new ParkingSession(); session.setStatus(ParkingSessionStatus.LOST_CARD);
        when(parkingSessionRepository.findByZoneIdAndStatusIn(zone, statuses)).thenReturn(List.of(row));
        when(parkingSessionPersistenceMapper.toDomain(row)).thenReturn(session);
        when(parkingSessionRepository.existsByParkingSpaceIdAndStatusIn(space, statuses)).thenReturn(true);
        when(parkingSessionRepository.countByZoneIdAndStatusIn(zone, statuses)).thenReturn(1L);
        assertEquals(List.of(session), adapter.findOpenByZoneId(zone));
        assertTrue(adapter.existsOpenByParkingSpaceId(space));
        assertEquals(1, adapter.countOpenByZoneId(zone));
    }
}
