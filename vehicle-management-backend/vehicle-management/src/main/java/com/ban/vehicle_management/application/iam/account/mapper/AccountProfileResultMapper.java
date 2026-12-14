package com.ban.vehicle_management.application.iam.account.mapper;

import com.ban.vehicle_management.application.iam.account.model.command.UpdateAccountProfileCommand;
import com.ban.vehicle_management.application.iam.account.model.result.AccountProfileStatusResult;
import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.domain.iam.account.model.AccountProfileState;
import com.ban.vehicle_management.domain.people.customer.model.Customer;
import com.ban.vehicle_management.domain.people.employee.model.Employee;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.shared.enumeration.iam.AdminProvisionableAccountRoleCode;
import com.ban.vehicle_management.shared.enumeration.people.UserProfileStatus;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.UUID;

@Mapper(componentModel = "spring")
public interface AccountProfileResultMapper {

    @Mapping(target = "account", source = "state")
    @Mapping(target = "profile", source = "state")
    @Mapping(target = "employee", expression = "java(toEmployeeInfoResult(state))")
    @Mapping(target = "customer", expression = "java(toCustomerInfoResult(state))")
    @Mapping(target = "partnerApplication", expression = "java(toPartnerApplicationInfoResult(state))")
    @Mapping(target = "organization", expression = "java(toOrganizationInfoResult(state))")
    AccountProfileStatusResult toStatusResult(AccountProfileState state, boolean onboardingRequired);

    @Mapping(target = "onboardingRequired", constant = "false")
    @Mapping(target = "account", source = "updatedAccount")
    @Mapping(target = "profile", expression = "java(toProfileInfoResult(userProfile, userProfileId))")
    @Mapping(target = "employee", expression = "java(toEmployeeInfoResult(employee, employeeId))")
    @Mapping(target = "customer", expression = "java(toCustomerInfoResult(customer, customerId))")
    @Mapping(target = "partnerApplication", ignore = true)
    @Mapping(target = "organization", ignore = true)
    AccountProfileStatusResult toStatusResult(
            Account updatedAccount,
            UserProfile userProfile,
            Employee employee,
            Customer customer,
            UUID userProfileId,
            UUID employeeId,
            UUID customerId
    );

    @Mapping(target = "userProfileId", source = "state.userProfileId")
    @Mapping(target = "fullName", expression = "java(firstNonNull(command.fullName(), state.fullName()))")
    @Mapping(target = "phoneNumber", expression = "java(firstNonNull(command.phoneNumber(), state.phoneNumber()))")
    @Mapping(target = "dateOfBirth", expression = "java(command.dateOfBirth() != null ? command.dateOfBirth() : state.dateOfBirth())")
    @Mapping(target = "gender", expression = "java(firstNonNull(command.gender(), state.gender()))")
    @Mapping(target = "addressDetail", source = "state.addressDetail")
    @Mapping(target = "provinceCode", source = "state.provinceCode")
    @Mapping(target = "wardCode", source = "state.wardCode")
    @Mapping(target = "districtCode", source = "state.districtCode")
    @Mapping(target = "addressDisplay", source = "state.addressDisplay")
    @Mapping(target = "structuredAddress", source = "command.structuredAddress",
            conditionExpression = "java(command != null && command.structuredAddress() != null)",
            dependsOn = {"addressDetail", "provinceCode", "wardCode", "districtCode", "addressDisplay"})
    @Mapping(target = "identifyCard", expression = "java(firstNonNull(command.identifyCard(), state.identifyCard()))")
    @Mapping(target = "avatarUrl", source = "state.avatarUrl")
    @Mapping(target = "status", expression = "java(resolveUserProfileStatus(state.userProfileStatus()))")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    UserProfile mergeProfile(AccountProfileState state, UpdateAccountProfileCommand command);

    default <T> T firstNonNull(T preferred, T fallback) {
        return preferred != null ? preferred : fallback;
    }

    default AccountProfileStatusResult.AccountInfoResult toAccountInfoResult(AccountProfileState state) {
        if (state == null) {
            return null;
        }

        return mapAccountInfoResultTransfer3(java.util.Objects.requireNonNull(state), enumName(state.accountStatus()));
    }

    @Mapping(target = "userProfileStatus", source = "userProfileStatus")
    AccountProfileStatusResult.ProfileInfoResult toProfileInfoResult(AccountProfileState state);

    @Mapping(target = "accountStatus", source = "status")
    @Mapping(target = "roleCode", ignore = true)
    @Mapping(target = "permissionCodes", ignore = true)
    @Mapping(target = "emailVerified", ignore = true)
    AccountProfileStatusResult.AccountInfoResult toAccountInfoResult(Account account);

    @Mapping(target = "userProfileId", source = "userProfileId")
    @Mapping(target = "fullName", source = "userProfile.fullName")
    @Mapping(target = "dateOfBirth", source = "userProfile.dateOfBirth")
    @Mapping(target = "gender", source = "userProfile.gender")
    @Mapping(target = "phoneNumber", source = "userProfile.phoneNumber")
    @Mapping(target = "addressDetail", source = "userProfile.addressDetail")
    @Mapping(target = "provinceCode", source = "userProfile.provinceCode")
    @Mapping(target = "wardCode", source = "userProfile.wardCode")
    @Mapping(target = "districtCode", source = "userProfile.districtCode")
    @Mapping(target = "addressDisplay", source = "userProfile.addressDisplay")
    @Mapping(target = "identifyCard", source = "userProfile.identifyCard")
    @Mapping(target = "avatarUrl", source = "userProfile.avatarUrl")
    @Mapping(target = "userProfileStatus", source = "userProfile.status")
    AccountProfileStatusResult.ProfileInfoResult toProfileInfoResult(UserProfile userProfile, UUID userProfileId);

    default UserProfileStatus resolveUserProfileStatus(UserProfileStatus userProfileStatus) {
        return userProfileStatus != null ? userProfileStatus : UserProfileStatus.ACTIVE;
    }

    default AccountProfileStatusResult.EmployeeInfoResult toEmployeeInfoResult(AccountProfileState state) {
        if (state == null || !shouldExposeEmployee(state)) {
            return null;
        }
        return mapEmployeeInfoResultTransfer4(java.util.Objects.requireNonNull(state), enumName(state.employeeStatus()));
    }

    default AccountProfileStatusResult.CustomerInfoResult toCustomerInfoResult(AccountProfileState state) {
        if (state == null || !shouldExposeCustomer(state)) {
            return null;
        }
        return mapCustomerInfoResultTransfer5(java.util.Objects.requireNonNull(state), enumName(state.customerType()), enumName(state.customerStatus()), enumName(state.customerApprovalStatus()));
    }

    default AccountProfileStatusResult.PartnerApplicationInfoResult toPartnerApplicationInfoResult(AccountProfileState state) {
        if (state == null || state.partnerApprovalRequestId() == null) {
            return null;
        }
        return mapPartnerApplicationInfoResultTransfer1(java.util.Objects.requireNonNull(state));
    }

    default AccountProfileStatusResult.OrganizationInfoResult toOrganizationInfoResult(AccountProfileState state) {
        if (state == null || state.organizationCode() == null) {
            return null;
        }
        return mapOrganizationInfoResultTransfer2(java.util.Objects.requireNonNull(state));
    }

    default AccountProfileStatusResult.EmployeeInfoResult toEmployeeInfoResult(Employee employee, UUID employeeId) {
        if (employee == null && employeeId == null) {
            return null;
        }
        return new AccountProfileStatusResult.EmployeeInfoResult(
                employeeId,
                employee == null ? null : employee.getEmployeeCode(),
                employee == null ? null : employee.getJobTitle(),
                employee == null ? null : employee.getHiredAt(),
                employee == null ? null : enumName(employee.getStatus())
        );
    }

    default AccountProfileStatusResult.CustomerInfoResult toCustomerInfoResult(Customer customer, UUID customerId) {
        if (customer == null && customerId == null) {
            return null;
        }
        return new AccountProfileStatusResult.CustomerInfoResult(
                customerId,
                customer == null ? null : customer.getCustomerCode(),
                customer == null ? null : enumName(customer.getCustomerType()),
                customer == null ? null : enumName(customer.getStatus()),
                customer == null ? null : enumName(customer.getApprovalStatus())
        );
    }

    default boolean shouldExposeEmployee(AccountProfileState state) {
        if (hasEmployeeData(state)) {
            return true;
        }
        AdminProvisionableAccountRoleCode roleCode = resolveRole(state.roleCode());
        return AdminProvisionableAccountRoleCode.EMPLOYEE.equals(roleCode)
                || AdminProvisionableAccountRoleCode.PARKING_MANAGER.equals(roleCode);
    }

    default boolean shouldExposeCustomer(AccountProfileState state) {
        if (hasCustomerData(state)) {
            return true;
        }
        return AdminProvisionableAccountRoleCode.CUSTOMER.equals(resolveRole(state.roleCode()));
    }

    default boolean hasEmployeeData(AccountProfileState state) {
        return state.employeeId() != null
                || state.employeeCode() != null
                || state.jobTitle() != null
                || state.employeeHiredAt() != null
                || state.employeeStatus() != null;
    }

    default boolean hasCustomerData(AccountProfileState state) {
        return state.customerId() != null
                || state.customerCode() != null
                || state.customerType() != null
                || state.customerStatus() != null
                || state.customerApprovalStatus() != null;
    }

    default AdminProvisionableAccountRoleCode resolveRole(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            return null;
        }
        try {
            return AdminProvisionableAccountRoleCode.valueOf(roleCode);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    default String enumName(Enum<?> value) {
        return value == null ? null : value.name();
    }

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "approvalRequestId", source = "source0.partnerApprovalRequestId")
    @org.mapstruct.Mapping(target = "approvalStatus", source = "source0.partnerApprovalStatus")
    @org.mapstruct.Mapping(target = "reviewNote", source = "source0.partnerReviewNote")
    com.ban.vehicle_management.application.iam.account.model.result.AccountProfileStatusResult.PartnerApplicationInfoResult mapPartnerApplicationInfoResultTransfer1(com.ban.vehicle_management.domain.iam.account.model.AccountProfileState source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "organizationId", source = "source0.organizationId")
    @org.mapstruct.Mapping(target = "organizationCode", source = "source0.organizationCode")
    @org.mapstruct.Mapping(target = "organizationName", source = "source0.organizationName")
    @org.mapstruct.Mapping(target = "addressDetail", source = "source0.organizationAddressDetail")
    @org.mapstruct.Mapping(target = "provinceCode", source = "source0.organizationProvinceCode")
    @org.mapstruct.Mapping(target = "wardCode", source = "source0.organizationWardCode")
    @org.mapstruct.Mapping(target = "districtCode", source = "source0.organizationDistrictCode")
    @org.mapstruct.Mapping(target = "addressDisplay", source = "source0.organizationAddressDisplay")
    @org.mapstruct.Mapping(target = "organizationStatus", source = "source0.organizationStatus")
    com.ban.vehicle_management.application.iam.account.model.result.AccountProfileStatusResult.OrganizationInfoResult mapOrganizationInfoResultTransfer2(com.ban.vehicle_management.domain.iam.account.model.AccountProfileState source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "accountId", source = "source0.accountId")
    @org.mapstruct.Mapping(target = "accountStatus", source = "value1")
    @org.mapstruct.Mapping(target = "username", source = "source0.username")
    @org.mapstruct.Mapping(target = "email", source = "source0.email")
    @org.mapstruct.Mapping(target = "keycloakUserId", source = "source0.keycloakUserId")
    @org.mapstruct.Mapping(target = "roleCode", source = "source0.roleCode")
    @org.mapstruct.Mapping(target = "permissionCodes", source = "source0.permissionCodes")
    @org.mapstruct.Mapping(target = "emailVerified", expression = "java(null)")
    com.ban.vehicle_management.application.iam.account.model.result.AccountProfileStatusResult.AccountInfoResult mapAccountInfoResultTransfer3(com.ban.vehicle_management.domain.iam.account.model.AccountProfileState source0, java.lang.String value1);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "employeeId", source = "source0.employeeId")
    @org.mapstruct.Mapping(target = "employeeCode", source = "source0.employeeCode")
    @org.mapstruct.Mapping(target = "jobTitle", source = "source0.jobTitle")
    @org.mapstruct.Mapping(target = "hiredAt", source = "source0.employeeHiredAt")
    @org.mapstruct.Mapping(target = "employeeStatus", source = "value1")
    com.ban.vehicle_management.application.iam.account.model.result.AccountProfileStatusResult.EmployeeInfoResult mapEmployeeInfoResultTransfer4(com.ban.vehicle_management.domain.iam.account.model.AccountProfileState source0, java.lang.String value1);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "customerId", source = "source0.customerId")
    @org.mapstruct.Mapping(target = "customerCode", source = "source0.customerCode")
    @org.mapstruct.Mapping(target = "customerType", source = "value1")
    @org.mapstruct.Mapping(target = "customerStatus", source = "value2")
    @org.mapstruct.Mapping(target = "customerApprovalStatus", source = "value3")
    com.ban.vehicle_management.application.iam.account.model.result.AccountProfileStatusResult.CustomerInfoResult mapCustomerInfoResultTransfer5(com.ban.vehicle_management.domain.iam.account.model.AccountProfileState source0, java.lang.String value1, java.lang.String value2, java.lang.String value3);
}
