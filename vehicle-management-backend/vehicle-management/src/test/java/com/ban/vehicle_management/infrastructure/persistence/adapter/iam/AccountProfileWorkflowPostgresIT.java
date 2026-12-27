package com.ban.vehicle_management.infrastructure.persistence.adapter.iam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.iam.account.model.command.UpdateAccountProfileCommand;
import com.ban.vehicle_management.application.iam.account.port.in.AccountProfilePortIn;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.account.port.out.IdentityProviderAdminPortOut;
import com.ban.vehicle_management.application.people.userprofile.port.in.UserProfileAvatarPortIn;
import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.domain.shared.address.VietnamAddress;
import com.ban.vehicle_management.domain.operations.approvalrequest.policy.OnboardingProfileReviewPolicy;
import com.ban.vehicle_management.infrastructure.mail.VehicleMailService;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.ApprovalRequestEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.RoleRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.ApprovalRequestRepository;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.people.UserProfileStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AccountProfileWorkflowPostgresIT extends PostgresIntegrationTestSupport {
    @Autowired ProvisionedAccountPersistenceAdapter provisionedAccounts;
    @Autowired AccountProfilePortIn profiles;
    @Autowired RoleRepository roles;
    @Autowired ApprovalRequestRepository approvals;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean CurrentAccountPortIn currentAccount;
    @MockitoBean IdentityProviderAdminPortOut identityProvider;
    @MockitoBean UserProfileAvatarPortIn avatars;
    @MockitoBean VehicleMailService mail;

    @BeforeEach
    void setup() {
        when(avatars.withResolvedAvatarUrl(any())).thenAnswer(call -> call.getArgument(0));
        when(identityProvider.isEmailVerified(any())).thenReturn(true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SYSTEM_ADMIN", "PARTNER_ADMIN", "PARKING_MANAGER", "EMPLOYEE", "CUSTOMER"})
    void creationImmediatelyReturnsTheAssignedRoleInTheSamePersistenceContext(String roleCode) {
        Account account = createAccount(roleCode);
        var result = provisionedAccounts.findProvisionedAccountById(account.getAccountId()).orElseThrow();
        assertNotNull(result.role());
        assertEquals(roleCode, result.role().roleCode());
        assertNotEquals("ROLE_DISABLED", result.lifecycle().operationalAccessState());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SYSTEM_ADMIN", "PARTNER_ADMIN", "PARKING_MANAGER", "EMPLOYEE", "CUSTOMER"})
    void pendingProfileUpdateKeepsTheSameRequestAndRejectsAnOlderDraft(String roleCode) {
        Account account = createAccount(roleCode);
        UUID accountId = account.getAccountId();
        when(currentAccount.getCurrentAccountIdOrThrow()).thenReturn(accountId);
        UUID targetId = accountId;
        String requestType = "SYSTEM_ADMIN_ONBOARDING";
        String targetSchema = "iam";
        String targetTable = "accounts";
        if (roleCode.equals("EMPLOYEE") || roleCode.equals("PARKING_MANAGER")) {
            targetId = UUID.randomUUID();
            requestType = "INTERNAL_EMPLOYEE_ONBOARDING";
            targetSchema = "people";
            targetTable = "employees";
            jdbc.update("insert into people.employees (employee_id,user_profile_id,employee_code,status) values (?,?,?,'INACTIVE')",
                    targetId, account.getUserProfileId(), "QA_" + targetId.toString().replace("-", "").substring(0, 12));
        } else if (roleCode.equals("CUSTOMER")) {
            targetId = UUID.randomUUID();
            requestType = "CUSTOMER_ONBOARDING";
            targetSchema = "people";
            targetTable = "customers";
            jdbc.update("insert into people.customers (customer_id,user_profile_id,customer_code,customer_type,status,approval_status) values (?,?,?,'REGISTERED','INACTIVE','PENDING')",
                    targetId, account.getUserProfileId(), "QA_" + targetId.toString().replace("-", "").substring(0, 12));
        } else if (roleCode.equals("PARTNER_ADMIN")) {
            requestType = "PARTNER_REGISTRATION";
        }
        ApprovalRequestEntity request = new ApprovalRequestEntity();
        request.setApprovalRequestId(UUID.randomUUID());
        request.setRequestType(requestType);
        request.setTargetSchema(targetSchema);
        request.setTargetTable(targetTable);
        request.setTargetId(targetId);
        request.setRequestedBy(accountId);
        request.setStatus(ApprovalRequestStatus.PENDING);
        request.setRequestData(Map.of(
                "organizationCode", "QA_DRAFT",
                "organizationName", "QA draft",
                "organizationProvinceCode", "79",
                "organizationWardCode", "26734",
                "organizationAddressDetail", "34 Duong kiem thu",
                "organizationAddressDisplay", "34 Duong kiem thu, TP Ho Chi Minh"));
        request = approvals.saveAndFlush(request);
        var submittedAt = request.getCreatedAt();

        profiles.updateMyProfile(patch(request.getApprovalRequestId(), 0L, "QA Updated"));

        var saved = approvals.findById(request.getApprovalRequestId()).orElseThrow();
        assertEquals(ApprovalRequestStatus.PENDING, saved.getStatus());
        assertEquals(submittedAt, saved.getCreatedAt());
        assertEquals(1L, OnboardingProfileReviewPolicy.revision(saved.getRequestData()));
        assertEquals("QA_DRAFT", saved.getRequestData().get("organizationCode"));
        assertEquals(1, jdbc.queryForObject("select count(*) from operations.approval_requests where requested_by=?", Integer.class, accountId));
        assertEquals("QA Updated", jdbc.queryForObject("select full_name from people.user_profiles where user_profile_id=?", String.class, account.getUserProfileId()));
        assertEquals(1L, profiles.getMyProfile().pendingReview().reviewRevision());
        assertEquals(request.getApprovalRequestId(), profiles.getMyProfile().pendingReview().approvalRequestId());
        profiles.updateMyProfile(patch(request.getApprovalRequestId(), 1L, "QA Updated"));
        assertEquals(1L, OnboardingProfileReviewPolicy.revision(approvals.findById(request.getApprovalRequestId()).orElseThrow().getRequestData()));
        assertEquals(roleCode.equals("EMPLOYEE") || roleCode.equals("PARKING_MANAGER") ? 1 : 0,
                jdbc.queryForObject("select count(*) from people.employees where user_profile_id=?", Integer.class, account.getUserProfileId()));
        assertEquals(roleCode.equals("CUSTOMER") ? 1 : 0,
                jdbc.queryForObject("select count(*) from people.customers where user_profile_id=?", Integer.class, account.getUserProfileId()));
        UUID requestId = request.getApprovalRequestId();
        assertThrows(ConflictException.class, () -> profiles.updateMyProfile(patch(requestId, 0L, "Stale overwrite")));
    }

    private UpdateAccountProfileCommand patch(UUID requestId, long revision, String name) {
        return new UpdateAccountProfileCommand(name, null, null, null, null, null, null, null, null, null, requestId, revision);
    }

    private Account createAccount(String roleCode) {
        UUID id = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        UserProfile profile = new UserProfile();
        profile.setUserProfileId(profileId);
        profile.setFullName("QA Initial");
        profile.setPhoneNumber("09" + String.format("%08d", Math.floorMod(id.getLeastSignificantBits(), 100_000_000L)));
        profile.setDateOfBirth(LocalDate.of(1995, 1, 1));
        profile.setGender("MALE");
        profile.setIdentifyCard("079" + String.format("%09d", Math.floorMod(id.getMostSignificantBits(), 1_000_000_000L)));
        VietnamAddress address = VietnamAddress.ofCurrent("79", "26734", "12 Duong kiem thu");
        address.setAddressDisplay("12 Duong kiem thu, TP Ho Chi Minh");
        profile.setStructuredAddress(address);
        profile.setStatus(UserProfileStatus.ACTIVE);
        Account account = new Account();
        account.setAccountId(id);
        account.setUserProfileId(profileId);
        account.setRoleId(roles.findByCodeAndIsActiveTrue(roleCode).orElseThrow().getRoleId());
        account.setUsername("qa_" + id.toString().replace("-", "").substring(0, 16));
        account.setEmail(account.getUsername() + "@qa.invalid");
        account.setKeycloakUserId(id.toString());
        account.setStatus(AccountStatus.ACTIVE);
        account.setFailedLoginCount(0);
        provisionedAccounts.provisionAccount(account, profile);
        return account;
    }
}
