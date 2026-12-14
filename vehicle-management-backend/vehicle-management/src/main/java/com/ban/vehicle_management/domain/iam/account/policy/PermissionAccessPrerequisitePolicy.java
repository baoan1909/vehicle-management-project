package com.ban.vehicle_management.domain.iam.account.policy;

import com.ban.vehicle_management.shared.enumeration.people.CustomerApprovalStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerStatus;
import com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Pure, deterministic registry for permission-specific lifecycle gates. */
public final class PermissionAccessPrerequisitePolicy {

    private static final Pattern PERMISSION_CODE_PATTERN = Pattern.compile("[A-Z0-9_-]+");
    private static final Set<String> CUSTOMER_OWN_PREFIXES = Set.of(
            "CUSTOMER_VEHICLE_", "SUBSCRIPTION_", "WALLET_", "PARKING_LOT_REVIEW_"
    );
    private static final Set<String> CUSTOMER_OWN_PERMISSIONS = Set.of(
            "PARKING_SESSION_READ_OWN", "PARKING_EVENT_READ_OWN", "INVOICE_READ_OWN", "PAYMENT_CREATE_OWN",
            "AI_KNOWLEDGE_READ_CUSTOMER"
    );
    private static final Set<String> PRE_APPROVAL_SUPPORT_PERMISSIONS = Set.of(
            "SUPPORT_WIDGET_ACCESS_OWN",
            "SUPPORT_TICKET_CATEGORY_CUSTOMER_OWN",
            "SUPPORT_TICKET_CREATE_OWN",
            "SUPPORT_TICKET_CREATE_FROM_CHAT_OWN",
            "SUPPORT_TICKET_READ_OWN",
            "SUPPORT_TICKET_UPDATE_OWN",
            "SUPPORT_TICKET_CLOSE_OWN",
            "SUPPORT_TICKET_REOPEN_OWN",
            "SUPPORT_TICKET_ESCALATION_CREATE_OWN",
            "CHAT_CONVERSATION_CREATE_OWN",
            "CHAT_CONVERSATION_READ_OWN",
            "CHAT_MESSAGE_SEND_OWN",
            "CHAT_MESSAGE_DELETE_OWN",
            "CHAT_ATTACHMENT_CREATE_OWN",
            "CHAT_ATTACHMENT_READ_OWN",
            "CHAT_ATTACHMENT_DELETE_OWN"
    );
    private static final Set<String> EMPLOYEE_PERMISSIONS = Set.of(
            "EMPLOYEE_READ_OWN", "SHIFT_OPEN_OWN", "SHIFT_ASSIGNMENT_READ_OWN", "PARKING_SCOPE_ASSIGNED", "PARKING_SCOPE_SHIFT"
    );
    private static final Set<String> EMPLOYEE_OWN_PREFIXES = Set.of("EMPLOYEE_", "SHIFT_");
    private static final Set<String> PARTNER_MEMBERSHIP_PERMISSIONS = Set.of(
            "PARKING_SCOPE_PARTNER", "WALLET_SCOPE_PARTNER",
            "ORGANIZATION_PROFILE_READ_OWN", "ORGANIZATION_PROFILE_UPDATE_REQUEST_OWN",
            "ONBOARDING_APPROVAL_REVIEW_PARKING_MANAGER_OWN"
    );
    private static final String REVIEW_EMPLOYEE_PERMISSION =
            "ONBOARDING_APPROVAL_REVIEW_EMPLOYEE_ALL";

    public Set<String> normalizeAssignedPermissions(Collection<String> permissionCodes) {
        if (permissionCodes == null || permissionCodes.isEmpty()) {
            return Set.of();
        }
        return permissionCodes.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(code -> !code.isEmpty())
                .map(code -> code.toUpperCase(Locale.ROOT))
                .filter(code -> PERMISSION_CODE_PATTERN.matcher(code).matches())
                .sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public boolean isSatisfied(
            String permissionCode,
            EffectiveAccountAccessPolicy.AccessState state
    ) {
        if (permissionCode == null || state == null) {
            return false;
        }
        return switch (classificationFor(permissionCode)) {
            // Global announcements are reserved for SYSTEM_ADMIN, even if a stale/custom role retains a grant.
            case SYSTEM_ADMINISTRATION -> "SYSTEM_ADMIN".equals(state.roleCode());
            case CUSTOMER_APPROVED -> CustomerStatus.ACTIVE.equals(state.customerStatus())
                    && CustomerApprovalStatus.APPROVED.equals(state.customerApprovalStatus());
            case CUSTOMER_SUPPORT -> (state.customerStatus() == null
                    && state.customerApprovalStatus() == null)
                    || CustomerApprovalStatus.PENDING.equals(state.customerApprovalStatus())
                    || CustomerApprovalStatus.REJECTED.equals(state.customerApprovalStatus())
                    || (CustomerApprovalStatus.APPROVED.equals(state.customerApprovalStatus())
                    && CustomerStatus.ACTIVE.equals(state.customerStatus()));
            case EMPLOYEE_LIFECYCLE -> EmployeeStatus.ACTIVE.equals(state.employeeStatus())
                    && (!"PARKING_SCOPE_ASSIGNED".equals(permissionCode)
                    || !state.assignedParkingLotIds().isEmpty());
            case PARTNER_ORGANIZATION -> state.hasActivePartnerOrganizationMembership()
                    && !state.activeOrganizationIds().isEmpty();
            case EMPLOYEE_OR_PARTNER_REVIEW -> (!state.activeOrganizationIds().isEmpty()
                    && state.hasActivePartnerOrganizationMembership())
                    || EmployeeStatus.ACTIVE.equals(state.employeeStatus());
            case COMMON_ACCOUNT_ROLE, RESOURCE_OWNERSHIP -> true;
        };
    }

    public PermissionPrerequisite classificationFor(String permissionCode) {
        if (permissionCode == null) {
            return PermissionPrerequisite.COMMON_ACCOUNT_ROLE;
        }
        if (permissionCode.startsWith("BROADCAST_NOTIFICATION_")
                || "SUPPORT_TICKET_CLAIM_OWN".equals(permissionCode)) {
            return PermissionPrerequisite.SYSTEM_ADMINISTRATION;
        }
        if (PRE_APPROVAL_SUPPORT_PERMISSIONS.contains(permissionCode)) {
            return PermissionPrerequisite.CUSTOMER_SUPPORT;
        }
        if (requiresCustomerLifecycle(permissionCode)) {
            return PermissionPrerequisite.CUSTOMER_APPROVED;
        }
        if (REVIEW_EMPLOYEE_PERMISSION.equals(permissionCode)) {
            return PermissionPrerequisite.EMPLOYEE_OR_PARTNER_REVIEW;
        }
        if (EMPLOYEE_PERMISSIONS.contains(permissionCode)
                || (permissionCode.endsWith("_OWN")
                && EMPLOYEE_OWN_PREFIXES.stream().anyMatch(permissionCode::startsWith))) {
            return PermissionPrerequisite.EMPLOYEE_LIFECYCLE;
        }
        if (requiresPartnerMembership(permissionCode)) {
            return PermissionPrerequisite.PARTNER_ORGANIZATION;
        }
        if (permissionCode.endsWith("_OWN")) {
            return PermissionPrerequisite.RESOURCE_OWNERSHIP;
        }
        return PermissionPrerequisite.COMMON_ACCOUNT_ROLE;
    }

    private boolean requiresCustomerLifecycle(String permissionCode) {
        if (!permissionCode.endsWith("_OWN")
                && !"WALLET_SCOPE_OWN".equals(permissionCode)
                && !"AI_KNOWLEDGE_READ_CUSTOMER".equals(permissionCode)) {
            return false;
        }
        return CUSTOMER_OWN_PERMISSIONS.contains(permissionCode)
                || CUSTOMER_OWN_PREFIXES.stream().anyMatch(permissionCode::startsWith);
    }

    private boolean requiresPartnerMembership(String permissionCode) {
        return permissionCode.endsWith("_PARTNER")
                || PARTNER_MEMBERSHIP_PERMISSIONS.contains(permissionCode);
    }

    public enum PermissionPrerequisite {
        SYSTEM_ADMINISTRATION,
        COMMON_ACCOUNT_ROLE,
        CUSTOMER_SUPPORT,
        CUSTOMER_APPROVED,
        EMPLOYEE_LIFECYCLE,
        PARTNER_ORGANIZATION,
        EMPLOYEE_OR_PARTNER_REVIEW,
        RESOURCE_OWNERSHIP
    }
}
