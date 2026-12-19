package com.ban.vehicle_management.domain.iam.account.model;

import static org.junit.jupiter.api.Assertions.*;

import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerApprovalStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerStatus;
import com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CurrentAccountAccessTest {
    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final UUID ROLE_ID = UUID.randomUUID();
    @Test
    void customerWithoutProfileHasClientContextButNoBusinessPermissions() {
        CurrentAccountAccess customer = access("CUSTOM_CLIENT_ROLE", Set.of("CUSTOMER_VEHICLE_READ_OWN", "SUBSCRIPTION_CREATE_OWN"),
                Set.of(), Set.of(), null, null, null, true);
        assertTrue(customer.hasCustomerContext());
        assertTrue(customer.getEffectivePermissionCodes().isEmpty());
    }
    @Test
    void customerPresentationRoleDoesNotGrantClientContextToAnInternalAccount() {
        CurrentAccountAccess internal = access("CUSTOMER", Set.of("ACCOUNT_READ_ALL", "SUPPORT_TICKET_READ_OWN"),
                Set.of(), Set.of(), EmployeeStatus.ACTIVE, null, null, true);
        assertFalse(internal.hasCustomerContext());
        CurrentAccountAccess existingCustomer = access("RENAMED_ROLE", Set.of(),
                Set.of(), Set.of(), null, CustomerStatus.ACTIVE, CustomerApprovalStatus.PENDING, true);
        assertTrue(existingCustomer.hasCustomerContext());
    }

    @Test
    void platformScopeKeepsAdminContextWithBroadCustomerGrantsForAnyRoleName() {
        Set<String> permissions = Set.of("PARKING_SCOPE_PLATFORM", "DASHBOARD_READ_ALL",
                "ACCOUNT_READ_ALL", "CUSTOMER_VEHICLE_READ_OWN", "SUBSCRIPTION_CREATE_OWN");
        for (String roleCode : java.util.List.of("SYSTEM_ADMIN", "CUSTOM_PLATFORM")) {
            CurrentAccountAccess platform = access(roleCode, permissions,
                    Set.of(), Set.of(), null, null, null, false);
            assertFalse(platform.hasCustomerContext());
            assertTrue(platform.getEffectivePermissionCodes().contains("DASHBOARD_READ_ALL"));
            CurrentAccountAccess platformWithCustomerProfile = access(roleCode, permissions,
                    Set.of(), Set.of(), null, CustomerStatus.ACTIVE, CustomerApprovalStatus.APPROVED, false);
            assertFalse(platformWithCustomerProfile.hasCustomerContext());
        }
    }

    @Test
    void staffWithACustomerRecordStillUseInternalOnboarding() {
        CurrentAccountAccess employee = access("EMPLOYEE", Set.of(), Set.of(), Set.of(),
                EmployeeStatus.ACTIVE, CustomerStatus.ACTIVE, CustomerApprovalStatus.PENDING, true);
        assertFalse(employee.hasCustomerContext());
        for (String scope : Set.of("PARKING_SCOPE_PARTNER", "PARKING_SCOPE_ASSIGNED")) {
            CurrentAccountAccess internal = access("CUSTOM_INTERNAL", Set.of(scope), Set.of(), Set.of(),
                    null, CustomerStatus.ACTIVE, CustomerApprovalStatus.PENDING, true);
            assertFalse(internal.hasCustomerContext());
        }
    }

    @Test
    void standardAndCustomRolesWithSameStateHaveSameEffectivePermissions() {
        CurrentAccountAccess standard = access("SYSTEM_ADMIN", Set.of("ACCOUNT_READ_ALL"),
                Set.of(), Set.of(), null, null, null, false);
        CurrentAccountAccess custom = access("CUSTOM_PLATFORM", Set.of("ACCOUNT_READ_ALL"),
                Set.of(), Set.of(), null, null, null, false);
        assertEquals(standard.getEffectivePermissionCodes(), custom.getEffectivePermissionCodes());
    }

    @Test
    void inactiveAccountOrRoleHasNoEffectivePermissions() {
        CurrentAccountAccess inactiveRole = new CurrentAccountAccess(
                ACCOUNT_ID, "subject", "user", "user@example.com", ROLE_ID, "CUSTOM", false,
                false, Set.of(), Set.of(), AccountStatus.ACTIVE, null, null, null, false,
                Set.of("ACCOUNT_READ_ALL"));
        CurrentAccountAccess locked = new CurrentAccountAccess(
                ACCOUNT_ID, "subject", "user", "user@example.com", ROLE_ID, "CUSTOM", true,
                false, Set.of(), Set.of(), AccountStatus.LOCKED, null, null, null, false,
                Set.of("ACCOUNT_READ_ALL"));
        assertFalse(inactiveRole.canUseBusinessPermissions());
        assertTrue(inactiveRole.getEffectivePermissionCodes().isEmpty());
        assertTrue(locked.getEffectivePermissionCodes().isEmpty());
    }

    @Test
    void customerLifecycleFiltersAllNonSupportCapabilities() {
        CurrentAccountAccess pending = access("CUSTOMER",
                Set.of("ACCOUNT_READ_ALL", "CUSTOMER_VEHICLE_READ_OWN"), Set.of(), Set.of(),
                null, CustomerStatus.ACTIVE, CustomerApprovalStatus.PENDING, true);
        assertTrue(pending.getEffectivePermissionCodes().isEmpty());
    }

    @Test
    void accessRevisionIsStableAcrossSetOrderAndIgnoresPresentationIdentityFields() {
        Set<String> first = new LinkedHashSet<>(java.util.List.of("ROLE_READ_ALL", "ACCOUNT_READ_ALL"));
        Set<String> second = new LinkedHashSet<>(java.util.List.of("ACCOUNT_READ_ALL", "ROLE_READ_ALL"));
        CurrentAccountAccess one = access("ROLE_A", first, Set.of(), Set.of(), null, null, null, false);
        CurrentAccountAccess two = new CurrentAccountAccess(
                ACCOUNT_ID, "different-subject", "different-name", "different@example.com", ROLE_ID,
                "ROLE_A", true, false, Set.of(), Set.of(), AccountStatus.ACTIVE, null, null, null,
                false, second);
        assertEquals(one.accessRevision(), two.accessRevision());
    }

    @Test
    void accessRevisionChangesForEveryAuthorizationAndNavigationInput() {
        UUID organizationId = UUID.randomUUID();
        UUID parkingLotId = UUID.randomUUID();
        CurrentAccountAccess base = access("CUSTOM", Set.of("ACCOUNT_READ_ALL"),
                Set.of(), Set.of(), EmployeeStatus.ACTIVE, null, null, false);
        assertNotEquals(base.accessRevision(), copy(base, UUID.randomUUID(), base.roleId(), base.roleCode(),
                base.roleActive(), base.hasActivePartnerOrganizationMembership(), base.status(),
                base.employeeStatus(), base.customerStatus(), base.customerApprovalStatus(),
                base.onboardingRequired(), base.permissionCodes(), base.activeOrganizationIds(),
                base.assignedParkingLotIds()).accessRevision());
        assertNotEquals(base.accessRevision(), copy(base, base.accountId(), UUID.randomUUID(), base.roleCode(),
                base.roleActive(), base.hasActivePartnerOrganizationMembership(), base.status(),
                base.employeeStatus(), base.customerStatus(), base.customerApprovalStatus(),
                base.onboardingRequired(), base.permissionCodes(), base.activeOrganizationIds(),
                base.assignedParkingLotIds()).accessRevision());
        assertNotEquals(base.accessRevision(), copy(base, base.accountId(), base.roleId(), "RENAMED_ROLE",
                base.roleActive(), base.hasActivePartnerOrganizationMembership(), base.status(),
                base.employeeStatus(), base.customerStatus(), base.customerApprovalStatus(),
                base.onboardingRequired(), base.permissionCodes(), base.activeOrganizationIds(),
                base.assignedParkingLotIds()).accessRevision());
        assertNotEquals(base.accessRevision(), copy(base, base.accountId(), base.roleId(), base.roleCode(),
                false, base.hasActivePartnerOrganizationMembership(), base.status(), base.employeeStatus(),
                base.customerStatus(), base.customerApprovalStatus(), base.onboardingRequired(),
                base.permissionCodes(), base.activeOrganizationIds(), base.assignedParkingLotIds()).accessRevision());
        assertNotEquals(base.accessRevision(), copy(base, base.accountId(), base.roleId(), base.roleCode(),
                base.roleActive(), true, base.status(), base.employeeStatus(), base.customerStatus(),
                base.customerApprovalStatus(), base.onboardingRequired(), base.permissionCodes(),
                base.activeOrganizationIds(), base.assignedParkingLotIds()).accessRevision());
        assertNotEquals(base.accessRevision(), copy(base, base.accountId(), base.roleId(), base.roleCode(),
                base.roleActive(), base.hasActivePartnerOrganizationMembership(), AccountStatus.LOCKED,
                base.employeeStatus(), base.customerStatus(), base.customerApprovalStatus(),
                base.onboardingRequired(), base.permissionCodes(), base.activeOrganizationIds(),
                base.assignedParkingLotIds()).accessRevision());
        assertNotEquals(base.accessRevision(), access("CUSTOM", Set.of("ROLE_READ_ALL"),
                Set.of(), Set.of(), EmployeeStatus.ACTIVE, null, null, false).accessRevision());
        assertNotEquals(base.accessRevision(), access("CUSTOM", Set.of("ACCOUNT_READ_ALL"),
                Set.of(), Set.of(), EmployeeStatus.INACTIVE, null, null, false).accessRevision());
        assertNotEquals(base.accessRevision(), access("CUSTOM", Set.of("ACCOUNT_READ_ALL"),
                Set.of(), Set.of(), EmployeeStatus.ACTIVE, CustomerStatus.ACTIVE,
                null, false).accessRevision());
        assertNotEquals(base.accessRevision(), access("CUSTOM", Set.of("ACCOUNT_READ_ALL"),
                Set.of(), Set.of(), EmployeeStatus.ACTIVE, null,
                CustomerApprovalStatus.PENDING, false).accessRevision());
        assertNotEquals(base.accessRevision(), access("CUSTOM", Set.of("ACCOUNT_READ_ALL"),
                Set.of(organizationId), Set.of(), EmployeeStatus.ACTIVE, null, null, false).accessRevision());
        assertNotEquals(base.accessRevision(), access("CUSTOM", Set.of("ACCOUNT_READ_ALL"),
                Set.of(), Set.of(parkingLotId), EmployeeStatus.ACTIVE, null, null, false).accessRevision());
        assertNotEquals(base.accessRevision(), access("CUSTOM", Set.of("ACCOUNT_READ_ALL"),
                Set.of(), Set.of(), EmployeeStatus.ACTIVE, null, null, true).accessRevision());
        CurrentAccountAccess pendingApproval = new CurrentAccountAccess(
                base.accountId(), base.subject(), base.username(), base.email(), base.roleId(),
                base.roleCode(), base.roleActive(), base.hasActivePartnerOrganizationMembership(),
                base.activeOrganizationIds(), base.assignedParkingLotIds(), base.status(),
                EmployeeStatus.INACTIVE, base.customerStatus(), base.customerApprovalStatus(),
                false, ApprovalRequestStatus.PENDING, base.permissionCodes());
        assertNotEquals(base.accessRevision(), pendingApproval.accessRevision());
    }

    private CurrentAccountAccess copy(
            CurrentAccountAccess source,
            UUID accountId,
            UUID roleId,
            String roleCode,
            boolean roleActive,
            boolean partnerMembership,
            AccountStatus status,
            EmployeeStatus employeeStatus,
            CustomerStatus customerStatus,
            CustomerApprovalStatus customerApprovalStatus,
            boolean onboardingRequired,
            Set<String> permissions,
            Set<UUID> organizationIds,
            Set<UUID> parkingLotIds
    ) {
        return new CurrentAccountAccess(accountId, source.subject(), source.username(), source.email(), roleId,
                roleCode, roleActive, partnerMembership, organizationIds, parkingLotIds, status, employeeStatus,
                customerStatus, customerApprovalStatus, onboardingRequired, permissions);
    }

    private CurrentAccountAccess access(
            String roleCode, Set<String> permissions, Set<UUID> organizationIds, Set<UUID> lotIds,
            EmployeeStatus employeeStatus, CustomerStatus customerStatus,
            CustomerApprovalStatus approvalStatus, boolean onboardingRequired) {
        return new CurrentAccountAccess(
                ACCOUNT_ID, "subject", "user", "user@example.com", ROLE_ID, roleCode, true,
                !organizationIds.isEmpty(), organizationIds, lotIds, AccountStatus.ACTIVE,
                employeeStatus, customerStatus, approvalStatus, onboardingRequired, permissions);
    }
}
