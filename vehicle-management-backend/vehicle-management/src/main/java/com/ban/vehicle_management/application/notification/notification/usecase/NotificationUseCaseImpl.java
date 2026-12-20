package com.ban.vehicle_management.application.notification.notification.usecase;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationGroup;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.account.port.out.AccountAuthorizationPortOut;
import com.ban.vehicle_management.application.notification.broadcastannouncement.port.out.BroadcastAnnouncementPortOut;
import com.ban.vehicle_management.application.notification.notification.mapper.NotificationCommandMapper;
import com.ban.vehicle_management.application.notification.notification.mapper.NotificationRealtimeMessageMapper;
import com.ban.vehicle_management.application.notification.notification.model.BroadcastNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.model.NotificationRecipientCriteria;
import com.ban.vehicle_management.application.notification.notification.model.SendNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.application.notification.notification.port.out.NotificationPortOut;
import com.ban.vehicle_management.application.notification.notification.port.out.NotificationRealtimeEventPublisherPortOut;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.domain.notification.broadcastannouncement.model.BroadcastAnnouncement;
import com.ban.vehicle_management.domain.notification.notification.model.Notification;
import com.ban.vehicle_management.domain.notification.notification.model.NotificationUnreadSummary;
import com.ban.vehicle_management.domain.notification.notification.policy.NotificationPolicy;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.transaction.TransactionalEvents;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationUseCaseImpl implements NotificationPortIn {

    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 100;

    private final CurrentAccountPortIn currentAccountPortIn;
    private final AccountAuthorizationPortOut accountAuthorizationPortOut;
    private final NotificationPortOut notificationPortOut;
    private final BroadcastAnnouncementPortOut broadcastAnnouncementPortOut;
    private final NotificationRealtimeEventPublisherPortOut realtimeEventPublisher;
    private final NotificationRealtimeMessageMapper realtimeMessageMapper;
    private final NotificationCommandMapper notificationCommandMapper;
    private final NotificationPolicy notificationPolicy = new NotificationPolicy();

    public NotificationUseCaseImpl(
            CurrentAccountPortIn currentAccountPortIn,
            AccountAuthorizationPortOut accountAuthorizationPortOut,
            NotificationPortOut notificationPortOut,
            BroadcastAnnouncementPortOut broadcastAnnouncementPortOut,
            NotificationRealtimeEventPublisherPortOut realtimeEventPublisher,
            NotificationRealtimeMessageMapper realtimeMessageMapper,
            NotificationCommandMapper notificationCommandMapper
    ) {
        this.currentAccountPortIn = currentAccountPortIn;
        this.accountAuthorizationPortOut = accountAuthorizationPortOut;
        this.notificationPortOut = notificationPortOut;
        this.broadcastAnnouncementPortOut = broadcastAnnouncementPortOut;
        this.realtimeEventPublisher = realtimeEventPublisher;
        this.realtimeMessageMapper = realtimeMessageMapper;
        this.notificationCommandMapper = notificationCommandMapper;
    }

    @Override
    @Transactional
    public Notification sendWebNotification(SendNotificationCommand command) {
        SendNotificationCommand normalizedCommand = notificationPolicy.normalizeCommand(command);
        var recipientStatus = notificationPortOut.findAccountStatusById(normalizedCommand.accountId())
                .orElseThrow(() -> new NotFoundException("Account not found"));
        notificationPolicy.validateRecipient(recipientStatus, normalizedCommand.notificationType());
        if (notificationPolicy.isRoleRestricted(normalizedCommand.notificationType())
                && !notificationPortOut.isTypeVisibleToAccount(
                        normalizedCommand.accountId(), normalizedCommand.notificationType())) {
            throw new BadRequestException("Notification is not available to the recipient's role");
        }

        Instant now = Instant.now();
        Notification notification = notificationCommandMapper.toDomain(normalizedCommand);
        notificationPolicy.initializeWebNotification(notification, UUID.randomUUID(), now);

        Notification savedNotification = notificationPortOut.save(notification);
        TransactionalEvents.runAfterCommit(() ->
                realtimeEventPublisher.publish(realtimeMessageMapper.toRealtimeMessage(savedNotification))
        );
        return savedNotification;
    }

    @Override
    @Transactional
    public List<Notification> sendBroadcastWebNotification(BroadcastNotificationCommand command) {
        BroadcastNotificationCommand normalizedCommand = notificationPolicy.normalizeBroadcastCommand(command);
        List<UUID> candidateAccountIds = notificationPortOut.findActiveAccountIdsForBroadcast(
                normalizedCommand.allActiveAccounts(),
                normalizedCommand.roleCodes().stream().toList(),
                normalizedCommand.accountIds().stream().toList()
        );
        List<UUID> recipientAccountIds = filterEligibleRecipients(
                candidateAccountIds,
                normalizedCommand.recipientCriteria()
        ).stream()
                .filter(accountId -> !notificationPolicy.isRoleRestricted(normalizedCommand.notificationType())
                        || notificationPortOut.isTypeVisibleToAccount(accountId, normalizedCommand.notificationType()))
                .toList();
        if (recipientAccountIds.isEmpty()) {
            if (notificationPolicy.isRoleRestricted(normalizedCommand.notificationType())) {
                return List.of();
            }
            if (normalizedCommand.recipientCriteria() != null
                    && normalizedCommand.recipientCriteria().allowNoRecipients()) {
                return List.of();
            }
            throw new BadRequestException("Broadcast notification has no eligible active recipients");
        }

        Instant now = Instant.now();
        List<Notification> notifications = recipientAccountIds.stream()
                .map(accountId -> {
                    Notification notification = notificationCommandMapper.toDomain(normalizedCommand, accountId);
                    notificationPolicy.initializeWebNotification(notification, UUID.randomUUID(), now);
                    return notification;
                })
                .toList();
        List<Notification> savedNotifications = notificationPortOut.saveAll(notifications);
        TransactionalEvents.runAfterCommit(() -> savedNotifications.stream()
                .map(realtimeMessageMapper::toRealtimeMessage)
                .forEach(realtimeEventPublisher::publish)
        );
        return savedNotifications;
    }

    private List<UUID> filterEligibleRecipients(
            List<UUID> candidateAccountIds,
            NotificationRecipientCriteria criteria
    ) {
        if (criteria == null) {
            return candidateAccountIds;
        }
        if (!criteria.requireBusinessAccess()
                && criteria.requiredAnyPermissionCodes().isEmpty()
                && criteria.excludedAccountIds().isEmpty()) {
            return candidateAccountIds.stream().distinct().toList();
        }
        return candidateAccountIds.stream()
                .distinct()
                .filter(accountId -> !criteria.excludedAccountIds().contains(accountId))
                .filter(accountId -> accountAuthorizationPortOut.findByAccountId(accountId)
                        .filter(access -> !criteria.requireBusinessAccess() || access.canUseBusinessPermissions())
                        .filter(access -> hasAnyPermission(access, criteria.requiredAnyPermissionCodes()))
                        .isPresent())
                .toList();
    }

    private boolean hasAnyPermission(CurrentAccountAccess access, Set<String> requiredPermissionCodes) {
        return requiredPermissionCodes.isEmpty()
                || requiredPermissionCodes.stream().anyMatch(access.getEffectivePermissionCodes()::contains);
    }

    @Override
    @Transactional
    public List<Notification> getMyNotifications(boolean unreadOnly, int limit, Instant beforeCreatedAt) {
        return getMyNotifications(unreadOnly, limit, beforeCreatedAt, null);
    }

    @Override
    @Transactional
    public List<Notification> getMyNotifications(boolean unreadOnly, int limit, Instant beforeCreatedAt,
            NotificationGroup group) {
        CurrentAccountAccess currentAccount = currentAccountPortIn.getCurrentAccountOrThrow();
        UUID accountId = currentAccount.accountId();
        materializeActiveBroadcastAnnouncementsForAccount(currentAccount);
        if (group == null) return notificationPortOut.findByAccountId(
                accountId,
                unreadOnly,
                beforeCreatedAt == null ? Instant.now().plusSeconds(1) : beforeCreatedAt,
                normalizeLimit(limit)
        );
        return notificationPortOut.findByAccountId(accountId, unreadOnly,
                beforeCreatedAt == null ? Instant.now().plusSeconds(1) : beforeCreatedAt, normalizeLimit(limit), group);
    }

    @Override
    @Transactional
    public NotificationUnreadSummary countMyUnread() {
        CurrentAccountAccess currentAccount = currentAccountPortIn.getCurrentAccountOrThrow();
        materializeActiveBroadcastAnnouncementsForAccount(currentAccount);
        return NotificationUnreadSummary.from(notificationPortOut.countUnreadByAccountId(currentAccount.accountId()));
    }

    @Override
    @Transactional
    public Notification markMyNotificationAsRead(UUID notificationId) {
        if (notificationId == null) {
            throw new BadRequestException("notificationId must not be null");
        }
        UUID accountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        Notification notification = notificationPortOut.findByIdAndAccountId(notificationId, accountId)
                .orElseThrow(() -> new NotFoundException("Notification not found"));
        notificationPolicy.markRead(notification, Instant.now());
        return notificationPortOut.save(notification);
    }

    @Override
    @Transactional
    public void markAllMyNotificationsAsRead() {
        notificationPortOut.markAllReadByAccountId(
                currentAccountPortIn.getCurrentAccountIdOrThrow(),
                Instant.now()
        );
    }

    private int normalizeLimit(int limit) {
        if (limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private void materializeActiveBroadcastAnnouncementsForAccount(CurrentAccountAccess currentAccount) {
        if (currentAccount == null || currentAccount.accountId() == null) {
            return;
        }
        if (!AccountStatus.ACTIVE.equals(currentAccount.status())) {
            return;
        }

        Instant now = Instant.now();
        List<BroadcastAnnouncement> activeAnnouncements = broadcastAnnouncementPortOut.findActivePublishedForRole(
                currentAccount.roleCode(),
                now
        ).stream()
                .filter(announcement -> notificationPolicy.visibleTypes(currentAccount)
                        .contains(announcement.getNotificationType()))
                .toList();
        if (activeAnnouncements.isEmpty()) {
            return;
        }

        List<UUID> activeBroadcastIds = activeAnnouncements.stream()
                .map(BroadcastAnnouncement::getBroadcastId)
                .filter(broadcastId -> broadcastId != null)
                .toList();
        if (activeBroadcastIds.isEmpty()) {
            return;
        }

        Set<UUID> existingBroadcastIds = notificationPortOut.findExistingBroadcastIdsForAccount(
                currentAccount.accountId(),
                activeBroadcastIds
        ).stream().collect(Collectors.toSet());

        List<Notification> missingNotifications = activeAnnouncements.stream()
                .filter(announcement -> announcement.getBroadcastId() != null)
                .filter(announcement -> !existingBroadcastIds.contains(announcement.getBroadcastId()))
                .map(announcement -> toNotificationForCurrentAccount(announcement, currentAccount.accountId(), now))
                .toList();
        if (!missingNotifications.isEmpty()) {
            notificationPortOut.saveAll(missingNotifications);
        }
    }

    private Notification toNotificationForCurrentAccount(
            BroadcastAnnouncement announcement,
            UUID accountId,
            Instant now
    ) {
        Notification notification = new Notification();
        notification.setAccountId(accountId);
        notification.setBroadcastId(announcement.getBroadcastId());
        notification.setNotificationType(announcement.getNotificationType());
        notification.setTitle(announcement.getTitle());
        notification.setMessage(announcement.getMessage());
        notification.setRedirectUrl(announcement.getRedirectUrl());
        notification.setRelatedSchema(announcement.getRelatedSchema());
        notification.setRelatedTable(announcement.getRelatedTable());
        notification.setRelatedId(announcement.getRelatedId());
        notificationPolicy.initializeWebNotification(notification, UUID.randomUUID(), now);
        return notification;
    }
}
