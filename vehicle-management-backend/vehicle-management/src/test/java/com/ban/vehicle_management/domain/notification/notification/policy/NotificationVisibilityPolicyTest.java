package com.ban.vehicle_management.domain.notification.notification.policy;

import static org.junit.jupiter.api.Assertions.*;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.domain.notification.notification.model.NotificationUnreadSummary;
import com.ban.vehicle_management.domain.notification.notification.model.NotificationUnreadTypeCount;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NotificationVisibilityPolicyTest {
    private final NotificationPolicy policy = new NotificationPolicy();

    @ParameterizedTest
    @CsvSource({"PARTNER_ADMIN,PARKING_SCOPE_PARTNER", "PARKING_MANAGER,PARKING_SCOPE_ASSIGNED",
            "EMPLOYEE,PARKING_SCOPE_ASSIGNED", "CUSTOM_OPERATOR,PARKING_SCOPE_ASSIGNED"})
    void operationalRolesReceiveCatalogAndParkingEvents(String role, String scope) {
        var types = policy.visibleTypes(access(role, Set.of(scope), AccountStatus.ACTIVE));
        assertTrue(types.containsAll(Set.of(NotificationType.PRICE_RULE_CHANGED,
                NotificationType.PRICE_PLAN_CHANGED, NotificationType.TICKET_TYPE_CHANGED,
                NotificationType.LANE_CLOSED, NotificationType.DEVICE_OFFLINE)));
    }

    @ParameterizedTest
    @CsvSource({"CUSTOMER,SUBSCRIPTION_READ_OWN", "SYSTEM_ADMIN,PARKING_SCOPE_PLATFORM"})
    void nonOperationalRolesKeepPersonalEventsButNotInternalEvents(String role, String permission) {
        var types = policy.visibleTypes(access(role, Set.of(permission), AccountStatus.ACTIVE));
        for (var type : List.of(NotificationType.PRICE_RULE_CHANGED, NotificationType.PRICE_PLAN_CHANGED,
                NotificationType.TICKET_TYPE_CHANGED, NotificationType.SHIFT_ASSIGNED,
                NotificationType.SUPPORT_TICKET_ASSIGNED)) assertFalse(types.contains(type));
        assertTrue(types.containsAll(Set.of(NotificationType.SUBSCRIPTION_APPROVED,
                NotificationType.SUPPORT_TICKET_CREATED, NotificationType.SUPPORT_TICKET_RESPONDED,
                NotificationType.ACCOUNT_ACCESS_CHANGED, NotificationType.ACCOUNT_STATUS_CHANGED)));
    }

    @Test void pendingRoleCannotReceiveOperationalEventsFromAssignedPermissions() {
        assertFalse(policy.visibleTypes(access("EMPLOYEE", Set.of("PARKING_SCOPE_ASSIGNED"), AccountStatus.PENDING))
                .contains(NotificationType.PRICE_RULE_CHANGED));
    }

    @Test void summaryCountsAllVisibleTypesBeyondThePreviewLimit() {
        var summary = NotificationUnreadSummary.from(List.of(
                new NotificationUnreadTypeCount(NotificationType.SUBSCRIPTION_REQUESTED, 23),
                new NotificationUnreadTypeCount(NotificationType.SUPPORT_TICKET_RESPONDED, 29),
                new NotificationUnreadTypeCount(NotificationType.ACCOUNT_ACCESS_CHANGED, 5)));
        assertEquals(57, summary.unreadCount());
        assertEquals(29L, summary.unreadCountByType().get(NotificationType.SUPPORT_TICKET_RESPONDED));
        assertEquals(0, NotificationUnreadSummary.from(List.of()).unreadCount());
    }

    private CurrentAccountAccess access(String role, Set<String> permissions, AccountStatus status) {
        return new CurrentAccountAccess(UUID.randomUUID(), "subject", "actor", "actor@example.test",
                UUID.randomUUID(), role, true, true, Set.of(UUID.randomUUID()), Set.of(UUID.randomUUID()),
                status, EmployeeStatus.ACTIVE, null, null, false, permissions);
    }
}
