package com.ban.vehicle_management.infrastructure.persistence.adapter.operations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.domain.operations.shiftassignment.model.ShiftAssignment;
import com.ban.vehicle_management.infrastructure.mapper.operations.ShiftAssignmentPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.ShiftAssignmentEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.ShiftAssignmentRepository;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftAssignmentStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class ShiftAssignmentPersistenceAdapterTest {

    @Mock
    private ShiftAssignmentRepository repository;

    @Mock
    private ShiftAssignmentPersistenceMapper mapper;

    @InjectMocks
    private ShiftAssignmentPersistenceAdapter adapter;







    @Test
    void shouldLockAssignmentById() {
        UUID assignmentId = UUID.randomUUID();
        ShiftAssignmentEntity entity = new ShiftAssignmentEntity();
        ShiftAssignment domain = new ShiftAssignment();

        when(repository.findByIdForUpdate(assignmentId))
                .thenReturn(Optional.of(entity));
        when(mapper.toDomain(entity)).thenReturn(domain);

        Optional<ShiftAssignment> result =
                adapter.findByIdForUpdate(assignmentId);

        assertTrue(result.isPresent());
        verify(repository).findByIdForUpdate(assignmentId);
    }

    @Test
    void shouldLockMultipleAssignments() {
        Set<UUID> ids = Set.of(UUID.randomUUID(), UUID.randomUUID());
        ShiftAssignmentEntity entity = new ShiftAssignmentEntity();
        ShiftAssignment domain = new ShiftAssignment();

        when(repository.findAllByIdsForUpdate(ids))
                .thenReturn(List.of(entity));
        when(mapper.toDomain(entity)).thenReturn(domain);

        List<ShiftAssignment> result =
                adapter.findAllByIdsForUpdate(ids);

        assertEquals(1, result.size());
    }





    @Test
    void shouldApplyDynamicFilters() {
        ShiftAssignmentEntity entity = new ShiftAssignmentEntity();
        ShiftAssignment domain = new ShiftAssignment();

        when(repository.findAll(any(Specification.class)))
                .thenReturn(List.of(entity));
        when(mapper.toDomain(entity)).thenReturn(domain);

        List<ShiftAssignment> result = adapter.findAll(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                ShiftAssignmentStatus.ACTIVE,
                LocalDate.of(2026, 7, 6),
                LocalDate.of(2026, 7, 12),
                ShiftType.MORNING
        );

        assertEquals(1, result.size());
        assertSame(domain, result.getFirst());
    }



    @Test
    void shouldReturnEmptyWhenShiftIdCollectionIsEmpty() {
        List<ShiftAssignment> result = adapter.findByShiftIds(
                List.of(),
                ShiftAssignmentStatus.ACTIVE
        );

        assertTrue(result.isEmpty());
        verify(repository, never())
                .findAllByShiftIdInAndStatusOrderByCreatedAtAsc(
                        any(),
                        any()
                );
    }


}
