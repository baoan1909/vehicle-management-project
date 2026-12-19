package com.ban.vehicle_management.infrastructure.persistence.adapter.notification;

import com.ban.vehicle_management.application.notification.notification.port.out.NotificationPortOut;
import com.ban.vehicle_management.application.iam.account.port.out.AccountAuthorizationPortOut;
import com.ban.vehicle_management.domain.notification.notification.model.Notification;
import com.ban.vehicle_management.domain.notification.notification.model.NotificationUnreadTypeCount;
import com.ban.vehicle_management.domain.notification.notification.policy.NotificationPolicy;
import com.ban.vehicle_management.infrastructure.mapper.notification.NotificationPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.notification.NotificationEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.AccountRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.notification.NotificationRepository;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationChannel;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationGroup;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
public class NotificationPersistenceAdapter implements NotificationPortOut {

    private final NotificationRepository notificationRepository;
    private final AccountRepository accountRepository;
    private final NotificationPersistenceMapper notificationPersistenceMapper;
    private final AccountAuthorizationPortOut accountAuthorizationPortOut;
    private final NotificationPolicy notificationPolicy = new NotificationPolicy();

    public NotificationPersistenceAdapter(
            NotificationRepository notificationRepository,
            AccountRepository accountRepository,
            NotificationPersistenceMapper notificationPersistenceMapper,
            AccountAuthorizationPortOut accountAuthorizationPortOut
    ) {
        this.notificationRepository = notificationRepository;
        this.accountRepository = accountRepository;
        this.notificationPersistenceMapper = notificationPersistenceMapper;
        this.accountAuthorizationPortOut = accountAuthorizationPortOut;
    }

    @Override
    public Notification save(Notification notification) {
        NotificationEntity savedEntity = notificationRepository.saveAndFlush(
                notificationPersistenceMapper.toEntity(notification)
        );
        return notificationPersistenceMapper.toDomain(savedEntity);
    }

    @Override
    public List<Notification> saveAll(List<Notification> notifications) {
        if (notifications == null || notifications.isEmpty()) {
            return List.of();
        }
        List<NotificationEntity> savedEntities = notificationRepository.saveAllAndFlush(
                notificationPersistenceMapper.toEntities(notifications)
        );
        return notificationPersistenceMapper.toDomains(savedEntities);
    }

    @Override
    public Optional<Notification> findByIdAndAccountId(UUID notificationId, UUID accountId) {
        return notificationRepository.findById(notificationId)
                .filter(notification -> accountId.equals(notification.getAccountId()))
                .filter(notification -> notification.getChannel() == NotificationChannel.WEB)
                .filter(notification -> notification.getStatus() != NotificationStatus.FAILED)
                .filter(notification -> isTypeVisibleToAccount(accountId, notification.getNotificationType()))
                .map(notificationPersistenceMapper::toDomain);
    }

    @Override
    public List<Notification> findByAccountId(UUID accountId, boolean unreadOnly, Instant beforeCreatedAt, int limit) {
        return findByAccountId(accountId, unreadOnly, beforeCreatedAt, limit, null);
    }

    @Override
    public List<Notification> findByAccountId(UUID accountId, boolean unreadOnly, Instant beforeCreatedAt, int limit,
            NotificationGroup group) {
        PageRequest pageRequest = PageRequest.of(0, limit);
        Set<NotificationType> visibleTypes = visibleTypes(accountId);
        if (group != null) visibleTypes = visibleTypes.stream().filter(group::includes)
                .collect(java.util.stream.Collectors.toSet());
        if (visibleTypes.isEmpty()) return List.of();
        List<NotificationEntity> notifications = notificationRepository.findVisibleByAccountId(
                accountId,
                NotificationChannel.WEB,
                visibleTypes,
                beforeCreatedAt,
                unreadOnly,
                NotificationStatus.FAILED,
                NotificationStatus.READ,
                pageRequest
        );
        return notificationPersistenceMapper.toDomains(notifications);
    }

    @Override
    public List<UUID> findExistingBroadcastIdsForAccount(UUID accountId, List<UUID> broadcastIds) {
        if (broadcastIds == null || broadcastIds.isEmpty()) {
            return List.of();
        }
        return notificationRepository.findBroadcastIdsByAccountIdAndBroadcastIdIn(accountId, broadcastIds);
    }

    @Override
    public List<NotificationUnreadTypeCount> countUnreadByAccountId(UUID accountId) {
        Set<NotificationType> visibleTypes = visibleTypes(accountId);
        if (visibleTypes.isEmpty()) return List.of();
        return notificationPersistenceMapper.toUnreadTypeCounts(notificationRepository.countVisibleUnreadByAccountId(
                accountId,
                NotificationChannel.WEB,
                visibleTypes,
                NotificationStatus.FAILED,
                NotificationStatus.READ
        ));
    }

    @Override
    public boolean isTypeVisibleToAccount(UUID accountId, NotificationType notificationType) {
        return notificationType != null && visibleTypes(accountId).contains(notificationType);
    }

    private Set<NotificationType> visibleTypes(UUID accountId) {
        return accountAuthorizationPortOut.findByAccountId(accountId)
                .map(notificationPolicy::visibleTypes)
                .orElse(Set.of());
    }

    @Override
    public int markAllReadByAccountId(UUID accountId, Instant readAt) {
        Set<NotificationType> visibleTypes = visibleTypes(accountId);
        if (visibleTypes.isEmpty()) return 0;
        return notificationRepository.markAllReadByAccountId(
                accountId,
                NotificationChannel.WEB,
                visibleTypes,
                NotificationStatus.READ,
                NotificationStatus.FAILED,
                readAt
        );
    }

    @Override
    public List<Notification> findPendingRealtimeNotifications(UUID accountId, Instant createdAtFrom) {
        Set<NotificationType> visibleTypes = visibleTypes(accountId);
        if (visibleTypes.isEmpty()) return List.of();
        List<NotificationEntity> notifications = notificationRepository
                .findByAccountIdAndChannelAndNotificationTypeInAndStatusAndReadAtIsNullAndRealtimeDeliveredAtIsNullAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(
                        accountId,
                        NotificationChannel.WEB,
                        visibleTypes,
                        NotificationStatus.SENT,
                        createdAtFrom
                );
        return notificationPersistenceMapper.toDomains(notifications);
    }

    @Override
    public int markRealtimeDelivered(UUID notificationId, Instant deliveredAt) {
        return notificationRepository.markRealtimeDeliveredById(notificationId, deliveredAt);
    }

    @Override
    public int markRealtimeDelivered(List<UUID> notificationIds, Instant deliveredAt) {
        if (notificationIds == null || notificationIds.isEmpty()) {
            return 0;
        }
        return notificationRepository.markRealtimeDeliveredByIdIn(notificationIds, deliveredAt);
    }

    @Override
    public Optional<AccountStatus> findAccountStatusById(UUID accountId) {
        return accountRepository.findById(accountId)
                .map(account -> account.getStatus());
    }

    @Override
    public List<UUID> findActiveAccountIdsForBroadcast(
            boolean allActiveAccounts,
            List<String> roleCodes,
            List<UUID> accountIds
    ) {
        List<String> resolvedRoleCodes = roleCodes == null || roleCodes.isEmpty() ? List.of("") : roleCodes;
        List<UUID> resolvedAccountIds = accountIds == null || accountIds.isEmpty()
                ? List.of(new UUID(0L, 0L))
                : accountIds;
        return accountRepository.findActiveAccountIdsForBroadcast(
                AccountStatus.ACTIVE,
                allActiveAccounts,
                resolvedRoleCodes,
                resolvedAccountIds
        );
    }
}
