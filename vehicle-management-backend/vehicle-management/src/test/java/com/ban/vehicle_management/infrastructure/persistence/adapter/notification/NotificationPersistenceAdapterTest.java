package com.ban.vehicle_management.infrastructure.persistence.adapter.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.infrastructure.mapper.notification.NotificationPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.AccountEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.AccountRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.notification.NotificationRepository;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationPersistenceAdapterTest {
    @Mock private NotificationRepository notificationRepository;
    @Mock private AccountRepository accountRepository;
    @Mock private NotificationPersistenceMapper mapper;
    @InjectMocks private NotificationPersistenceAdapter adapter;

    @ParameterizedTest
    @EnumSource(AccountStatus.class)
    void shouldDistinguishExistingInactiveAccountFromMissingAccount(AccountStatus status) {
        UUID id = UUID.randomUUID();
        AccountEntity account = new AccountEntity();
        account.setStatus(status);
        when(accountRepository.findById(id)).thenReturn(Optional.of(account));
        assertEquals(Optional.of(status), adapter.findAccountStatusById(id));
    }

    @Test
    void missingAccountShouldHaveNoStatus() {
        assertTrue(adapter.findAccountStatusById(UUID.randomUUID()).isEmpty());
    }

    @Test
    void broadcastShouldStillSelectOnlyActiveAccounts() {
        UUID id = UUID.randomUUID();
        adapter.findActiveAccountIdsForBroadcast(false, List.of("SYSTEM_ADMIN"), List.of(id));
        verify(accountRepository).findActiveAccountIdsForBroadcast(
                AccountStatus.ACTIVE, false, List.of("SYSTEM_ADMIN"), List.of(id));
    }
}
