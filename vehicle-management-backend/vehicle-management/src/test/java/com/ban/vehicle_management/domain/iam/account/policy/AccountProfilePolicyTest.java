package com.ban.vehicle_management.domain.iam.account.policy;

import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountProfilePolicyTest {

    private final AccountProfilePolicy policy = new AccountProfilePolicy();

    @ParameterizedTest
    @ValueSource(strings = {"fullName", "phoneNumber", "dateOfBirth", "gender", "identifyCard", "provinceCode", "wardCode", "addressDetail"})
    void customerProfileRequiresAllPersonalFieldsButNotAnAvatar(String field) {
        UserProfile profile = completeCustomerProfile();
        switch (field) {
            case "fullName" -> profile.setFullName(" ");
            case "phoneNumber" -> profile.setPhoneNumber(null);
            case "dateOfBirth" -> profile.setDateOfBirth(null);
            case "gender" -> profile.setGender(" ");
            case "identifyCard" -> profile.setIdentifyCard(null);
            case "provinceCode" -> profile.setProvinceCode(null);
            case "wardCode" -> profile.setWardCode(null);
            case "addressDetail" -> profile.setAddressDetail(" ");
            default -> throw new IllegalArgumentException(field);
        }
        BadRequestException error = assertThrows(BadRequestException.class,
                () -> policy.validateRequiredCustomerProfileFields(profile));
        assertEquals("CUSTOMER_PROFILE_INCOMPLETE", error.code());
        assertEquals(java.util.Set.of("provinceCode", "wardCode", "addressDetail").contains(field) ? "structuredAddress" : field, error.field());
    }

    @Test
    void completeCustomerProfileDoesNotRequireAnAvatar() {
        policy.validateRequiredCustomerProfileFields(completeCustomerProfile());
    }

    private UserProfile completeCustomerProfile() {
        UserProfile profile = new UserProfile();
        profile.setFullName("Nguyen Van A"); profile.setPhoneNumber("0901234567");
        profile.setDateOfBirth(java.time.LocalDate.of(1995, 1, 1)); profile.setGender("Nam");
        profile.setIdentifyCard("079095000123"); profile.setProvinceCode("79");
        profile.setWardCode("26734"); profile.setAddressDetail("12 Duong A");
        return profile;
    }

    @Test
    void shouldNormalizeProfileFields() {
        assertEquals("Nguyen Bao An", policy.normalizeNullableFullName("  Nguyen Bao An  "));
        assertEquals("+84901234567", policy.normalizeNullablePhoneNumber(" +84901234567 "));
        assertEquals("MALE", policy.normalizeNullableGender("  MALE "));
        assertEquals("079203001234", policy.normalizeNullableIdentifyCard(" 079203001234 "));
    }

    @Test
    void shouldRejectEmptyPatch() {
        assertThrows(
                BadRequestException.class,
                () -> policy.ensurePatchHasAtLeastOneField(null, null, null, null, null, null)
        );
    }

    @Test
    void shouldNormalizeRequiredCompleteFields() {
        assertEquals("Nguyen Bao An", policy.normalizeRequiredFullName("  Nguyen Bao An  "));
        assertEquals("+84901234567", policy.normalizeRequiredPhoneNumber(" +84901234567 "));
        assertNull(policy.normalizeNullableIdentifyCard(null));
    }

    @Test
    void shouldRejectMissingRequiredPhone() {
        UserProfile userProfile = new UserProfile();
        userProfile.setFullName("Nguyen Bao An");
        userProfile.setPhoneNumber(" ");

        assertThrows(BadRequestException.class, () -> policy.validateRequiredProfileFields(userProfile));
    }
}
