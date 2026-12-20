package com.ban.vehicle_management.application.iam.partnerregistration.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.catalog.seed.port.out.PartnerCatalogSeedPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.account.port.out.IdentityProviderAdminPortOut;
import com.ban.vehicle_management.application.iam.partnerregistration.model.command.CompletePartnerProfileCommand;
import com.ban.vehicle_management.application.iam.partnerregistration.model.command.ReviewPartnerRegistrationCommand;
import com.ban.vehicle_management.application.iam.partnerregistration.port.in.PartnerRegistrationPortIn;
import com.ban.vehicle_management.application.notification.notification.usecase.RequiresNewNotificationSender;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.domain.shared.address.VietnamAddress;
import com.ban.vehicle_management.infrastructure.mail.VehicleMailService;
import com.ban.vehicle_management.infrastructure.persistence.adapter.iam.AccountAuthorizationPersistenceAdapter;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.ScopedAccessDeniedException;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
@ActiveProfiles("test")
class PartnerRegistrationTransactionIT extends PostgresIntegrationTestSupport {

    private static final UUID SYSTEM_ADMIN_ROLE_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PARTNER_ADMIN_ROLE_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000006");

    @Autowired PartnerRegistrationPortIn partnerRegistration;
    @Autowired com.ban.vehicle_management.application.iam.organization.port.in.OrganizationPortIn organizations;
    @Autowired AccountAuthorizationPersistenceAdapter authorizationAdapter;
    @Autowired JdbcTemplate jdbcTemplate;

    @MockitoBean CurrentAccountPortIn currentAccount;
    @MockitoBean IdentityProviderAdminPortOut identityProvider;
    @MockitoSpyBean PartnerCatalogSeedPortOut partnerCatalogSeed;
    @MockitoBean VehicleMailService vehicleMailService;
    @MockitoBean RequiresNewNotificationSender notificationSender;

    private final Set<UUID> createdAccountIds = new HashSet<>();
    private final Set<UUID> createdProfileIds = new HashSet<>();
    private final Set<String> createdOrganizationCodes = new HashSet<>();
    private UUID reviewerId;

    @BeforeEach
    void setUpReviewer() {
        reset(currentAccount, identityProvider, partnerCatalogSeed, vehicleMailService, notificationSender);
        reviewerId = createAccount(null, SYSTEM_ADMIN_ROLE_ID, AccountStatus.ACTIVE, "reviewer");
        when(currentAccount.getCurrentAccountIdOrThrow()).thenReturn(reviewerId);
        when(identityProvider.isEmailVerified(any())).thenReturn(true);
    }

    @AfterEach
    void cleanUpCommittedFixtures() {
        createdAccountIds.forEach(accountId -> {
            jdbcTemplate.update("delete from operations.approval_requests where requested_by = ?", accountId);
            jdbcTemplate.update("delete from iam.organization_memberships where account_id = ?", accountId);
        });
        createdOrganizationCodes.forEach(code -> {
            for (String table : new String[]{"price_rules", "price_plans", "ticket_types", "vehicle_types"}) {
                jdbcTemplate.update("delete from catalog." + table + " where organization_id in (select organization_id from iam.organizations where code=?)", code);
            }
            jdbcTemplate.update("delete from iam.organizations where code = ?", code);
        });
        createdAccountIds.forEach(accountId ->
                jdbcTemplate.update("delete from iam.accounts where account_id = ?", accountId));
        createdProfileIds.forEach(profileId ->
                jdbcTemplate.update("delete from people.user_profiles where user_profile_id = ?", profileId));
    }

    @Test
    void approvalCommitsAccountOrganizationMembershipAndEffectivePartnerAccessTogether() {
        Fixture fixture = createPendingRegistration();

        partnerRegistration.approveRegistration(
                fixture.approvalRequestId(), new ReviewPartnerRegistrationCommand("Approved"));

        assertEquals("ACTIVE", scalar("select status from iam.accounts where account_id = ?",
                fixture.accountId(), String.class));
        assertEquals("APPROVED", scalar(
                "select status from operations.approval_requests where approval_request_id = ?",
                fixture.approvalRequestId(), String.class));
        UUID organizationId = scalar("select organization_id from iam.organizations where code = ?",
                fixture.organizationCode(), UUID.class);
        assertEquals(1L, count("select count(*) from iam.organization_memberships "
                + "where organization_id = ? and account_id = ? and status = 'ACTIVE'",
                organizationId, fixture.accountId()));

        assertDraftCatalog(organizationId);
        CurrentAccountAccess access = authorizationAdapter.findByAccountId(fixture.accountId()).orElseThrow();
        assertTrue(access.hasActivePartnerOrganizationMembership());
        assertTrue(access.activeOrganizationIds().contains(organizationId));
        assertTrue(access.getEffectivePermissionCodes().contains("PARKING_SCOPE_PARTNER"));
    }

    @Test
    void failureAfterMembershipCreationRollsBackTheWholeApprovalTransaction() {
        Fixture fixture = createPendingRegistration();
        doThrow(new IllegalStateException("catalog seed failed"))
                .when(partnerCatalogSeed).copySharedCatalog(any());

        assertThrows(IllegalStateException.class, () -> partnerRegistration.approveRegistration(
                fixture.approvalRequestId(), new ReviewPartnerRegistrationCommand("Approved")));

        assertEquals("PENDING", scalar("select status from iam.accounts where account_id = ?",
                fixture.accountId(), String.class));
        assertEquals("PENDING", scalar(
                "select status from operations.approval_requests where approval_request_id = ?",
                fixture.approvalRequestId(), String.class));
        assertEquals(0L, count("select count(*) from iam.organizations where code = ?",
                fixture.organizationCode()));
        assertEquals(0L, count("select count(*) from iam.organization_memberships where account_id = ?",
                fixture.accountId()));
        assertFalse(authorizationAdapter.findByAccountId(fixture.accountId()).orElseThrow()
                .getEffectivePermissionCodes().contains("PARKING_SCOPE_PARTNER"));
    }

    @Test
    void rejectionIsFinalWithoutActivatingPartnerScope() {
        Fixture fixture = createPendingRegistration();

        partnerRegistration.rejectRegistration(
                fixture.approvalRequestId(), new ReviewPartnerRegistrationCommand("Incomplete evidence"));

        assertEquals("PENDING", scalar("select status from iam.accounts where account_id = ?",
                fixture.accountId(), String.class));
        assertEquals("REJECTED", scalar(
                "select status from operations.approval_requests where approval_request_id = ?",
                fixture.approvalRequestId(), String.class));
        assertEquals(0L, count("select count(*) from iam.organizations where code = ?",
                fixture.organizationCode()));
        assertFalse(authorizationAdapter.findByAccountId(fixture.accountId()).orElseThrow()
                .canUseBusinessPermissions());
    }

    @Test
    void eachApplicantReadsTheirOwnRegistrationStatusAndDecisionNote() {
        Fixture rejected = createPendingRegistration();
        Fixture pending = createPendingRegistration();
        String note = "Bổ sung giấy tờ kinh doanh theo hồ sơ QA";
        partnerRegistration.rejectRegistration(
                rejected.approvalRequestId(), new ReviewPartnerRegistrationCommand(note));

        when(currentAccount.getCurrentAccountIdOrThrow()).thenReturn(rejected.accountId());
        var rejectedView = partnerRegistration.getMyLatestRegistration();
        assertEquals(rejected.approvalRequestId(), rejectedView.approvalRequestId());
        assertEquals(ApprovalRequestStatus.REJECTED, rejectedView.status());
        assertEquals(note, rejectedView.note());

        when(currentAccount.getCurrentAccountIdOrThrow()).thenReturn(pending.accountId());
        var pendingView = partnerRegistration.getMyLatestRegistration();
        assertEquals(pending.approvalRequestId(), pendingView.approvalRequestId());
        assertEquals(ApprovalRequestStatus.PENDING, pendingView.status());
        assertFalse(note.equals(pendingView.note()));
    }

    @Test
    void disabledApplicantCannotReadRegistrationWithAnExistingIdentity() {
        Fixture fixture = createPendingRegistration();
        when(currentAccount.getCurrentAccountIdOrThrow()).thenReturn(fixture.accountId());
        assertEquals(fixture.approvalRequestId(), partnerRegistration.getMyLatestRegistration().approvalRequestId());

        jdbcTemplate.update("update iam.accounts set status = 'DISABLED' where account_id = ?", fixture.accountId());

        assertThrows(ScopedAccessDeniedException.class, partnerRegistration::getMyLatestRegistration);
    }

    @Test
    void approvalOfAnEarlierProfileRevisionCreatesNoOrganizationOrMembership() {
        Fixture fixture = createPendingRegistration();
        var reviewed = partnerRegistration.getPartnerRegistration(fixture.approvalRequestId());
        long reviewedRevision = readProfileRevision(fixture.approvalRequestId());
        assertEquals(reviewedRevision, reviewed.reviewRevision());
        VietnamAddress address = VietnamAddress.ofCurrent("01", "00004", "2 Test Street");

        when(currentAccount.getCurrentAccountIdOrThrow()).thenReturn(fixture.accountId());
        partnerRegistration.completeMyProfile(new CompletePartnerProfileCommand(
                "Updated QA Applicant", LocalDate.of(1990, 1, 1), "Nam", reviewed.applicantPhoneNumber(),
                "123456789012", address, fixture.organizationCode(), "Updated QA Organization", address));
        var revised = partnerRegistration.getMyLatestRegistration();
        assertEquals(fixture.approvalRequestId(), revised.approvalRequestId());
        assertEquals(reviewedRevision + 1, readProfileRevision(fixture.approvalRequestId()));
        assertEquals(reviewedRevision + 1, revised.reviewRevision());

        partnerRegistration.completeMyProfile(new CompletePartnerProfileCommand(
                "Latest QA Applicant", LocalDate.of(1990, 1, 1), "Nam", reviewed.applicantPhoneNumber(),
                "123456789012", address, fixture.organizationCode(), "Latest QA Organization", address));
        assertEquals(reviewedRevision + 2, readProfileRevision(fixture.approvalRequestId()));

        when(currentAccount.getCurrentAccountIdOrThrow()).thenReturn(reviewerId);
        assertThrows(ConflictException.class, () -> partnerRegistration.approveRegistration(
                fixture.approvalRequestId(), new ReviewPartnerRegistrationCommand("Old revision", reviewedRevision)));

        var latest = partnerRegistration.getPartnerRegistration(fixture.approvalRequestId());
        assertEquals(ApprovalRequestStatus.PENDING, latest.status());
        assertEquals(reviewedRevision + 2, latest.reviewRevision());
        assertEquals("Latest QA Organization", latest.organizationName());
        assertNotNull(latest.updatedAt());
        assertEquals(0L, count("select count(*) from iam.organizations where code = ?", fixture.organizationCode()));
        assertEquals(0L, count("select count(*) from iam.organization_memberships where account_id = ?", fixture.accountId()));

        partnerRegistration.approveRegistration(fixture.approvalRequestId(),
                new ReviewPartnerRegistrationCommand("Latest revision", latest.reviewRevision()));
        assertEquals(ApprovalRequestStatus.APPROVED,
                partnerRegistration.getPartnerRegistration(fixture.approvalRequestId()).status());
        assertEquals(1L, count("select count(*) from iam.organizations where code = ?", fixture.organizationCode()));
    }

    private long readProfileRevision(UUID approvalId) {
        return scalar("select coalesce((request_data->>'onboardingProfileRevision')::bigint, 0) "
                + "from operations.approval_requests where approval_request_id = ?", approvalId, Long.class);
    }

    @Test
    void rejectedPartnerCanResubmitAsNewPendingRequestWithoutEarlyPartnerAccess() {
        Fixture fixture = createPendingRegistration();
        partnerRegistration.rejectRegistration(
                fixture.approvalRequestId(), new ReviewPartnerRegistrationCommand("Incomplete evidence"));
        when(currentAccount.getCurrentAccountIdOrThrow()).thenReturn(fixture.accountId());

        var resubmitted = partnerRegistration.resubmitMyRegistration();

        assertFalse(fixture.approvalRequestId().equals(resubmitted.approvalRequestId()));
        assertEquals("PENDING", resubmitted.status().name());
        assertEquals(1L, count("select count(*) from operations.approval_requests "
                + "where requested_by = ? and request_type = 'PARTNER_REGISTRATION' and status = 'REJECTED'",
                fixture.accountId()));
        assertEquals(1L, count("select count(*) from operations.approval_requests "
                + "where requested_by = ? and request_type = 'PARTNER_REGISTRATION' and status = 'PENDING'",
                fixture.accountId()));
        assertEquals("PENDING", scalar("select status from iam.accounts where account_id = ?",
                fixture.accountId(), String.class));
        assertEquals(0L, count("select count(*) from iam.organization_memberships where account_id = ?",
                fixture.accountId()));
        assertFalse(authorizationAdapter.findByAccountId(fixture.accountId()).orElseThrow()
                .canUseBusinessPermissions());
    }

    @Test
    void directOrganizationCreationAlsoCopiesOnlyDrafts() {
        Fixture fixture = createPendingRegistration();
        jdbcTemplate.update("update iam.accounts set status='ACTIVE' where account_id=?", fixture.accountId());
        var organization = new com.ban.vehicle_management.domain.iam.organization.model.Organization();
        organization.setCode(fixture.organizationCode());
        organization.setName("Direct partner organization");
        var saved = organizations.createOrganization(organization, fixture.accountId());
        assertDraftCatalog(saved.getOrganizationId());
    }

    private void assertDraftCatalog(UUID organizationId) {
        for (String table : new String[]{"vehicle_types", "ticket_types", "price_plans"}) {
            String state = table.equals("ticket_types") ? "status" : "lifecycle_status";
            assertTrue(count("select count(*) from catalog." + table + " where organization_id=?", organizationId) > 0);
            assertEquals(0L, count("select count(*) from catalog." + table + " where organization_id=? and " + state + "<>'DRAFT'", organizationId));
        }
        assertEquals(0L, count(
                "select count(*) from catalog.price_rules where organization_id=?",
                organizationId));
    }

    private Fixture createPendingRegistration() {
        UUID profileId = UUID.randomUUID();
        createdProfileIds.add(profileId);
        UUID accountId = createAccount(null, PARTNER_ADMIN_ROLE_ID, AccountStatus.PENDING, "partner");
        UUID approvalId = UUID.randomUUID();
        String organizationCode = ("PARTNER-" + UUID.randomUUID().toString().substring(0, 8)).toUpperCase();
        createdOrganizationCodes.add(organizationCode);
        String phone = "09" + String.format("%08d", Math.abs(accountId.hashCode() % 100_000_000));
        String identity = "ID" + accountId.toString().replace("-", "").substring(0, 12);

        jdbcTemplate.update(
                """
                insert into people.user_profiles (
                    user_profile_id, full_name, date_of_birth, gender, phone_number,
                    address_detail, province_code, ward_code, address_display,
                    identify_card, status, created_at
                ) values (?, ?, date '1990-01-01', 'MALE', ?, ?, '01', '00004', ?, ?, 'ACTIVE', now())
                """,
                profileId, "Partner Applicant", phone, "1 Test Street",
                "1 Test Street, Phuong Ba Dinh, Ha Noi", identity);
        jdbcTemplate.update("update iam.accounts set user_profile_id = ? where account_id = ?",
                profileId, accountId);
        String requestJson = """
                {"organizationCode":"%s","organizationName":"Test Partner Organization",
                 "organizationAddressDetail":"2 Test Street","organizationProvinceCode":"01",
                 "organizationWardCode":"00004",
                 "organizationAddressDisplay":"2 Test Street, Phuong Ba Dinh, Ha Noi"}
                """.formatted(organizationCode).replaceAll("\\s+", " ");
        jdbcTemplate.update(
                """
                insert into operations.approval_requests (
                    approval_request_id, request_type, target_schema, target_table, target_id,
                    status, requested_by, request_data, created_at
                ) values (?, 'PARTNER_REGISTRATION', 'iam', 'accounts', ?,
                          'PENDING', ?, cast(? as jsonb), now())
                """,
                approvalId, accountId, accountId, requestJson);
        return new Fixture(accountId, approvalId, organizationCode);
    }

    private UUID createAccount(UUID profileId, UUID roleId, AccountStatus status, String prefix) {
        UUID accountId = UUID.randomUUID();
        createdAccountIds.add(accountId);
        jdbcTemplate.update(
                """
                insert into iam.accounts (
                    account_id, user_profile_id, username, email, keycloak_user_id,
                    role_id, status, failed_login_count, created_at
                ) values (?, ?, ?, ?, ?, ?, ?, 0, now())
                """,
                accountId, profileId, prefix + "-" + accountId,
                prefix + "-" + accountId + "@example.com", "subject-" + accountId,
                roleId, status.name());
        return accountId;
    }

    private long count(String sql, Object... args) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    private <T> T scalar(String sql, Object argument, Class<T> type) {
        return jdbcTemplate.queryForObject(sql, type, argument);
    }

    private record Fixture(UUID accountId, UUID approvalRequestId, String organizationCode) {}
}
