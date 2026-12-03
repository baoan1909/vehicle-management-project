package com.ban.vehicle_management.application.iam.account.usecase;

import com.ban.vehicle_management.application.iam.account.model.command.CreateProvisionedAccountCommand;
import com.ban.vehicle_management.application.iam.account.model.command.ProvisionedAccountFilterCommand;
import com.ban.vehicle_management.application.iam.account.model.command.UpdateProvisionedAccountRoleCommand;
import com.ban.vehicle_management.application.iam.account.model.command.UpdateProvisionedAccountStatusCommand;
import com.ban.vehicle_management.application.iam.account.model.result.ProvisionedAccountResult;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.account.port.in.AccountAccessInvalidationPortIn;
import com.ban.vehicle_management.application.iam.account.port.in.ProvisionedAccountPortIn;
import com.ban.vehicle_management.application.iam.account.port.out.ProvisionedAccountPortOut;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.iam.organization.port.out.OrganizationPortOut;
import com.ban.vehicle_management.application.iam.account.port.out.IdentityProviderAdminPortOut;
import com.ban.vehicle_management.application.notification.notification.model.SendNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.application.people.employee.authorization.EmployeeAccessGuard;
import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.domain.iam.account.policy.ProvisionedAccountPolicy;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.domain.people.userprofile.policy.UserProfilePolicy;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.iam.AdminProvisionableAccountRoleCode;
import com.ban.vehicle_management.shared.enumeration.people.UserProfileStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.TextValidationUtils;
import com.ban.vehicle_management.shared.transaction.TransactionalEvents;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import com.ban.vehicle_management.application.iam.organization.port.in.ParkingLotAssignmentPortIn;

@Service
public class ProvisionedAccountUseCaseImpl implements ProvisionedAccountPortIn {

    private static final String ACCOUNT_CREATE_ALL = "ACCOUNT_CREATE_ALL";
    private static final String ACCOUNT_READ_ALL = "ACCOUNT_READ_ALL";
    private static final String ACCOUNT_UPDATE_ALL = "ACCOUNT_UPDATE_ALL";

    private final CurrentAccountPortIn currentAccountPortIn;
    private final ProvisionedAccountPortOut provisionedAccountPortOut;
    private final IdentityProviderAdminPortOut identityProviderAdminPortOut;
    private final ProvisionedAccountPolicy provisionedAccountPolicy;
    private final NotificationPortIn notificationPortIn;
    private ParkingLotAssignmentPortIn parkingLotAssignmentPortIn;
    private final OrganizationPortOut organizationPortOut;
    private final AccountAccessInvalidationPortIn accountAccessInvalidationPortIn;
    private final EmployeeAccessGuard employeeAccessGuard;
    private final UserProfilePolicy userProfilePolicy = new UserProfilePolicy();

    @Autowired(required = false)
    void configureParkingLotAssignmentLifecycle(ParkingLotAssignmentPortIn parkingLotAssignmentPortIn) {
        this.parkingLotAssignmentPortIn = parkingLotAssignmentPortIn;
    }

    public ProvisionedAccountUseCaseImpl(
            CurrentAccountPortIn currentAccountPortIn,
            ProvisionedAccountPortOut provisionedAccountPortOut,
            IdentityProviderAdminPortOut identityProviderAdminPortOut,
            ProvisionedAccountPolicy provisionedAccountPolicy,
            NotificationPortIn notificationPortIn,
            OrganizationPortOut organizationPortOut,
            AccountAccessInvalidationPortIn accountAccessInvalidationPortIn,
            EmployeeAccessGuard employeeAccessGuard
    ) {
        this.currentAccountPortIn = currentAccountPortIn;
        this.provisionedAccountPortOut = provisionedAccountPortOut;
        this.identityProviderAdminPortOut = identityProviderAdminPortOut;
        this.provisionedAccountPolicy = provisionedAccountPolicy;
        this.notificationPortIn = notificationPortIn;
        this.organizationPortOut = organizationPortOut;
        this.accountAccessInvalidationPortIn = accountAccessInvalidationPortIn;
        this.employeeAccessGuard = employeeAccessGuard;
    }

    @Override
    @Transactional
    public ProvisionedAccountResult createProvisionedAccount(CreateProvisionedAccountCommand command) {
        currentAccountPortIn.requirePermission(ACCOUNT_CREATE_ALL);

        CreateProvisionedAccountCommand normalizedCommand = normalizeCreateCommand(command);
        ensureCanManageTargetRole(normalizedCommand.roleCode());
        ensureCreateNoConflict(normalizedCommand);

        UUID accountId = UUID.randomUUID();
        UUID roleId = provisionedAccountPortOut.findActiveRoleIdByCode(normalizedCommand.roleCode());

        String keycloakUserId = identityProviderAdminPortOut.createProvisionedAccountUser(normalizedCommand);
        try {
            Account account = initializeAccount(
                    normalizedCommand.account(),
                    accountId,
                    roleId,
                    normalizedCommand.roleCode(),
                    keycloakUserId
            );
            provisionedAccountPortOut.provisionAccount(
                    account,
                    buildMinimalUserProfile(account.getUserProfileId(), normalizedCommand.fullName())
            );
            addParkingManagerToCurrentPartner(accountId, normalizedCommand.roleCode());
            addEmployeeToCurrentPartner(accountId, normalizedCommand.roleCode());
            identityProviderAdminPortOut.updateAccountIdAttribute(keycloakUserId, accountId);
            identityProviderAdminPortOut.sendUpdatePasswordEmail(keycloakUserId);
            ProvisionedAccountResult result = provisionedAccountPortOut.findProvisionedAccountById(accountId)
                    .orElseThrow(() -> new NotFoundException("Provisioned account not found"));
            notifyProvisionedAccount(result, NotificationType.ACCOUNT_PROVISIONED, "Tài khoản đã được tạo", "Tài khoản của bạn đã được tạo. Vui lòng kiểm tra email để đặt mật kẩu.");
            return result;
        } catch (RuntimeException exception) {
            identityProviderAdminPortOut.deleteUser(keycloakUserId);
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProvisionedAccountResult> getProvisionedAccounts(ProvisionedAccountFilterCommand command) {
        currentAccountPortIn.requirePermission(ACCOUNT_READ_ALL);
        List<ProvisionedAccountResult> accounts = provisionedAccountPortOut.findProvisionedAccounts(
                normalizeFilterCommand(command, readableTargetRolesForCurrentAccount())
        );
        return accounts.stream().filter(this::isWithinCurrentAccountScope).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProvisionedAccountResult getProvisionedAccountById(UUID accountId) {
        currentAccountPortIn.requirePermission(ACCOUNT_READ_ALL);
        ProvisionedAccountResult result = provisionedAccountPortOut.findProvisionedAccountById(accountId)
                .orElseThrow(() -> new NotFoundException("Provisioned account not found"));
        if (result.role() == null || !readableTargetRolesForCurrentAccount().contains(
                provisionedAccountPolicy.resolveProvisionableRole(result.role().roleCode()))
                || !isWithinCurrentAccountScope(result)) {
            throw new AccessDeniedException("Current account cannot read this account outside its scope");
        }
        return result;
    }

    @Override
    @Transactional
    public ProvisionedAccountResult updateProvisionedAccountStatus(
            UUID accountId,
            UpdateProvisionedAccountStatusCommand command
    ) {
        currentAccountPortIn.requirePermission(ACCOUNT_UPDATE_ALL);

        ProvisionedAccountResult existingAccount = getManagedAccount(accountId);
        UpdateProvisionedAccountStatusCommand normalizedCommand = normalizeStatusCommand(command);
        provisionedAccountPolicy.validateStatusTransition(
                existingAccount.account().accountStatus(),
                normalizedCommand.status()
        );
        AccountStatus targetStatus = normalizedCommand.status();
        AdminProvisionableAccountRoleCode existingRole =
                provisionedAccountPolicy.requireProvisionableRole(existingAccount.role().roleCode());

        provisionedAccountPortOut.updateProvisionedAccountStatus(
                accountId,
                targetStatus,
                provisionedAccountPolicy.toUserProfileStatus(targetStatus),
                provisionedAccountPolicy.toCustomerStatus(targetStatus),
                provisionedAccountPolicy.toEmployeeStatus(existingRole, targetStatus),
                currentAccountPortIn.getCurrentAccountIdOrThrow(),
                normalizedCommand.reason()
        );
        updateParkingManagerMembershipLifecycle(existingRole, accountId, targetStatus);

        ProvisionedAccountResult result = provisionedAccountPortOut.findProvisionedAccountById(accountId)
                .orElseThrow(() -> new NotFoundException("Provisioned account not found"));
        notifyProvisionedAccount(result, NotificationType.ACCOUNT_STATUS_CHANGED, "Trang thai tai khoan thay doi", "Trang thai tai khoan cua ban da duoc cap nhat thanh " + targetStatus.name() + ".");

        // Database rollback cannot undo the external identity-provider update.
        // Restore its previous enabled state if this transaction does not commit.
        TransactionalEvents.runAfterRollback(() -> identityProviderAdminPortOut.updateUserEnabled(
                existingAccount.account().keycloakUserId(),
                AccountStatus.ACTIVE.equals(existingAccount.account().accountStatus())));
        identityProviderAdminPortOut.updateUserEnabled(
                existingAccount.account().keycloakUserId(),
                AccountStatus.ACTIVE.equals(targetStatus)
        );
        if (!AccountStatus.ACTIVE.equals(targetStatus)) {
            identityProviderAdminPortOut.logoutUserSessions(existingAccount.account().keycloakUserId());
        }

        return result;
    }

    @Override
    @Transactional
    public ProvisionedAccountResult updateProvisionedAccountRole(
            UUID accountId,
            UpdateProvisionedAccountRoleCommand command
    ) {
        currentAccountPortIn.requirePermission(ACCOUNT_UPDATE_ALL);

        ProvisionedAccountResult existingAccount = getManagedAccount(accountId);
        UpdateProvisionedAccountRoleCommand normalizedCommand = normalizeRoleCommand(command);
        ensureCanManageTargetRole(normalizedCommand.roleCode());
        provisionedAccountPolicy.validateRoleTransition(
                provisionedAccountPolicy.requireProvisionableRole(existingAccount.role().roleCode()),
                normalizedCommand.roleCode()
        );
        UUID roleId = provisionedAccountPortOut.findActiveRoleIdByCode(normalizedCommand.roleCode());
        provisionedAccountPortOut.updateProvisionedAccountRole(accountId, roleId);
        ProvisionedAccountResult result = provisionedAccountPortOut.findProvisionedAccountById(accountId)
                .orElseThrow(() -> new NotFoundException("Provisioned account not found"));
        accountAccessInvalidationPortIn.invalidateAccount(
                accountId,
                "Vai trò tài khoản của bạn đã được cập nhật.",
                "iam",
                "accounts",
                accountId
        );
        return result;
    }

    private void ensureCreateNoConflict(CreateProvisionedAccountCommand command) {
        if (provisionedAccountPortOut.existsByUsername(command.account().getUsername())) {
            throw new ConflictException("Tên đăng nhập đã tồn tại.");
        }
        if (provisionedAccountPortOut.existsByEmail(command.account().getEmail())) {
            throw new ConflictException("Email đã tồn tại.");
        }
    }

    private CreateProvisionedAccountCommand normalizeCreateCommand(CreateProvisionedAccountCommand command) {
        requireField(command, "command");
        return new CreateProvisionedAccountCommand(
                normalizeAccount(command.account()),
                null,
                requireProvisionableRole(command.roleCode()),
                TextValidationUtils.normalizeRequiredText(command.fullName(), "fullName", 150)
        );
    }

    private ProvisionedAccountFilterCommand normalizeFilterCommand(
            ProvisionedAccountFilterCommand command,
            Set<AdminProvisionableAccountRoleCode> managedRoleCodes
    ) {
        requireField(command, "command");
        return new ProvisionedAccountFilterCommand(
                TextValidationUtils.normalizeNullableText(command.keyword(), "keyword", 100),
                command.roleCode(),
                command.accountStatus(),
                managedRoleCodes
        );
    }

    private UpdateProvisionedAccountStatusCommand normalizeStatusCommand(UpdateProvisionedAccountStatusCommand command) {
        requireField(command, "command");
        AccountStatus targetStatus = command.status();
        if (targetStatus == null) {
            throw new BadRequestException("status must not be null");
        }
        if (AccountStatus.PENDING.equals(targetStatus)) {
            throw new BadRequestException("Provisioned accounts do not support PENDING status");
        }
        return new UpdateProvisionedAccountStatusCommand(
                targetStatus,
                TextValidationUtils.normalizeNullableText(command.reason(), "reason", 255)
        );
    }

    private UpdateProvisionedAccountRoleCommand normalizeRoleCommand(UpdateProvisionedAccountRoleCommand command) {
        requireField(command, "command");
        return new UpdateProvisionedAccountRoleCommand(requireProvisionableRole(command.roleCode()));
    }

    private Account normalizeAccount(Account account) {
        requireField(account, "account");
        Account normalizedAccount = new Account();
        normalizedAccount.setUsername(
                TextValidationUtils.normalizeRequiredText(account.getUsername(), "username", 100)
        );
        normalizedAccount.setEmail(normalizeRequiredEmail(account.getEmail()));
        return normalizedAccount;
    }

    private Account initializeAccount(
            Account account,
            UUID accountId,
            UUID roleId,
            AdminProvisionableAccountRoleCode roleCode,
            String keycloakUserId
    ) {
        account.setAccountId(accountId);
        account.setUserProfileId(UUID.randomUUID());
        account.setKeycloakUserId(keycloakUserId);
        account.setRoleId(roleId);
        // Keep creator provenance explicitly. The approval flow later uses it
        // to give the request only to the Partner Admin who created a Manager.
        if (isPartnerAdmin() && AdminProvisionableAccountRoleCode.PARKING_MANAGER.equals(roleCode)) {
            account.setCreatedBy(currentAccountPortIn.getCurrentAccountIdOrThrow());
        }
        account.setStatus(provisionedAccountPolicy.initialAccountStatus(roleCode));
        account.setFailedLoginCount(0);
        return account;
    }

    private UserProfile buildMinimalUserProfile(UUID userProfileId, String fullName) {
        UserProfile userProfile = new UserProfile();
        userProfile.setUserProfileId(userProfileId);
        userProfile.setFullName(fullName);
        userProfile.setStatus(UserProfileStatus.ACTIVE);
        userProfilePolicy.initialize(userProfile);
        return userProfile;
    }

    private ProvisionedAccountResult getManagedAccount(UUID accountId) {
        ProvisionedAccountResult result = provisionedAccountPortOut.findProvisionedAccountById(accountId)
                .orElseThrow(() -> new NotFoundException("Provisioned account not found"));
        ensureManagedAccount(result);
        return result;
    }

    private void ensureManagedAccount(ProvisionedAccountResult result) {
        if (result == null || result.role() == null || result.role().roleCode() == null) {
            throw new NotFoundException("Provisioned account not found");
        }
        if (provisionedAccountPolicy.resolveProvisionableRole(result.role().roleCode()) == null) {
            throw new NotFoundException("Provisioned account not found");
        }
        ensureCanManageTargetRole(result.role().roleCode());
        if (!isWithinCurrentAccountScope(result)) {
            throw new AccessDeniedException("Current account cannot manage this account outside its scope");
        }
    }

    private AdminProvisionableAccountRoleCode requireProvisionableRole(AdminProvisionableAccountRoleCode roleCode) {
        return provisionedAccountPolicy.requireProvisionableRole(roleCode);
    }

    private Set<AdminProvisionableAccountRoleCode> managedTargetRolesForCurrentAccount() {
        CurrentAccountAccess currentAccount = currentAccountPortIn.getCurrentAccountOrThrow();
        Set<String> permissions = currentAccount.getEffectivePermissionCodes();
        Set<AdminProvisionableAccountRoleCode> managedRoleCodes;
        if (permissions.contains(OrganizationAccessGuard.PARKING_SCOPE_PLATFORM)) {
            managedRoleCodes = Set.of(
                    AdminProvisionableAccountRoleCode.SYSTEM_ADMIN,
                    AdminProvisionableAccountRoleCode.PARTNER_ADMIN,
                    AdminProvisionableAccountRoleCode.CUSTOMER
            );
        } else if (permissions.contains(OrganizationAccessGuard.PARKING_SCOPE_PARTNER)) {
            managedRoleCodes = Set.of(
                    AdminProvisionableAccountRoleCode.PARKING_MANAGER,
                    AdminProvisionableAccountRoleCode.EMPLOYEE
            );
        } else if (permissions.contains(OrganizationAccessGuard.PARKING_SCOPE_ASSIGNED)) {
            managedRoleCodes = Set.of(AdminProvisionableAccountRoleCode.EMPLOYEE);
        } else {
            managedRoleCodes = Set.of();
        }
        if (managedRoleCodes.isEmpty()) {
            throw new AccessDeniedException("Current account is not allowed to manage provisioned accounts");
        }
        return managedRoleCodes;
    }

    private Set<AdminProvisionableAccountRoleCode> readableTargetRolesForCurrentAccount() {
        Set<AdminProvisionableAccountRoleCode> readableRoleCodes = managedTargetRolesForCurrentAccount();
        if (!currentAccountPortIn.getCurrentAccountOrThrow().getEffectivePermissionCodes()
                .contains(OrganizationAccessGuard.PARKING_SCOPE_PLATFORM)) {
            return readableRoleCodes;
        }
        java.util.HashSet<AdminProvisionableAccountRoleCode> platformReadableRoleCodes =
                new java.util.HashSet<>(readableRoleCodes);
        platformReadableRoleCodes.add(AdminProvisionableAccountRoleCode.PARKING_MANAGER);
        return Set.copyOf(platformReadableRoleCodes);
    }

    private void ensureCanManageTargetRole(String targetRoleCode) {
        ensureCanManageTargetRole(provisionedAccountPolicy.requireProvisionableRole(targetRoleCode));
    }

    private void ensureCanManageTargetRole(AdminProvisionableAccountRoleCode targetRoleCode) {
        if (!managedTargetRolesForCurrentAccount().contains(targetRoleCode)) {
            throw new AccessDeniedException("Current account is not allowed to manage target role");
        }
    }

    private boolean isPartnerAdmin() {
        return currentAccountPortIn.getCurrentAccountOrThrow().getEffectivePermissionCodes()
                .contains(OrganizationAccessGuard.PARKING_SCOPE_PARTNER);
    }

    private boolean isWithinCurrentAccountScope(ProvisionedAccountResult account) {
        Set<String> permissions = currentAccountPortIn.getCurrentAccountOrThrow().getEffectivePermissionCodes();
        if (permissions.contains(OrganizationAccessGuard.PARKING_SCOPE_PLATFORM)) {
            return true;
        }
        if (permissions.contains(OrganizationAccessGuard.PARKING_SCOPE_PARTNER)) {
            return isWithinCurrentPartnerScope(account);
        }
        return permissions.contains(OrganizationAccessGuard.PARKING_SCOPE_ASSIGNED)
                && AdminProvisionableAccountRoleCode.EMPLOYEE.name().equals(account.role().roleCode())
                && employeeAccessGuard.canReadAccount(account.account().accountId());
    }

    /**
     * A Parking Manager created by a Partner Admin belongs to that partner immediately.
     * Parking-lot scopes remain empty until the Partner Admin assigns one or more lots.
     */
    private void addParkingManagerToCurrentPartner(UUID accountId, AdminProvisionableAccountRoleCode roleCode) {
        if (!isPartnerAdmin() || !AdminProvisionableAccountRoleCode.PARKING_MANAGER.equals(roleCode)) {
            return;
        }

        Set<UUID> organizationIds = organizationPortOut.findActiveOrganizationIdsByAccountId(
                currentAccountPortIn.getCurrentAccountIdOrThrow()
        );
        if (organizationIds.isEmpty()) {
            throw new BadRequestException("Partner Admin chưa được gán vào đơn vị đối tác nào.");
        }
        organizationIds.forEach(organizationId -> organizationPortOut.createActiveMembership(organizationId, accountId));
    }

    private void addEmployeeToCurrentPartner(UUID accountId, AdminProvisionableAccountRoleCode roleCode) {
        if (!AdminProvisionableAccountRoleCode.EMPLOYEE.equals(roleCode)) {
            return;
        }
        Set<String> permissions = currentAccountPortIn.getCurrentAccountOrThrow().getEffectivePermissionCodes();
        if (!permissions.contains(OrganizationAccessGuard.PARKING_SCOPE_PARTNER)
                && !permissions.contains(OrganizationAccessGuard.PARKING_SCOPE_ASSIGNED)) {
            return;
        }
        Set<UUID> organizationIds = organizationPortOut.findActiveOrganizationIdsByAccountId(
                currentAccountPortIn.getCurrentAccountIdOrThrow());
        if (organizationIds.size() != 1) {
            throw new BadRequestException("Employee account requires exactly one Partner organization");
        }
        organizationPortOut.createActiveMembership(organizationIds.iterator().next(), accountId);
    }

    private boolean isWithinCurrentPartnerScope(ProvisionedAccountResult account) {
        Set<UUID> currentOrganizationIds = organizationPortOut.findActiveOrganizationIdsByAccountId(
                currentAccountPortIn.getCurrentAccountIdOrThrow()
        );
        if (currentOrganizationIds.isEmpty()) {
            return false;
        }
        return organizationPortOut.findOrganizationIdsByAccountId(account.account().accountId()).stream()
                .anyMatch(currentOrganizationIds::contains);
    }

    private void updateParkingManagerMembershipLifecycle(
            AdminProvisionableAccountRoleCode roleCode,
            UUID accountId,
            AccountStatus targetStatus
    ) {
        if (!AdminProvisionableAccountRoleCode.PARKING_MANAGER.equals(roleCode)) {
            return;
        }
        if (AccountStatus.ACTIVE.equals(targetStatus)) {
            organizationPortOut.activateMemberships(accountId);
            return;
        }
        // A Manager lock/revocation ends only management assignments. Employee
        // assignments, shifts and lot work queues are independent and remain intact.
        if (parkingLotAssignmentPortIn != null) {
            parkingLotAssignmentPortIn.revokeManagerImmediately(
                    accountId,
                    "Manager account changed to " + targetStatus.name()
            );
        }
    }

    private String normalizeRequiredEmail(String email) {
        return TextValidationUtils.normalizeRequiredText(email, "email", 255)
                .toLowerCase(Locale.ROOT);
    }

    private void requireField(Object value, String fieldName) {
        if (value == null) {
            throw new BadRequestException(fieldName + " must not be null");
        }
    }

    private void notifyProvisionedAccount(
            ProvisionedAccountResult result,
            NotificationType notificationType,
            String title,
            String message
    ) {
        if (notificationPortIn == null) {
            return;
        }
        notificationPortIn.sendWebNotification(new SendNotificationCommand(
                result.account().accountId(),
                notificationType,
                title,
                message,
                "iam",
                "accounts",
                result.account().accountId()
        ));
    }
}
