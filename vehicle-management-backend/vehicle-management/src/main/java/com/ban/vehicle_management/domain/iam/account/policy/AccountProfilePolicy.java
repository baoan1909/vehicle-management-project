package com.ban.vehicle_management.domain.iam.account.policy;

import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.domain.shared.address.VietnamAddress;
import com.ban.vehicle_management.domain.shared.address.VietnamAddressPolicy;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.utils.TextValidationUtils;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class AccountProfilePolicy {

    private final VietnamAddressPolicy vietnamAddressPolicy;

    @Autowired
    public AccountProfilePolicy(VietnamAddressPolicy vietnamAddressPolicy) {
        this.vietnamAddressPolicy = vietnamAddressPolicy;
    }

    public AccountProfilePolicy() {
        this.vietnamAddressPolicy = null;
    }

    public String normalizeRequiredFullName(String fullName) {
        return TextValidationUtils.normalizeRequiredText(fullName, "fullName", 150);
    }

    public String normalizeRequiredPhoneNumber(String phoneNumber) {
        String normalizedPhoneNumber = TextValidationUtils.normalizePhoneNumber(phoneNumber, "phoneNumber", 20);
        if (normalizedPhoneNumber == null) {
            throw new BadRequestException("phoneNumber must not be blank");
        }
        return normalizedPhoneNumber;
    }

    public String normalizeNullableFullName(String fullName) {
        return TextValidationUtils.normalizeNullableText(fullName, "fullName", 150);
    }

    public String normalizeNullablePhoneNumber(String phoneNumber) {
        return TextValidationUtils.normalizePhoneNumber(phoneNumber, "phoneNumber", 20);
    }

    public String normalizeNullableGender(String gender) {
        return TextValidationUtils.normalizeNullableText(gender, "gender", 20);
    }

    public String normalizeNullableIdentifyCard(String identifyCard) {
        return TextValidationUtils.normalizeAlphaNumeric(identifyCard, "identifyCard", 50);
    }

    public String normalizeNullableOrganizationCode(String organizationCode) {
        if (organizationCode == null || organizationCode.isBlank()) {
            return null;
        }
        return TextValidationUtils.normalizeCode(organizationCode, "organizationCode", 50);
    }

    public String normalizeNullableOrganizationName(String organizationName) {
        return TextValidationUtils.normalizeNullableText(organizationName, "organizationName", 150);
    }

    public VietnamAddress validateStructuredAddress(VietnamAddress address) {
        if (address == null) {
            return null;
        }
        if (vietnamAddressPolicy == null) {
            address.validateStructure();
            address.normalize();
            return address;
        }
        vietnamAddressPolicy.validateAndBuildDisplay(address);
        return address;
    }

    public void ensurePatchHasAtLeastOneField(
            String fullName,
            String phoneNumber,
            LocalDate dateOfBirth,
            String gender,
            VietnamAddress structuredAddress,
            String identifyCard
    ) {
        ensurePatchHasAtLeastOneField(fullName, phoneNumber, dateOfBirth, gender, structuredAddress, identifyCard,
                null, null, null);
    }

    public void ensurePatchHasAtLeastOneField(
            String fullName,
            String phoneNumber,
            LocalDate dateOfBirth,
            String gender,
            VietnamAddress structuredAddress,
            String identifyCard,
            String organizationCode,
            String organizationName,
            VietnamAddress organizationAddress
    ) {
        if (fullName == null
                && phoneNumber == null
                && dateOfBirth == null
                && gender == null
                && structuredAddress == null
                && identifyCard == null
                && organizationCode == null
                && organizationName == null
                && organizationAddress == null) {
            throw new BadRequestException("At least one profile field must be provided");
        }
    }

    public void validateRequiredProfileFields(UserProfile profile) {
        profile.setFullName(TextValidationUtils.normalizeRequiredText(profile.getFullName(), "fullName", 150));
        String phoneNumber = TextValidationUtils.normalizePhoneNumber(profile.getPhoneNumber(), "phoneNumber", 20);
        if (phoneNumber == null) {
            throw new BadRequestException("phoneNumber must not be blank");
        }
        profile.setPhoneNumber(phoneNumber);
    }

    public void ensureUniqueForComplete(boolean phoneNumberExists, boolean identifyCardExists) {
        if (phoneNumberExists) {
            throw new ConflictException("Số điện thoại đã được sử dụng.", "PROFILE_PHONE_EXISTS", "phoneNumber");
        }
        if (identifyCardExists) {
            throw new ConflictException("Số CMND/CCCD đã được sử dụng.", "PROFILE_IDENTIFY_CARD_EXISTS", "identifyCard");
        }
    }

    public void ensureUniqueForUpdate(boolean phoneNumberExists, boolean identifyCardExists) {
        if (phoneNumberExists) {
            throw new ConflictException("Số điện thoại đã được sử dụng.", "PROFILE_PHONE_EXISTS", "phoneNumber");
        }
        if (identifyCardExists) {
            throw new ConflictException("Số CMND/CCCD đã được sử dụng.", "PROFILE_IDENTIFY_CARD_EXISTS", "identifyCard");
        }
    }

    /** Customer profile submission, edits and approval share the same completeness rule. */
    public void validateRequiredCustomerProfileFields(UserProfile profile) {
        if (profile == null) throw missingCustomerField("Không tìm thấy hồ sơ khách hàng.", "fullName");
        if (profile.getFullName() == null || profile.getFullName().isBlank()) {
            throw missingCustomerField("Vui lòng nhập họ và tên.", "fullName");
        }
        if (profile.getPhoneNumber() == null || profile.getPhoneNumber().isBlank()) {
            throw missingCustomerField("Vui lòng nhập số điện thoại.", "phoneNumber");
        }
        validateRequiredProfileFields(profile);
        if (profile.getDateOfBirth() == null) throw missingCustomerField("Vui lòng nhập ngày sinh.", "dateOfBirth");
        if (profile.getGender() == null || profile.getGender().isBlank()) {
            throw missingCustomerField("Vui lòng chọn giới tính.", "gender");
        }
        if (profile.getIdentifyCard() == null || profile.getIdentifyCard().isBlank()) {
            throw missingCustomerField("Vui lòng nhập CMND/CCCD.", "identifyCard");
        }
        VietnamAddress address = profile.getStructuredAddress();
        if (address == null || address.getProvinceCode() == null || address.getProvinceCode().isBlank()
                || address.getWardCode() == null || address.getWardCode().isBlank()
                || address.getAddressDetail() == null || address.getAddressDetail().isBlank()) {
            throw missingCustomerField("Vui lòng bổ sung đầy đủ địa chỉ liên hệ.", "structuredAddress");
        }
    }

    private BadRequestException missingCustomerField(String message, String field) {
        return new BadRequestException(message, "CUSTOMER_PROFILE_INCOMPLETE", field);
    }
}
