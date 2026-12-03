package com.ban.vehicle_management.application.iam.account.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.application.notification.notification.model.SendNotificationCommand;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronization;

import com.ban.vehicle_management.application.iam.account.model.command.CreateProvisionedAccountCommand;
import com.ban.vehicle_management.application.iam.account.model.command.ProvisionedAccountFilterCommand;
import com.ban.vehicle_management.application.iam.account.model.command.UpdateProvisionedAccountRoleCommand;
import com.ban.vehicle_management.application.iam.account.model.command.UpdateProvisionedAccountStatusCommand;
import com.ban.vehicle_management.application.iam.account.model.result.ProvisionedAccountResult;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.account.port.in.AccountAccessInvalidationPortIn;
import com.ban.vehicle_management.application.iam.account.port.out.IdentityProviderAdminPortOut;
import com.ban.vehicle_management.application.iam.account.port.out.ProvisionedAccountPortOut;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.iam.organization.port.out.OrganizationPortOut;
import com.ban.vehicle_management.application.iam.organization.port.in.ParkingLotAssignmentPortIn;
import com.ban.vehicle_management.application.people.employee.authorization.EmployeeAccessGuard;
import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.domain.iam.account.policy.ProvisionedAccountPolicy;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.iam.AdminProvisionableAccountRoleCode;
import com.ban.vehicle_management.shared.enumeration.people.CustomerStatus;
import com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus;
import com.ban.vehicle_management.shared.enumeration.people.UserProfileStatus;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProvisionedAccountUseCaseImplTest {

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;

    @Mock
    private ProvisionedAccountPortOut provisionedAccountPortOut;

    @Mock
    private IdentityProviderAdminPortOut identityProviderAdminPortOut;

    @Mock
    private NotificationPortIn notificationPortIn;

    @Mock
    private OrganizationPortOut organizationPortOut;

    @Mock
    private AccountAccessInvalidationPortIn accountAccessInvalidationPortIn;

    @Mock
    private ParkingLotAssignmentPortIn parkingLotAssignmentPortIn;

    @Mock
    private EmployeeAccessGuard employeeAccessGuard;

    @Spy
    private ProvisionedAccountPolicy provisionedAccountPolicy = new ProvisionedAccountPolicy();

    @InjectMocks
    private ProvisionedAccountUseCaseImpl provisionedAccountUseCase;

    @BeforeEach
    void configureManagerLifecycle() {
        provisionedAccountUseCase.configureParkingLotAssignmentLifecycle(parkingLotAssignmentPortIn);
    }

    @Test
    void shouldCreateProfileTogetherWithProvisionedEmployeeAccount() {
        UUID roleId = UUID.randomUUID();
        String keycloakUserId = "kc-employee-id";
        Account account = new Account();
        account.setUsername(" employee.01 ");
        account.setEmail("employee01@example.com");
        CreateProvisionedAccountCommand command = new CreateProvisionedAccountCommand(
                account,
                "TemporaryPassword1!",
                AdminProvisionableAccountRoleCode.EMPLOYEE,
                " Nguyen Employee "
        );

        CurrentAccountAccess manager = currentAccount("PARKING_MANAGER");
        UUID organizationId = UUID.randomUUID();
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(manager);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(manager.accountId());
        when(organizationPortOut.findActiveOrganizationIdsByAccountId(manager.accountId()))
                .thenReturn(Set.of(organizationId));
        when(provisionedAccountPortOut.existsByUsername("employee.01")).thenReturn(false);
        when(provisionedAccountPortOut.existsByEmail("employee01@example.com")).thenReturn(false);
        when(provisionedAccountPortOut.findActiveRoleIdByCode(AdminProvisionableAccountRoleCode.EMPLOYEE))
                .thenReturn(roleId);
        when(identityProviderAdminPortOut.createProvisionedAccountUser(any(CreateProvisionedAccountCommand.class)))
                .thenReturn(keycloakUserId);
        when(provisionedAccountPortOut.findProvisionedAccountById(any(UUID.class)))
                .thenAnswer(invocation -> Optional.of(buildResult(invocation.getArgument(0), roleId)));

        ProvisionedAccountResult result = provisionedAccountUseCase.createProvisionedAccount(command);

        ArgumentCaptor<Account> accountCaptor = ArgumentCaptor.forClass(Account.class);
        ArgumentCaptor<UserProfile> profileCaptor = ArgumentCaptor.forClass(UserProfile.class);
        verify(provisionedAccountPortOut).provisionAccount(accountCaptor.capture(), profileCaptor.capture());
        Account persistedAccount = accountCaptor.getValue();
        UserProfile persistedProfile = profileCaptor.getValue();

        assertNotNull(persistedAccount.getAccountId());
        assertNotNull(persistedAccount.getUserProfileId());
        assertEquals(persistedAccount.getUserProfileId(), persistedProfile.getUserProfileId());
        assertEquals("employee.01", persistedAccount.getUsername());
        assertEquals("Nguyen Employee", persistedProfile.getFullName());
        assertEquals(AccountStatus.ACTIVE, persistedAccount.getStatus());
        assertEquals(UserProfileStatus.ACTIVE, persistedProfile.getStatus());
        assertEquals(0, persistedAccount.getFailedLoginCount());
        assertEquals(result.account().accountId(), persistedAccount.getAccountId());
        verify(identityProviderAdminPortOut).updateAccountIdAttribute(keycloakUserId, persistedAccount.getAccountId());
        verify(identityProviderAdminPortOut).sendUpdatePasswordEmail(keycloakUserId);
        verify(organizationPortOut).createActiveMembership(organizationId, persistedAccount.getAccountId());
    }

    @Test
    void shouldRejectSystemAdminProvisioningEmployeeAccount() {
        Account account = new Account();
        account.setUsername("employee.01");
        account.setEmail("employee01@example.com");
        CreateProvisionedAccountCommand command = new CreateProvisionedAccountCommand(
                account,
                "TemporaryPassword1!",
                AdminProvisionableAccountRoleCode.EMPLOYEE,
                "Nguyen Employee"
        );

        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("SYSTEM_ADMIN"));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.createProvisionedAccount(command)
        );
        verify(identityProviderAdminPortOut, never()).createProvisionedAccountUser(any());
    }

    @Test
    void shouldAllowSystemAdminProvisioningPartnerAdminAccount() {
        UUID roleId = UUID.randomUUID();
        String keycloakUserId = "kc-partner-admin-id";
        Account account = new Account();
        account.setUsername("partner.admin.01");
        account.setEmail("partner.admin01@example.com");
        CreateProvisionedAccountCommand command = new CreateProvisionedAccountCommand(
                account,
                "TemporaryPassword1!",
                AdminProvisionableAccountRoleCode.PARTNER_ADMIN,
                "Tran Partner Admin"
        );

        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("SYSTEM_ADMIN"));
        when(provisionedAccountPortOut.existsByUsername("partner.admin.01")).thenReturn(false);
        when(provisionedAccountPortOut.existsByEmail("partner.admin01@example.com")).thenReturn(false);
        when(provisionedAccountPortOut.findActiveRoleIdByCode(AdminProvisionableAccountRoleCode.PARTNER_ADMIN))
                .thenReturn(roleId);
        when(identityProviderAdminPortOut.createProvisionedAccountUser(any(CreateProvisionedAccountCommand.class)))
                .thenReturn(keycloakUserId);
        when(provisionedAccountPortOut.findProvisionedAccountById(any(UUID.class)))
                .thenAnswer(invocation -> Optional.of(buildResult(
                        invocation.getArgument(0),
                        roleId,
                        AdminProvisionableAccountRoleCode.PARTNER_ADMIN,
                        "partner.admin.01",
                        "partner.admin01@example.com"
                )));

        ProvisionedAccountResult result = provisionedAccountUseCase.createProvisionedAccount(command);

        assertEquals(AdminProvisionableAccountRoleCode.PARTNER_ADMIN.name(), result.role().roleCode());
        verify(identityProviderAdminPortOut).sendUpdatePasswordEmail(keycloakUserId);
    }

    @Test
    void shouldAddParkingManagerCreatedByPartnerAdminToPartnerOrganization() {
        UUID partnerAdminId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        Account account = new Account();
        account.setUsername("partner.manager.01");
        account.setEmail("partner.manager01@example.com");
        CreateProvisionedAccountCommand command = new CreateProvisionedAccountCommand(
                account,
                "TemporaryPassword1!",
                AdminProvisionableAccountRoleCode.PARKING_MANAGER,
                "Partner Manager"
        );

        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount(
                partnerAdminId,
                AdminProvisionableAccountRoleCode.PARTNER_ADMIN.name()
        ));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(partnerAdminId);
        when(provisionedAccountPortOut.existsByUsername("partner.manager.01")).thenReturn(false);
        when(provisionedAccountPortOut.existsByEmail("partner.manager01@example.com")).thenReturn(false);
        when(provisionedAccountPortOut.findActiveRoleIdByCode(AdminProvisionableAccountRoleCode.PARKING_MANAGER))
                .thenReturn(roleId);
        when(identityProviderAdminPortOut.createProvisionedAccountUser(any(CreateProvisionedAccountCommand.class)))
                .thenReturn("kc-partner-manager-id");
        when(organizationPortOut.findActiveOrganizationIdsByAccountId(partnerAdminId))
                .thenReturn(Set.of(organizationId));
        when(provisionedAccountPortOut.findProvisionedAccountById(any(UUID.class)))
                .thenAnswer(invocation -> Optional.of(buildResult(
                        invocation.getArgument(0),
                        roleId,
                        AdminProvisionableAccountRoleCode.PARKING_MANAGER,
                        "partner.manager.01",
                        "partner.manager01@example.com"
                )));

        ProvisionedAccountResult result = provisionedAccountUseCase.createProvisionedAccount(command);

        verify(organizationPortOut).createActiveMembership(organizationId, result.account().accountId());
    }

    @Test
    void shouldRejectParkingManagerProvisioningCustomerAccount() {
        Account account = new Account();
        account.setUsername("customer.01");
        account.setEmail("customer01@example.com");
        CreateProvisionedAccountCommand command = new CreateProvisionedAccountCommand(
                account,
                "TemporaryPassword1!",
                AdminProvisionableAccountRoleCode.CUSTOMER,
                "Nguyen Customer"
        );

        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("PARKING_MANAGER"));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.createProvisionedAccount(command)
        );
        verify(identityProviderAdminPortOut, never()).createProvisionedAccountUser(any());
    }

    @Test
    void shouldAllowSystemAdminProvisioningCustomerAccount() {
        UUID roleId = UUID.randomUUID();
        String keycloakUserId = "kc-customer-id";
        Account account = new Account();
        account.setUsername("customer.01");
        account.setEmail("customer01@example.com");
        CreateProvisionedAccountCommand command = new CreateProvisionedAccountCommand(
                account,
                "TemporaryPassword1!",
                AdminProvisionableAccountRoleCode.CUSTOMER,
                "Nguyen Customer"
        );

        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("SYSTEM_ADMIN"));
        when(provisionedAccountPortOut.existsByUsername("customer.01")).thenReturn(false);
        when(provisionedAccountPortOut.existsByEmail("customer01@example.com")).thenReturn(false);
        when(provisionedAccountPortOut.findActiveRoleIdByCode(AdminProvisionableAccountRoleCode.CUSTOMER))
                .thenReturn(roleId);
        when(identityProviderAdminPortOut.createProvisionedAccountUser(any(CreateProvisionedAccountCommand.class)))
                .thenReturn(keycloakUserId);
        when(provisionedAccountPortOut.findProvisionedAccountById(any(UUID.class)))
                .thenAnswer(invocation -> Optional.of(buildResult(
                        invocation.getArgument(0),
                        roleId,
                        AdminProvisionableAccountRoleCode.CUSTOMER,
                        "customer.01",
                        "customer01@example.com"
                )));

        ProvisionedAccountResult result = provisionedAccountUseCase.createProvisionedAccount(command);

        assertEquals(AdminProvisionableAccountRoleCode.CUSTOMER.name(), result.role().roleCode());
        verify(identityProviderAdminPortOut).sendUpdatePasswordEmail(keycloakUserId);
    }

    @Test
    void shouldRejectParkingManagerProvisioningSystemAdminAccount() {
        Account account = new Account();
        account.setUsername("admin.01");
        account.setEmail("admin01@example.com");
        CreateProvisionedAccountCommand command = new CreateProvisionedAccountCommand(
                account,
                "TemporaryPassword1!",
                AdminProvisionableAccountRoleCode.SYSTEM_ADMIN,
                "System Admin"
        );

        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("PARKING_MANAGER"));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.createProvisionedAccount(command)
        );
        verify(identityProviderAdminPortOut, never()).createProvisionedAccountUser(any());
    }

    @Test
    void shouldRejectParkingManagerProvisioningParkingManagerAccount() {
        Account account = new Account();
        account.setUsername("manager.02");
        account.setEmail("manager02@example.com");
        CreateProvisionedAccountCommand command = new CreateProvisionedAccountCommand(
                account,
                "TemporaryPassword1!",
                AdminProvisionableAccountRoleCode.PARKING_MANAGER,
                "Second Manager"
        );

        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("PARKING_MANAGER"));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.createProvisionedAccount(command)
        );
        verify(identityProviderAdminPortOut, never()).createProvisionedAccountUser(any());
    }

    @Test
    void shouldAllowSystemAdminToReadParkingManagersWithoutManagingThem() {
        ProvisionedAccountFilterCommand command = new ProvisionedAccountFilterCommand(
                " manager ",
                AdminProvisionableAccountRoleCode.PARKING_MANAGER,
                AccountStatus.ACTIVE,
                null
        );
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("SYSTEM_ADMIN"));
        when(provisionedAccountPortOut.findProvisionedAccounts(any(ProvisionedAccountFilterCommand.class)))
                .thenReturn(List.of());

        provisionedAccountUseCase.getProvisionedAccounts(command);

        ArgumentCaptor<ProvisionedAccountFilterCommand> commandCaptor =
                ArgumentCaptor.forClass(ProvisionedAccountFilterCommand.class);
        verify(provisionedAccountPortOut).findProvisionedAccounts(commandCaptor.capture());
        assertEquals("manager", commandCaptor.getValue().keyword());
        assertEquals(AdminProvisionableAccountRoleCode.PARKING_MANAGER, commandCaptor.getValue().roleCode());
        assertEquals(AccountStatus.ACTIVE, commandCaptor.getValue().accountStatus());
        assertEquals(
                Set.of(
                        AdminProvisionableAccountRoleCode.SYSTEM_ADMIN,
                        AdminProvisionableAccountRoleCode.PARTNER_ADMIN,
                        AdminProvisionableAccountRoleCode.PARKING_MANAGER,
                        AdminProvisionableAccountRoleCode.CUSTOMER
                ),
                commandCaptor.getValue().managedRoleCodes()
        );
    }

    @Test
    void platformCanReadManagerDetailButCannotChangeItsStatus() {
        UUID id = UUID.randomUUID();
        ProvisionedAccountResult target = buildResult(id, UUID.randomUUID(),
                AdminProvisionableAccountRoleCode.PARKING_MANAGER, "manager", "manager@example.com");
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("SYSTEM_ADMIN"));
        when(provisionedAccountPortOut.findProvisionedAccountById(id)).thenReturn(Optional.of(target));
        assertEquals(target, provisionedAccountUseCase.getProvisionedAccountById(id));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.updateProvisionedAccountStatus(id,
                        new UpdateProvisionedAccountStatusCommand(AccountStatus.LOCKED, "reason")));
        verify(identityProviderAdminPortOut, never()).updateUserEnabled(any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    void shouldFilterProvisionedAccountListByParkingManagerManagedRoles() {
        ProvisionedAccountFilterCommand command = new ProvisionedAccountFilterCommand(
                null,
                AdminProvisionableAccountRoleCode.EMPLOYEE,
                null,
                null
        );
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("PARKING_MANAGER"));
        when(provisionedAccountPortOut.findProvisionedAccounts(any(ProvisionedAccountFilterCommand.class)))
                .thenReturn(List.of());

        provisionedAccountUseCase.getProvisionedAccounts(command);

        ArgumentCaptor<ProvisionedAccountFilterCommand> commandCaptor =
                ArgumentCaptor.forClass(ProvisionedAccountFilterCommand.class);
        verify(provisionedAccountPortOut).findProvisionedAccounts(commandCaptor.capture());
        assertEquals(AdminProvisionableAccountRoleCode.EMPLOYEE, commandCaptor.getValue().roleCode());
        assertEquals(
                Set.of(AdminProvisionableAccountRoleCode.EMPLOYEE),
                commandCaptor.getValue().managedRoleCodes()
        );
    }

    @Test
    void shouldRejectParkingManagerReadingCustomerProvisionedAccount() {
        UUID accountId = UUID.randomUUID();
        ProvisionedAccountResult existingAccount = buildResult(
                accountId,
                UUID.randomUUID(),
                AdminProvisionableAccountRoleCode.CUSTOMER,
                "customer.01",
                "customer01@example.com"
        );

        when(provisionedAccountPortOut.findProvisionedAccountById(accountId)).thenReturn(Optional.of(existingAccount));
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("PARKING_MANAGER"));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.getProvisionedAccountById(accountId)
        );
    }

    @Test
    void shouldOnlyListEmployeesAssignedToParkingManagersLots() {
        UUID visibleAccountId = UUID.randomUUID();
        UUID hiddenAccountId = UUID.randomUUID();
        ProvisionedAccountResult visible = buildResult(visibleAccountId, UUID.randomUUID());
        ProvisionedAccountResult hidden = buildResult(hiddenAccountId, UUID.randomUUID());
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("PARKING_MANAGER"));
        when(provisionedAccountPortOut.findProvisionedAccounts(any(ProvisionedAccountFilterCommand.class)))
                .thenReturn(List.of(visible, hidden));
        when(employeeAccessGuard.canReadAccount(visibleAccountId)).thenReturn(true);
        when(employeeAccessGuard.canReadAccount(hiddenAccountId)).thenReturn(false);

        List<ProvisionedAccountResult> accounts = provisionedAccountUseCase.getProvisionedAccounts(
                new ProvisionedAccountFilterCommand(null, null, null, null)
        );

        assertEquals(List.of(visibleAccountId), accounts.stream()
                .map(account -> account.account().accountId())
                .toList());
    }

    @Test
    void shouldHideParkingManagersOutsidePartnerOrganization() {
        UUID currentPartnerId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID ownManagerId = UUID.randomUUID();
        UUID otherManagerId = UUID.randomUUID();
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount(
                currentPartnerId,
                AdminProvisionableAccountRoleCode.PARTNER_ADMIN.name()
        ));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(currentPartnerId);
        when(provisionedAccountPortOut.findProvisionedAccounts(any(ProvisionedAccountFilterCommand.class))).thenReturn(List.of(
                buildResult(ownManagerId, UUID.randomUUID(), AdminProvisionableAccountRoleCode.PARKING_MANAGER, "own.manager", "own@example.com"),
                buildResult(otherManagerId, UUID.randomUUID(), AdminProvisionableAccountRoleCode.PARKING_MANAGER, "other.manager", "other@example.com")
        ));
        when(organizationPortOut.findActiveOrganizationIdsByAccountId(currentPartnerId))
                .thenReturn(Set.of(organizationId));
        when(organizationPortOut.findOrganizationIdsByAccountId(ownManagerId))
                .thenReturn(Set.of(organizationId));
        when(organizationPortOut.findOrganizationIdsByAccountId(otherManagerId))
                .thenReturn(Set.of(UUID.randomUUID()));

        List<ProvisionedAccountResult> accounts = provisionedAccountUseCase.getProvisionedAccounts(
                new ProvisionedAccountFilterCommand(null, null, null, null)
        );

        assertEquals(List.of(ownManagerId), accounts.stream().map(result -> result.account().accountId()).toList());
    }

    @Test
    void shouldRejectSystemAdminReadingEmployeeProvisionedAccount() {
        UUID accountId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        ProvisionedAccountResult existingAccount = buildResult(
                accountId,
                roleId,
                AdminProvisionableAccountRoleCode.EMPLOYEE,
                "employee.01",
                "employee01@example.com"
        );

        when(provisionedAccountPortOut.findProvisionedAccountById(accountId)).thenReturn(Optional.of(existingAccount));
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("SYSTEM_ADMIN"));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.getProvisionedAccountById(accountId)
        );
    }

    @Test
    void shouldRejectSystemAdminUpdatingEmployeeProvisionedAccountStatus() {
        UUID accountId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        ProvisionedAccountResult existingAccount = buildResult(
                accountId,
                roleId,
                AdminProvisionableAccountRoleCode.EMPLOYEE,
                "employee.01",
                "employee01@example.com"
        );
        UpdateProvisionedAccountStatusCommand command =
                new UpdateProvisionedAccountStatusCommand(AccountStatus.LOCKED, "Policy violation");

        when(provisionedAccountPortOut.findProvisionedAccountById(accountId)).thenReturn(Optional.of(existingAccount));
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("SYSTEM_ADMIN"));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.updateProvisionedAccountStatus(accountId, command)
        );
        verify(provisionedAccountPortOut, never()).updateProvisionedAccountStatus(
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
        );
        verify(identityProviderAdminPortOut, never()).updateUserEnabled(any(), eq(false));
    }

    @Test
    void shouldRejectSystemAdminUpdatingProvisionedAccountRoleToEmployee() {
        UUID accountId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        ProvisionedAccountResult existingAccount = buildResult(
                accountId,
                roleId,
                AdminProvisionableAccountRoleCode.PARKING_MANAGER,
                "manager.01",
                "manager01@example.com"
        );
        UpdateProvisionedAccountRoleCommand command =
                new UpdateProvisionedAccountRoleCommand(AdminProvisionableAccountRoleCode.EMPLOYEE);

        when(provisionedAccountPortOut.findProvisionedAccountById(accountId)).thenReturn(Optional.of(existingAccount));
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("SYSTEM_ADMIN"));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.updateProvisionedAccountRole(accountId, command)
        );
        verify(provisionedAccountPortOut, never()).updateProvisionedAccountRole(any(), any());
    }

    @Test
    void shouldRejectSystemAdminUpdatingEmployeeRoleEvenWhenTargetRoleIsManaged() {
        UUID accountId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        ProvisionedAccountResult existingAccount = buildResult(
                accountId,
                roleId,
                AdminProvisionableAccountRoleCode.EMPLOYEE,
                "employee.01",
                "employee01@example.com"
        );
        UpdateProvisionedAccountRoleCommand command =
                new UpdateProvisionedAccountRoleCommand(AdminProvisionableAccountRoleCode.PARKING_MANAGER);

        when(provisionedAccountPortOut.findProvisionedAccountById(accountId)).thenReturn(Optional.of(existingAccount));
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("SYSTEM_ADMIN"));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.updateProvisionedAccountRole(accountId, command)
        );
        verify(provisionedAccountPortOut, never()).updateProvisionedAccountRole(any(), any());
    }

    @Test
    void shouldRejectParkingManagerUpdatingProvisionedAccountRoleToSystemAdmin() {
        UUID accountId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        ProvisionedAccountResult existingAccount = buildResult(
                accountId,
                roleId,
                AdminProvisionableAccountRoleCode.EMPLOYEE,
                "employee.01",
                "employee01@example.com"
        );
        UpdateProvisionedAccountRoleCommand command =
                new UpdateProvisionedAccountRoleCommand(AdminProvisionableAccountRoleCode.SYSTEM_ADMIN);

        when(provisionedAccountPortOut.findProvisionedAccountById(accountId)).thenReturn(Optional.of(existingAccount));
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("PARKING_MANAGER"));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> provisionedAccountUseCase.updateProvisionedAccountRole(accountId, command)
        );
        verify(provisionedAccountPortOut, never()).updateProvisionedAccountRole(any(), any());
    }

    @Test
    void shouldInvalidateTargetAccountAfterProvisionedRoleUpdate() {
        UUID accountId = UUID.randomUUID();
        UUID existingRoleId = UUID.randomUUID();
        UUID targetRoleId = UUID.randomUUID();
        ProvisionedAccountResult existingAccount = buildResult(
                accountId,
                existingRoleId,
                AdminProvisionableAccountRoleCode.PARTNER_ADMIN,
                "partner.admin.01",
                "partner.admin01@example.com"
        );
        ProvisionedAccountResult updatedAccount = buildResult(
                accountId,
                targetRoleId,
                AdminProvisionableAccountRoleCode.SYSTEM_ADMIN,
                "partner.admin.01",
                "partner.admin01@example.com"
        );
        UpdateProvisionedAccountRoleCommand command =
                new UpdateProvisionedAccountRoleCommand(AdminProvisionableAccountRoleCode.SYSTEM_ADMIN);

        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("SYSTEM_ADMIN"));
        when(provisionedAccountPortOut.findProvisionedAccountById(accountId))
                .thenReturn(Optional.of(existingAccount), Optional.of(updatedAccount));
        when(provisionedAccountPortOut.findActiveRoleIdByCode(AdminProvisionableAccountRoleCode.SYSTEM_ADMIN))
                .thenReturn(targetRoleId);

        ProvisionedAccountResult result = provisionedAccountUseCase.updateProvisionedAccountRole(accountId, command);

        assertEquals(AdminProvisionableAccountRoleCode.SYSTEM_ADMIN.name(), result.role().roleCode());
        verify(provisionedAccountPortOut).updateProvisionedAccountRole(accountId, targetRoleId);
        verify(accountAccessInvalidationPortIn).invalidateAccount(
                accountId,
                "Vai trò tài khoản của bạn đã được cập nhật.",
                "iam",
                "accounts",
                accountId
        );
    }

    @Test
    void shouldRestoreIdentityProviderEnabledStateWhenStatusTransactionRollsBack() {
        UUID accountId = UUID.randomUUID();
        ProvisionedAccountResult account = buildResult(accountId, UUID.randomUUID(),
                AdminProvisionableAccountRoleCode.EMPLOYEE, "qa.employee", "qa@example.invalid");
        when(provisionedAccountPortOut.findProvisionedAccountById(accountId)).thenReturn(Optional.of(account));
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("PARKING_MANAGER"));
        when(employeeAccessGuard.canReadAccount(accountId)).thenReturn(true);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        doThrow(new IllegalStateException("Identity provider unavailable"))
                .when(identityProviderAdminPortOut).logoutUserSessions("kc-employee-id");

        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThrows(IllegalStateException.class, () -> provisionedAccountUseCase.updateProvisionedAccountStatus(
                    accountId, new UpdateProvisionedAccountStatusCommand(AccountStatus.LOCKED, "QA regression")));
            TransactionSynchronizationManager.getSynchronizations().forEach(
                    synchronization -> synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            var order = inOrder(notificationPortIn, identityProviderAdminPortOut);
            order.verify(notificationPortIn).sendWebNotification(any(SendNotificationCommand.class));
            order.verify(identityProviderAdminPortOut).updateUserEnabled("kc-employee-id", false);
            order.verify(identityProviderAdminPortOut).logoutUserSessions("kc-employee-id");
            order.verify(identityProviderAdminPortOut).updateUserEnabled("kc-employee-id", true);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void notificationFailureShouldNotChangeIdentityProviderState() {
        UUID accountId = UUID.randomUUID();
        ProvisionedAccountResult account = buildResult(accountId, UUID.randomUUID(),
                AdminProvisionableAccountRoleCode.EMPLOYEE, "qa.employee", "qa@example.invalid");
        when(provisionedAccountPortOut.findProvisionedAccountById(accountId)).thenReturn(Optional.of(account));
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("PARKING_MANAGER"));
        when(employeeAccessGuard.canReadAccount(accountId)).thenReturn(true);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        when(notificationPortIn.sendWebNotification(any())).thenThrow(new IllegalStateException("Notification unavailable"));

        assertThrows(IllegalStateException.class, () -> provisionedAccountUseCase.updateProvisionedAccountStatus(
                accountId, new UpdateProvisionedAccountStatusCommand(AccountStatus.DISABLED, "QA regression")));
        verify(identityProviderAdminPortOut, never()).updateUserEnabled(any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    void shouldUpdateEmployeeStatusWhenUpdatingInternalProvisionedAccountStatus() {
        UUID accountId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        UUID changedBy = UUID.randomUUID();
        ProvisionedAccountResult existingAccount = buildResult(
                accountId,
                roleId,
                AdminProvisionableAccountRoleCode.EMPLOYEE,
                "employee.01",
                "employee01@example.com"
        );
        UpdateProvisionedAccountStatusCommand command =
                new UpdateProvisionedAccountStatusCommand(AccountStatus.LOCKED, "Policy violation");

        when(provisionedAccountPortOut.findProvisionedAccountById(accountId)).thenReturn(Optional.of(existingAccount));
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount("PARKING_MANAGER"));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(changedBy);
        when(employeeAccessGuard.canReadAccount(accountId)).thenReturn(true);

        provisionedAccountUseCase.updateProvisionedAccountStatus(accountId, command);

        verify(provisionedAccountPortOut).updateProvisionedAccountStatus(
                eq(accountId),
                eq(AccountStatus.LOCKED),
                eq(UserProfileStatus.SUSPENDED),
                eq(CustomerStatus.INACTIVE),
                eq(EmployeeStatus.SUSPENDED),
                eq(changedBy),
                eq("Policy violation")
        );
        verify(identityProviderAdminPortOut).updateUserEnabled("kc-employee-id", false);
    }

    @Test
    void shouldRevokeParkingManagerMembershipScopesAndSessionsWhenDisabledByPartnerAdmin() {
        UUID partnerAdminId = UUID.randomUUID();
        UUID managerAccountId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        ProvisionedAccountResult existingAccount = buildResult(
                managerAccountId,
                UUID.randomUUID(),
                AdminProvisionableAccountRoleCode.PARKING_MANAGER,
                "manager.01",
                "manager01@example.com"
        );
        UpdateProvisionedAccountStatusCommand command =
                new UpdateProvisionedAccountStatusCommand(AccountStatus.DISABLED, "Manager left the organization");

        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(currentAccount(
                partnerAdminId,
                AdminProvisionableAccountRoleCode.PARTNER_ADMIN.name()
        ));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(partnerAdminId);
        when(provisionedAccountPortOut.findProvisionedAccountById(managerAccountId))
                .thenReturn(Optional.of(existingAccount));
        when(organizationPortOut.findActiveOrganizationIdsByAccountId(partnerAdminId))
                .thenReturn(Set.of(organizationId));
        when(organizationPortOut.findOrganizationIdsByAccountId(managerAccountId))
                .thenReturn(Set.of(organizationId));

        provisionedAccountUseCase.updateProvisionedAccountStatus(managerAccountId, command);

        verify(parkingLotAssignmentPortIn).revokeManagerImmediately(
                managerAccountId,
                "Manager account changed to DISABLED"
        );
        verify(organizationPortOut, never()).deactivateMembershipsAndClearParkingLotScopes(managerAccountId);
        verify(identityProviderAdminPortOut).updateUserEnabled("kc-employee-id", false);
        verify(identityProviderAdminPortOut).logoutUserSessions("kc-employee-id");
    }

    private ProvisionedAccountResult buildResult(UUID accountId, UUID roleId) {
        return buildResult(
                accountId,
                roleId,
                AdminProvisionableAccountRoleCode.EMPLOYEE,
                "employee.01",
                "employee01@example.com"
        );
    }

    private ProvisionedAccountResult buildResult(
            UUID accountId,
            UUID roleId,
            AdminProvisionableAccountRoleCode roleCode,
            String username,
            String email
    ) {
        return new ProvisionedAccountResult(
                new ProvisionedAccountResult.AccountInfoResult(
                        accountId,
                        UUID.randomUUID(),
                        "kc-employee-id",
                        username,
                        email,
                        AccountStatus.ACTIVE,
                        null,
                        null
                ),
                new ProvisionedAccountResult.RoleInfoResult(
                        roleId,
                        roleCode.name(),
                        roleCode.name(),
                        List.of("PROFILE_READ_SELF")
                )
        );
    }

    private CurrentAccountAccess currentAccount(String roleCode) {
        return currentAccount(UUID.randomUUID(), roleCode);
    }

    private CurrentAccountAccess currentAccount(UUID accountId, String roleCode) {
        boolean platform = "SYSTEM_ADMIN".equals(roleCode);
        boolean partner = "PARTNER_ADMIN".equals(roleCode);
        boolean assigned = "PARKING_MANAGER".equals(roleCode);
        Set<String> permissions = new java.util.HashSet<>(Set.of(
                "ACCOUNT_CREATE_ALL", "ACCOUNT_UPDATE_ALL"));
        permissions.add(platform ? OrganizationAccessGuard.PARKING_SCOPE_PLATFORM
                : partner ? OrganizationAccessGuard.PARKING_SCOPE_PARTNER
                : assigned ? OrganizationAccessGuard.PARKING_SCOPE_ASSIGNED : "ACCOUNT_READ_ALL");
        return new CurrentAccountAccess(
                accountId,
                "subject",
                "current.user",
                "current@example.com",
                UUID.randomUUID(),
                roleCode, true, partner,
                partner ? Set.of(UUID.randomUUID()) : Set.of(),
                assigned ? Set.of(UUID.randomUUID()) : Set.of(),
                AccountStatus.ACTIVE,
                assigned ? EmployeeStatus.ACTIVE : null,
                null, null, false, permissions
        );
    }
}
