package com.ban.vehicle_management.domain.iam.partnerregistration.policy;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.domain.iam.organization.model.Organization;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfileAvatar;
import com.ban.vehicle_management.domain.shared.address.VietnamAddress;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.enumeration.people.UserProfileAvatarStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.ban.vehicle_management.shared.exception.BadRequestException;

class PartnerApprovalValidatorTest {

    private final PartnerApprovalValidator validator = new PartnerApprovalValidator();

    @ParameterizedTest
    @ValueSource(strings = {"fullName", "phoneNumber", "dateOfBirth", "gender", "identifyCard", "structuredAddress", "organizationCode", "organizationName", "organizationAddress"})
    void submissionAndApprovalRejectTheSameMissingRequiredField(String field) {
        Fixture fixture = completeFixture();
        switch (field) {
            case "fullName" -> fixture.profile().setFullName(" ");
            case "phoneNumber" -> fixture.profile().setPhoneNumber(null);
            case "dateOfBirth" -> fixture.profile().setDateOfBirth(null);
            case "gender" -> fixture.profile().setGender(null);
            case "identifyCard" -> fixture.profile().setIdentifyCard(null);
            case "structuredAddress" -> fixture.profile().setStructuredAddress(null);
            default -> { }
        }
        String code = "organizationCode".equals(field) ? "" : "PARTNER_ABC";
        String name = "organizationName".equals(field) ? "" : "Đối tác ABC";
        Organization.OrganizationAddress address = "organizationAddress".equals(field) ? null : fixture.organizationAddress();
        BadRequestException submission = assertThrows(BadRequestException.class, () -> PartnerApprovalValidator.validateRequiredProfile(
                fixture.profile(), code, name, address != null));
        BadRequestException approval = assertThrows(BadRequestException.class, () -> validator.validateBeforeApproval(
                fixture.approval(), fixture.account(), fixture.profile(), List.of(), code, name, address));
        assertEquals("PARTNER_PROFILE_INCOMPLETE", submission.code());
        assertEquals(field, submission.field());
        assertEquals(submission.getMessage(), approval.getMessage());
    }

    @Test
    void shouldAcceptCurrentActiveAvatarAndCompleteProfile() {
        Fixture fixture = completeFixture();

        assertDoesNotThrow(() -> validator.validateBeforeApproval(
                fixture.approval(),
                fixture.account(),
                fixture.profile(),
                List.of(fixture.avatar()),
                "PARTNER_ABC",
                "Đối tác ABC",
                fixture.organizationAddress()
        ));
    }

    @Test
    void shouldAcceptCompleteProfileWithoutApprovedAvatar() {
        Fixture fixture = completeFixture();
        fixture.avatar().setStatus(UserProfileAvatarStatus.REPLACED);

        assertDoesNotThrow(() -> validator.validateBeforeApproval(
                fixture.approval(),
                fixture.account(),
                fixture.profile(),
                List.of(fixture.avatar()),
                "PARTNER_ABC",
                "Đối tác ABC",
                fixture.organizationAddress()
        ));
    }

    private Fixture completeFixture() {
        UUID accountId = UUID.randomUUID();
        ApprovalRequest approval = new ApprovalRequest();
        approval.setRequestedBy(accountId);
        approval.setStatus(ApprovalRequestStatus.PENDING);

        Account account = new Account();
        account.setAccountId(accountId);
        account.setStatus(AccountStatus.PENDING);

        UserProfile profile = new UserProfile();
        profile.setFullName("Nguyễn Văn A");
        profile.setDateOfBirth(LocalDate.of(1990, 1, 1));
        profile.setGender("Nam");
        profile.setPhoneNumber("0901234567");
        profile.setIdentifyCard("079090000001");
        profile.setStructuredAddress(VietnamAddress.ofCurrent("79", "26734", "12 Nguyễn Văn A"));

        UserProfileAvatar avatar = new UserProfileAvatar();
        avatar.setStatus(UserProfileAvatarStatus.ACTIVE);
        avatar.setCurrent(true);

        Organization.OrganizationAddress organizationAddress = new Organization.OrganizationAddress();
        organizationAddress.setStructuredAddress(
                VietnamAddress.ofLegacy("79", "760", "26734", "12 Nguyễn Văn B")
        );
        return new Fixture(approval, account, profile, avatar, organizationAddress);
    }

    private record Fixture(
            ApprovalRequest approval,
            Account account,
            UserProfile profile,
            UserProfileAvatar avatar,
            Organization.OrganizationAddress organizationAddress
    ) {
    }
}
