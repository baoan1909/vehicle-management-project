package com.ban.vehicle_management.domain.iam.partnerregistration.policy;

import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.domain.iam.organization.model.Organization;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfileAvatar;
import com.ban.vehicle_management.domain.shared.address.VietnamAddress;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PartnerApprovalValidator {

    public void validateBeforeApproval(
            ApprovalRequest approvalRequest,
            Account applicantAccount,
            UserProfile userProfile,
            List<UserProfileAvatar> avatars,
            String organizationCode,
            String organizationName,
            Organization.OrganizationAddress organizationAddress
    ) {
        // 1. ApprovalRequest must be PENDING
        if (approvalRequest.getStatus() != ApprovalRequestStatus.PENDING) {
            throw new ConflictException("Partner registration has already been reviewed");
        }

        // 2. Account must be PENDING
        if (applicantAccount.getStatus() != AccountStatus.PENDING) {
            throw new ConflictException("Partner applicant account is not pending");
        }

        // 3. Account must be the applicant
        if (!applicantAccount.getAccountId().equals(approvalRequest.getRequestedBy())) {
            throw new ConflictException("Account does not match approval request applicant");
        }

        // 4. Account must have PARTNER_ADMIN role (roleId check is done in use case)

        // 5. Email must be verified (checked externally via Keycloak)

        validateRequiredProfile(userProfile, organizationCode, organizationName,
                organizationAddress != null && hasCompleteAddress(organizationAddress.getStructuredAddress()));
    }

    /** Shared by profile submission, pending-profile updates and approval. */
    public static void validateRequiredProfile(UserProfile userProfile, String organizationCode,
            String organizationName, boolean hasOrganizationAddress) {
        if (userProfile == null) {
            throw new BadRequestException("Không tìm thấy hồ sơ người đăng ký.");
        }

        // 7. Full name must be valid
        if (userProfile.getFullName() == null || userProfile.getFullName().isBlank()) {
            throw missing("Vui lòng nhập họ và tên.", "fullName");
        }

        // 8. Phone number must exist and be unique (uniqueness is checked by the use case)
        if (userProfile.getPhoneNumber() == null || userProfile.getPhoneNumber().isBlank()) {
            throw missing("Vui lòng nhập số điện thoại.", "phoneNumber");
        }

        // 9. Date of birth must be valid
        if (userProfile.getDateOfBirth() == null) {
            throw missing("Vui lòng nhập ngày sinh.", "dateOfBirth");
        }

        // 10. Gender must be valid
        if (userProfile.getGender() == null || userProfile.getGender().isBlank()) {
            throw missing("Vui lòng chọn giới tính.", "gender");
        }

        // 11. Identify card must exist and be unique (checked at profile level)
        if (userProfile.getIdentifyCard() == null || userProfile.getIdentifyCard().isBlank()) {
            throw missing("Vui lòng nhập CCCD/CMND.", "identifyCard");
        }

        // Avatar moderation is independent from onboarding and account activation.

        // 13. Personal address must be valid
        if (!hasCompleteAddress(userProfile.getStructuredAddress())) {
            throw missing("Vui lòng bổ sung địa chỉ liên hệ cá nhân.", "structuredAddress");
        }
        // Address validation is done by VietnamAddressPolicy at profile update

        // 14. Organization data must be valid
        if (organizationCode == null || organizationCode.isBlank()) {
            throw missing("Vui lòng nhập mã đơn vị.", "organizationCode");
        }
        if (organizationName == null || organizationName.isBlank()) {
            throw missing("Vui lòng nhập tên đơn vị.", "organizationName");
        }

        // 15. Organization address must be valid
        if (!hasOrganizationAddress) {
            throw missing("Vui lòng bổ sung địa chỉ đơn vị.", "organizationAddress");
        }
        // Address validation is done by VietnamAddressPolicy

        // 16. Organization code must not exist
        // This is checked in the use case

        // 17. No existing organization or membership from previous approval
        // This is checked in the use case
    }

    private static BadRequestException missing(String message, String field) {
        return new BadRequestException(message, "PARTNER_PROFILE_INCOMPLETE", field);
    }

    public static boolean hasCompleteAddress(VietnamAddress address) {
        return address != null
                && address.getProvinceCode() != null && !address.getProvinceCode().isBlank()
                && address.getWardCode() != null && !address.getWardCode().isBlank()
                && address.getAddressDetail() != null && !address.getAddressDetail().isBlank();
    }
}
