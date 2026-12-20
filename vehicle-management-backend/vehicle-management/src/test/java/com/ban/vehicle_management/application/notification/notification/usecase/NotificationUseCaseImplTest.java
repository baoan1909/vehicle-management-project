package com.ban.vehicle_management.application.notification.notification.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.account.port.out.AccountAuthorizationPortOut;
import com.ban.vehicle_management.application.notification.broadcastannouncement.port.out.BroadcastAnnouncementPortOut;
import com.ban.vehicle_management.application.notification.notification.mapper.NotificationCommandMapper;
import com.ban.vehicle_management.application.notification.notification.mapper.NotificationRealtimeMessageMapper;
import com.ban.vehicle_management.application.notification.notification.model.BroadcastNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.model.NotificationRealtimeMessage;
import com.ban.vehicle_management.application.notification.notification.model.NotificationRecipientCriteria;
import com.ban.vehicle_management.application.notification.notification.model.SendNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.port.out.NotificationPortOut;
import com.ban.vehicle_management.application.notification.notification.port.out.NotificationRealtimeEventPublisherPortOut;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.domain.notification.broadcastannouncement.model.BroadcastAnnouncement;
import com.ban.vehicle_management.domain.notification.notification.model.Notification;
import com.ban.vehicle_management.domain.operations.approvalrequest.policy.OnboardingApprovalPolicy;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationChannel;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.exception.ConflictException;

@ExtendWith(MockitoExtension.class)
class NotificationUseCaseImplTest {

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;

    @Mock
    private AccountAuthorizationPortOut accountAuthorizationPortOut;

    @Mock
    private NotificationPortOut notificationPortOut;

    @Mock
    private BroadcastAnnouncementPortOut broadcastAnnouncementPortOut;

    @Mock
    private NotificationRealtimeEventPublisherPortOut realtimeEventPublisher;

    @Mock
    private NotificationRealtimeMessageMapper realtimeMessageMapper;

    @Mock
    private NotificationCommandMapper notificationCommandMapper;

    @InjectMocks private NotificationUseCaseImpl notificationUseCase;

    @Test
    void shouldKeepMissingRecipientAsNotFound() {
        UUID id = UUID.randomUUID();
        assertThrows(NotFoundException.class, () -> notificationUseCase.sendWebNotification(
                new SendNotificationCommand(id, NotificationType.ACCOUNT_STATUS_CHANGED,
                        "Account status", "Account disabled", "iam", "accounts", id)));
        verify(notificationPortOut, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = {"LOCKED", "DISABLED"})
    void shouldPersistStatusChangeForLockedOrDisabledAccount(AccountStatus status) {
        UUID id = UUID.randomUUID();
        when(notificationPortOut.findAccountStatusById(id)).thenReturn(Optional.of(status));
        when(notificationCommandMapper.toDomain(any(SendNotificationCommand.class))).thenAnswer(invocation -> {
            SendNotificationCommand command = invocation.getArgument(0);
            Notification notification = new Notification();
            notification.setAccountId(command.accountId());
            notification.setNotificationType(command.notificationType());
            return notification;
        });
        when(notificationPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Notification result = notificationUseCase.sendWebNotification(new SendNotificationCommand(
                id, NotificationType.ACCOUNT_STATUS_CHANGED, "Account status", "Account disabled", "iam", "accounts", id));

        assertEquals(id, result.getAccountId());
        assertEquals(NotificationType.ACCOUNT_STATUS_CHANGED, result.getNotificationType());
        assertEquals(NotificationStatus.SENT, result.getStatus());
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = {"LOCKED", "DISABLED", "PENDING_DELETION", "DELETED"})
    void shouldRejectOrdinaryNotificationForInactiveAccount(AccountStatus status) {
        UUID id = UUID.randomUUID();
        when(notificationPortOut.findAccountStatusById(id)).thenReturn(Optional.of(status));
        assertThrows(ConflictException.class, () -> notificationUseCase.sendWebNotification(new SendNotificationCommand(
                id, NotificationType.SUPPORT_TICKET_ASSIGNED, "Ticket assigned", "Assigned", "operations", "support_tickets", id)));
        verify(notificationPortOut, never()).save(any());
    }

    @Test
    void sendWebNotification_shouldPersistSentWebNotificationAndPublishRealtimeMessage() {
        UUID accountId = UUID.randomUUID();
        SendNotificationCommand command = new SendNotificationCommand(
                accountId,
                NotificationType.SUBSCRIPTION_APPROVED,
                " Subscription approved ",
                " Your subscription is active ",
                "access_control",
                "subscriptions",
                UUID.randomUUID()
        );

        Notification savedNotification = new Notification();
        savedNotification.setNotificationId(UUID.randomUUID());
        savedNotification.setAccountId(accountId);
        savedNotification.setChannel(NotificationChannel.WEB);
        savedNotification.setNotificationType(NotificationType.SUBSCRIPTION_APPROVED);
        savedNotification.setTitle("Subscription approved");
        savedNotification.setMessage("Your subscription is active");
        savedNotification.setStatus(NotificationStatus.SENT);
        savedNotification.setSentAt(Instant.now());
        NotificationRealtimeMessage realtimeMessage = new NotificationRealtimeMessage(
                savedNotification.getNotificationId(),
                accountId,
                null,
                NotificationChannel.WEB,
                NotificationType.SUBSCRIPTION_APPROVED,
                savedNotification.getTitle(),
                savedNotification.getMessage(),
                NotificationStatus.SENT,
                Instant.parse("2026-07-30T03:00:00Z"),
                null,
                null,
                "access_control",
                "subscriptions",
                command.relatedId(),
                Instant.parse("2026-07-30T03:00:00Z")
        );

        when(notificationPortOut.findAccountStatusById(accountId)).thenReturn(Optional.of(AccountStatus.ACTIVE));
        when(notificationCommandMapper.toDomain(any(SendNotificationCommand.class))).thenAnswer(invocation -> {
            SendNotificationCommand normalizedCommand = invocation.getArgument(0);
            Notification notification = new Notification();
            notification.setAccountId(normalizedCommand.accountId());
            notification.setNotificationType(normalizedCommand.notificationType());
            notification.setTitle(normalizedCommand.title());
            notification.setMessage(normalizedCommand.message());
            notification.setRelatedSchema(normalizedCommand.relatedSchema());
            notification.setRelatedTable(normalizedCommand.relatedTable());
            notification.setRelatedId(normalizedCommand.relatedId());
            return notification;
        });
        when(notificationPortOut.save(any(Notification.class))).thenReturn(savedNotification);
        when(realtimeMessageMapper.toRealtimeMessage(savedNotification)).thenReturn(realtimeMessage);

        Notification result = notificationUseCase.sendWebNotification(command);

        ArgumentCaptor<Notification> notificationCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationPortOut).save(notificationCaptor.capture());
        Notification notificationToSave = notificationCaptor.getValue();
        assertNotNull(notificationToSave.getNotificationId());
        assertEquals(accountId, notificationToSave.getAccountId());
        assertEquals(NotificationChannel.WEB, notificationToSave.getChannel());
        assertEquals(NotificationType.SUBSCRIPTION_APPROVED, notificationToSave.getNotificationType());
        assertEquals(NotificationStatus.SENT, notificationToSave.getStatus());
        assertEquals("Subscription approved", notificationToSave.getTitle());
        assertEquals("Your subscription is active", notificationToSave.getMessage());
        assertNotNull(notificationToSave.getSentAt());
        verify(realtimeEventPublisher).publish(realtimeMessage);
        assertEquals(savedNotification, result);
    }

    @Test
    void markMyNotificationAsRead_shouldOnlyUpdateCurrentAccountNotification() {
        UUID accountId = UUID.randomUUID();
        UUID notificationId = UUID.randomUUID();
        Notification notification = new Notification();
        notification.setNotificationId(notificationId);
        notification.setAccountId(accountId);
        notification.setStatus(NotificationStatus.SENT);

        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(accountId);
        when(notificationPortOut.findByIdAndAccountId(notificationId, accountId)).thenReturn(Optional.of(notification));
        when(notificationPortOut.save(notification)).thenReturn(notification);

        Notification result = notificationUseCase.markMyNotificationAsRead(notificationId);

        assertEquals(NotificationStatus.READ, result.getStatus());
        assertNotNull(result.getReadAt());
        verify(notificationPortOut).save(notification);
    }

    @Test
    void sendBroadcastWebNotification_shouldFanOutToResolvedActiveRecipientsAndPublishEachNotification() {
        UUID firstAccountId = UUID.randomUUID();
        UUID secondAccountId = UUID.randomUUID();
        UUID relatedId = UUID.randomUUID();
        BroadcastNotificationCommand command = new BroadcastNotificationCommand(
                false,
                Set.of("employee"),
                Set.of(firstAccountId),
                null,
                NotificationType.PARKING_LOT_MAINTENANCE,
                " Maintenance notice ",
                " Parking lot is under maintenance ",
                null,
                "parking",
                "parking_lots",
                relatedId
        );

        Notification firstNotification = notification(firstAccountId, "Maintenance notice");
        Notification secondNotification = notification(secondAccountId, "Maintenance notice");
        Notification savedFirstNotification = notification(firstAccountId, "Maintenance notice");
        savedFirstNotification.setNotificationId(UUID.randomUUID());
        Notification savedSecondNotification = notification(secondAccountId, "Maintenance notice");
        savedSecondNotification.setNotificationId(UUID.randomUUID());
        NotificationRealtimeMessage firstRealtimeMessage = realtimeMessage(savedFirstNotification);
        NotificationRealtimeMessage secondRealtimeMessage = realtimeMessage(savedSecondNotification);

        when(notificationPortOut.findActiveAccountIdsForBroadcast(
                false,
                List.of("EMPLOYEE"),
                List.of(firstAccountId)
        )).thenReturn(List.of(firstAccountId, secondAccountId));
        when(notificationPortOut.isTypeVisibleToAccount(firstAccountId, NotificationType.PARKING_LOT_MAINTENANCE))
                .thenReturn(true);
        when(notificationPortOut.isTypeVisibleToAccount(secondAccountId, NotificationType.PARKING_LOT_MAINTENANCE))
                .thenReturn(true);
        when(notificationCommandMapper.toDomain(any(BroadcastNotificationCommand.class), eq(firstAccountId)))
                .thenReturn(firstNotification);
        when(notificationCommandMapper.toDomain(any(BroadcastNotificationCommand.class), eq(secondAccountId)))
                .thenReturn(secondNotification);
        when(notificationPortOut.saveAll(anyList()))
                .thenReturn(List.of(savedFirstNotification, savedSecondNotification));
        when(realtimeMessageMapper.toRealtimeMessage(savedFirstNotification)).thenReturn(firstRealtimeMessage);
        when(realtimeMessageMapper.toRealtimeMessage(savedSecondNotification)).thenReturn(secondRealtimeMessage);

        List<Notification> result = notificationUseCase.sendBroadcastWebNotification(command);

        ArgumentCaptor<List<Notification>> notificationsCaptor = ArgumentCaptor.forClass(List.class);
        verify(notificationPortOut).saveAll(notificationsCaptor.capture());
        List<Notification> notificationsToSave = notificationsCaptor.getValue();
        assertEquals(2, notificationsToSave.size());
        notificationsToSave.forEach(notification -> {
            assertNotNull(notification.getNotificationId());
            assertEquals(NotificationChannel.WEB, notification.getChannel());
            assertEquals(NotificationStatus.SENT, notification.getStatus());
            assertNotNull(notification.getSentAt());
        });
        verify(realtimeEventPublisher).publish(firstRealtimeMessage);
        verify(realtimeEventPublisher).publish(secondRealtimeMessage);
        verify(realtimeEventPublisher, times(2)).publish(any(NotificationRealtimeMessage.class));
        assertEquals(List.of(savedFirstNotification, savedSecondNotification), result);
    }

    @Test
    void sendBroadcastWebNotification_shouldExcludePendingReviewerAndRequester() {
        UUID requesterId = UUID.randomUUID();
        UUID pendingManagerId = UUID.randomUUID();
        UUID approvedManagerId = UUID.randomUUID();
        BroadcastNotificationCommand command = new BroadcastNotificationCommand(
                true,
                Set.of(),
                Set.of(),
                null,
                NotificationType.ACCOUNT_PROFILE_SUBMITTED,
                "Có hồ sơ nhân sự cần duyệt",
                "Có yêu cầu phê duyệt mới cần xử lý.",
                "/admin/account?tab=onboarding&kind=internal-employee",
                "people",
                "employees",
                UUID.randomUUID(),
                new NotificationRecipientCriteria(
                        true,
                        Set.of(OnboardingApprovalPolicy.REVIEW_EMPLOYEE_PERMISSION),
                        Set.of(requesterId),
                        true
                )
        );
        Notification notification = notification(approvedManagerId, "Có hồ sơ nhân sự cần duyệt");

        when(notificationPortOut.findActiveAccountIdsForBroadcast(true, List.of(), List.of()))
                .thenReturn(List.of(requesterId, pendingManagerId, approvedManagerId));
        when(accountAuthorizationPortOut.findByAccountId(pendingManagerId))
                .thenReturn(Optional.of(reviewerAccess(pendingManagerId, EmployeeStatus.INACTIVE)));
        when(accountAuthorizationPortOut.findByAccountId(approvedManagerId))
                .thenReturn(Optional.of(reviewerAccess(approvedManagerId, EmployeeStatus.ACTIVE)));
        when(notificationCommandMapper.toDomain(any(BroadcastNotificationCommand.class), eq(approvedManagerId)))
                .thenReturn(notification);
        when(notificationPortOut.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Notification> result = notificationUseCase.sendBroadcastWebNotification(command);

        assertEquals(1, result.size());
        assertEquals(approvedManagerId, result.get(0).getAccountId());
        verify(accountAuthorizationPortOut, never()).findByAccountId(requesterId);
    }

    @Test
    void sendBroadcastWebNotification_shouldNotResolveAuthorizationForNoOpRecipientCriteria() {
        UUID accountId = UUID.randomUUID();
        BroadcastNotificationCommand command = new BroadcastNotificationCommand(
                false,
                Set.of("CUSTOM_ROLE"),
                Set.of(),
                null,
                NotificationType.ACCOUNT_ACCESS_CHANGED,
                "Quyền truy cập đã thay đổi",
                "Quyền của vai trò đã được cập nhật.",
                null,
                "iam",
                "roles",
                UUID.randomUUID(),
                new NotificationRecipientCriteria(false, Set.of(), Set.of(), true)
        );
        Notification notification = notification(accountId, "Quyền truy cập đã thay đổi");
        notification.setNotificationType(NotificationType.ACCOUNT_ACCESS_CHANGED);

        when(notificationPortOut.findActiveAccountIdsForBroadcast(false, List.of("CUSTOM_ROLE"), List.of()))
                .thenReturn(List.of(accountId, accountId));
        when(notificationCommandMapper.toDomain(any(BroadcastNotificationCommand.class), eq(accountId)))
                .thenReturn(notification);
        when(notificationPortOut.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Notification> result = notificationUseCase.sendBroadcastWebNotification(command);

        assertEquals(1, result.size());
        verify(accountAuthorizationPortOut, never()).findByAccountId(any(UUID.class));
    }

    @Test
    void getMyNotifications_shouldMaterializeMissingActiveBroadcastAnnouncementsForCurrentRole() {
        UUID accountId = UUID.randomUUID();
        UUID broadcastId = UUID.randomUUID();
        CurrentAccountAccess currentAccount = new CurrentAccountAccess(
                accountId,
                "subject",
                "customer01",
                "customer@example.com",
                UUID.randomUUID(),
                "CUSTOMER",
                AccountStatus.ACTIVE,
                null,
                null,
                null,
                Set.of()
        );
        BroadcastAnnouncement announcement = new BroadcastAnnouncement();
        announcement.setBroadcastId(broadcastId);
        announcement.setNotificationType(NotificationType.SYSTEM_NOTICE);
        announcement.setTitle("Thông báo thay đổi giá");
        announcement.setMessage("Giá xe được thay đổi, vui lòng theo dõi.");
        announcement.setRedirectUrl("/pricing");

        Notification listedNotification = new Notification();
        listedNotification.setNotificationId(UUID.randomUUID());
        listedNotification.setAccountId(accountId);
        listedNotification.setBroadcastId(broadcastId);

        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount);
        when(broadcastAnnouncementPortOut.findActivePublishedForRole(eq("CUSTOMER"), any(Instant.class)))
                .thenReturn(List.of(announcement));
        when(notificationPortOut.findExistingBroadcastIdsForAccount(accountId, List.of(broadcastId)))
                .thenReturn(List.of());
        when(notificationPortOut.findByAccountId(eq(accountId), eq(false), any(Instant.class), eq(20)))
                .thenReturn(List.of(listedNotification));

        List<Notification> result = notificationUseCase.getMyNotifications(false, 20, null);

        ArgumentCaptor<List<Notification>> notificationsCaptor = ArgumentCaptor.forClass(List.class);
        verify(notificationPortOut).saveAll(notificationsCaptor.capture());
        Notification materializedNotification = notificationsCaptor.getValue().get(0);
        assertEquals(accountId, materializedNotification.getAccountId());
        assertEquals(broadcastId, materializedNotification.getBroadcastId());
        assertEquals(NotificationType.SYSTEM_NOTICE, materializedNotification.getNotificationType());
        assertEquals("Thông báo thay đổi giá", materializedNotification.getTitle());
        assertEquals("Giá xe được thay đổi, vui lòng theo dõi.", materializedNotification.getMessage());
        assertEquals("/pricing", materializedNotification.getRedirectUrl());
        assertEquals(NotificationChannel.WEB, materializedNotification.getChannel());
        assertEquals(NotificationStatus.SENT, materializedNotification.getStatus());
        verify(realtimeEventPublisher, never()).publish(any(NotificationRealtimeMessage.class));
        assertEquals(List.of(listedNotification), result);
    }

    @Test
    void legacyAllAccountPriceBroadcastExcludesCustomer() {
        UUID customer = UUID.randomUUID();
        when(notificationPortOut.findActiveAccountIdsForBroadcast(true, List.of(), List.of()))
                .thenReturn(List.of(customer));
        var command = new BroadcastNotificationCommand(true, null, null, null,
                NotificationType.PRICE_RULE_CHANGED, "Price changed", "Updated rule", null,
                "catalog", "price_rules", UUID.randomUUID());
        assertEquals(List.of(), notificationUseCase.sendBroadcastWebNotification(command));
        verify(notificationPortOut, never()).saveAll(anyList());
        verify(realtimeEventPublisher, never()).publish(any());
    }

    @Test
    void directPriceNotificationCannotBypassRecipientVisibility() {
        UUID customer = UUID.randomUUID();
        when(notificationPortOut.findAccountStatusById(customer)).thenReturn(Optional.of(AccountStatus.ACTIVE));
        assertThrows(com.ban.vehicle_management.shared.exception.BadRequestException.class,
                () -> notificationUseCase.sendWebNotification(new SendNotificationCommand(customer,
                        NotificationType.PRICE_RULE_CHANGED, "Price changed", "Updated rule", "catalog",
                        "price_rules", UUID.randomUUID())));
        verify(notificationPortOut, never()).save(any());
    }

    private Notification notification(UUID accountId, String title) {
        Notification notification = new Notification();
        notification.setAccountId(accountId);
        notification.setNotificationType(NotificationType.PARKING_LOT_MAINTENANCE);
        notification.setTitle(title);
        notification.setMessage("Parking lot is under maintenance");
        notification.setRelatedSchema("parking");
        notification.setRelatedTable("parking_lots");
        notification.setRelatedId(UUID.randomUUID());
        return notification;
    }

    private CurrentAccountAccess reviewerAccess(UUID accountId, EmployeeStatus employeeStatus) {
        return new CurrentAccountAccess(
                accountId,
                "subject",
                "manager",
                "manager@example.com",
                UUID.randomUUID(),
                "CUSTOM_APPROVER",
                AccountStatus.ACTIVE,
                employeeStatus,
                null,
                null,
                Set.of(OnboardingApprovalPolicy.REVIEW_EMPLOYEE_PERMISSION)
        );
    }

    private NotificationRealtimeMessage realtimeMessage(Notification notification) {
        return new NotificationRealtimeMessage(
                notification.getNotificationId(),
                notification.getAccountId(),
                null,
                NotificationChannel.WEB,
                notification.getNotificationType(),
                notification.getTitle(),
                notification.getMessage(),
                NotificationStatus.SENT,
                Instant.parse("2026-07-30T03:00:00Z"),
                null,
                null,
                notification.getRelatedSchema(),
                notification.getRelatedTable(),
                notification.getRelatedId(),
                Instant.parse("2026-07-30T03:00:00Z")
        );
    }
}
