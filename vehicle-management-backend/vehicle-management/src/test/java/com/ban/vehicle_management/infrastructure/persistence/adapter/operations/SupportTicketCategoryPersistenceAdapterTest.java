package com.ban.vehicle_management.infrastructure.persistence.adapter.operations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.domain.operations.supportticketcategory.model.SupportTicketCategory;
import com.ban.vehicle_management.infrastructure.mapper.operations.SupportTicketCategoryPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.SupportTicketCategoryEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.SupportTicketCategoryRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.SupportTicketRepository;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketCategoryPriority;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketCategoryStatus;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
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
class SupportTicketCategoryPersistenceAdapterTest {

    @Mock
    private SupportTicketCategoryRepository categoryRepository;

    @Mock
    private SupportTicketRepository supportTicketRepository;

    @Mock
    private SupportTicketCategoryPersistenceMapper categoryPersistenceMapper;

    @InjectMocks
    private SupportTicketCategoryPersistenceAdapter categoryPersistenceAdapter;











    @Test
    void shouldCheckUnfinishedTickets() {
        UUID categoryId = UUID.randomUUID();
        List<SupportTicketStatus> unfinishedStatuses = List.of(
                SupportTicketStatus.OPEN,
                SupportTicketStatus.IN_PROGRESS,
                SupportTicketStatus.RESOLVED
        );

        when(supportTicketRepository.existsByCategoryIdAndStatusIn(categoryId, unfinishedStatuses))
                .thenReturn(true);

        boolean hasUnfinishedTickets = categoryPersistenceAdapter.hasUnfinishedTickets(categoryId);

        assertTrue(hasUnfinishedTickets);
        verify(supportTicketRepository).existsByCategoryIdAndStatusIn(categoryId, unfinishedStatuses);
    }
}
