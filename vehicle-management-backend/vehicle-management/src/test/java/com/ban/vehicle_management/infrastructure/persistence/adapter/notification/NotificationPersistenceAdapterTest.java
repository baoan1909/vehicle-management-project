package com.ban.vehicle_management.infrastructure.persistence.adapter.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.infrastructure.mapper.notification.NotificationPersistenceMapper;
import com.ban.vehicle_management.application.iam.account.port.out.AccountAuthorizationPortOut;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.domain.notification.notification.policy.NotificationPolicy;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationChannel;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import static org.mockito.ArgumentMatchers.*;
import java.time.Instant;
import java.util.Set;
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
    @Mock private AccountAuthorizationPortOut authorization;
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
    void listCountMarkAllAndReplayUseTheSameCustomerVisibilityBeforePagination() {
        UUID id = UUID.randomUUID();
        var customer = new CurrentAccountAccess(id, "subject", "customer", "customer@example.test",
                UUID.randomUUID(), "CUSTOMER", AccountStatus.ACTIVE, null, Set.of());
        when(authorization.findByAccountId(id)).thenReturn(Optional.of(customer));
        Set<NotificationType> visible = new NotificationPolicy().visibleTypes(customer);
        Instant now = Instant.now();
        adapter.findByAccountId(id, true, now, 20);
        adapter.countUnreadByAccountId(id);
        adapter.markAllReadByAccountId(id, now);
        adapter.findPendingRealtimeNotifications(id, now);
        verify(notificationRepository).findVisibleByAccountId(eq(id), eq(NotificationChannel.WEB), eq(visible),
                eq(now), eq(true), eq(NotificationStatus.FAILED), eq(NotificationStatus.READ), any());
        verify(notificationRepository).countVisibleUnreadByAccountId(id, NotificationChannel.WEB, visible,
                NotificationStatus.FAILED, NotificationStatus.READ);
        verify(notificationRepository).markAllReadByAccountId(id, NotificationChannel.WEB, visible,
                NotificationStatus.READ, NotificationStatus.FAILED, now);
        verify(notificationRepository)
                .findByAccountIdAndChannelAndNotificationTypeInAndStatusAndReadAtIsNullAndRealtimeDeliveredAtIsNullAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(
                        id, NotificationChannel.WEB, visible, NotificationStatus.SENT, now);
        assertTrue(!adapter.isTypeVisibleToAccount(id, NotificationType.PRICE_RULE_CHANGED));
        assertTrue(adapter.isTypeVisibleToAccount(id, NotificationType.SUPPORT_TICKET_RESPONDED));
    }

    @Test
    void notificationWithoutATypeIsNotVisible() {
        assertTrue(!adapter.isTypeVisibleToAccount(UUID.randomUUID(), null));
    }

    @Test
    void broadcastShouldStillSelectOnlyActiveAccounts() {
        UUID id = UUID.randomUUID();
        adapter.findActiveAccountIdsForBroadcast(false, List.of("SYSTEM_ADMIN"), List.of(id));
        verify(accountRepository).findActiveAccountIdsForBroadcast(
                AccountStatus.ACTIVE, false, List.of("SYSTEM_ADMIN"), List.of(id));
    }
}
