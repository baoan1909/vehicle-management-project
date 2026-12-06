package com.ban.vehicle_management.infrastructure.persistence.adapter.operations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.domain.operations.shift.model.Shift;
import com.ban.vehicle_management.infrastructure.mapper.operations.ShiftPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.ShiftEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.ShiftRepository;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftType;
import java.time.LocalDate;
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
class ShiftPersistenceAdapterTest {

    @Mock
    private ShiftRepository repository;

    @Mock
    private ShiftPersistenceMapper mapper;

    @InjectMocks
    private ShiftPersistenceAdapter adapter;







    @Test
    void shouldFindShiftByIdForUpdate() {
        UUID shiftId = UUID.randomUUID();
        ShiftEntity entity = new ShiftEntity();
        Shift domain = new Shift();

        when(repository.findByIdForUpdate(shiftId))
                .thenReturn(Optional.of(entity));
        when(mapper.toDomain(entity)).thenReturn(domain);

        Optional<Shift> result = adapter.findByIdForUpdate(shiftId);

        assertTrue(result.isPresent());
        verify(repository).findByIdForUpdate(shiftId);
    }





    @Test
    void shouldFindAndLockParkingLotWeek() {
        UUID parkingLotId = UUID.randomUUID();
        LocalDate fromDate = LocalDate.of(2026, 7, 6);
        LocalDate toDate = fromDate.plusDays(6);
        ShiftEntity entity = new ShiftEntity();
        Shift domain = new Shift();

        when(repository.findAllByWeekForUpdate(
                parkingLotId,
                fromDate,
                toDate
        )).thenReturn(List.of(entity));
        when(mapper.toDomain(entity)).thenReturn(domain);

        List<Shift> result =
                adapter.findByParkingLotAndDateRangeForUpdate(
                        parkingLotId,
                        fromDate,
                        toDate
                );

        assertEquals(1, result.size());
        verify(repository).findAllByWeekForUpdate(
                parkingLotId,
                fromDate,
                toDate
        );
    }


}
