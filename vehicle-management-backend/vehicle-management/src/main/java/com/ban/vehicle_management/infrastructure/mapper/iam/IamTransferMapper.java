package com.ban.vehicle_management.infrastructure.mapper.iam;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface IamTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "accountId", source = "source0.accountId")
    @org.mapstruct.Mapping(target = "username", source = "source0.username")
    @org.mapstruct.Mapping(target = "email", source = "source0.email")
    @org.mapstruct.Mapping(target = "keycloakUserId", source = "source0.keycloakUserId")
    @org.mapstruct.Mapping(target = "roleCode", source = "value1")
    @org.mapstruct.Mapping(target = "userProfileId", source = "value2")
    @org.mapstruct.Mapping(target = "fullName", source = "value3")
    @org.mapstruct.Mapping(target = "dateOfBirth", source = "value4")
    @org.mapstruct.Mapping(target = "gender", source = "value5")
    @org.mapstruct.Mapping(target = "phoneNumber", source = "value6")
    @org.mapstruct.Mapping(target = "addressDetail", source = "value7")
    @org.mapstruct.Mapping(target = "provinceCode", source = "value8")
    @org.mapstruct.Mapping(target = "wardCode", source = "value9")
    @org.mapstruct.Mapping(target = "districtCode", source = "value10")
    @org.mapstruct.Mapping(target = "addressDisplay", source = "value11")
    @org.mapstruct.Mapping(target = "identifyCard", source = "value12")
    @org.mapstruct.Mapping(target = "avatarUrl", expression = "java(null)")
    @org.mapstruct.Mapping(target = "userProfileStatus", source = "value13")
    @org.mapstruct.Mapping(target = "employeeId", source = "value14")
    @org.mapstruct.Mapping(target = "employeeCode", source = "value15")
    @org.mapstruct.Mapping(target = "jobTitle", source = "value16")
    @org.mapstruct.Mapping(target = "employeeHiredAt", source = "value17")
    @org.mapstruct.Mapping(target = "employeeStatus", source = "value18")
    @org.mapstruct.Mapping(target = "customerId", source = "value19")
    @org.mapstruct.Mapping(target = "customerCode", source = "value20")
    @org.mapstruct.Mapping(target = "customerType", source = "value21")
    @org.mapstruct.Mapping(target = "customerStatus", source = "value22")
    @org.mapstruct.Mapping(target = "customerApprovalStatus", source = "value23")
    @org.mapstruct.Mapping(target = "accountStatus", source = "source0.status")
    @org.mapstruct.Mapping(target = "permissionCodes", source = "value24")
    @org.mapstruct.Mapping(target = "partnerApprovalRequestId", source = "value25")
    @org.mapstruct.Mapping(target = "partnerApprovalStatus", source = "value26")
    @org.mapstruct.Mapping(target = "partnerReviewNote", source = "value27")
    @org.mapstruct.Mapping(target = "organizationCode", source = "value28")
    @org.mapstruct.Mapping(target = "organizationName", source = "value29")
    @org.mapstruct.Mapping(target = "organizationAddressDetail", source = "value30")
    @org.mapstruct.Mapping(target = "organizationProvinceCode", source = "value31")
    @org.mapstruct.Mapping(target = "organizationWardCode", source = "value32")
    @org.mapstruct.Mapping(target = "organizationDistrictCode", source = "value33")
    @org.mapstruct.Mapping(target = "organizationAddressDisplay", source = "value34")
    @org.mapstruct.Mapping(target = "organizationId", source = "value35")
    @org.mapstruct.Mapping(target = "organizationStatus", source = "value36")
    com.ban.vehicle_management.domain.iam.account.model.AccountProfileState mapAccountProfileStateTransfer1(com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.AccountEntity source0, java.lang.String value1, java.util.UUID value2, java.lang.String value3, java.time.LocalDate value4, java.lang.String value5, java.lang.String value6, java.lang.String value7, java.lang.String value8, java.lang.String value9, java.lang.String value10, java.lang.String value11, java.lang.String value12, com.ban.vehicle_management.shared.enumeration.people.UserProfileStatus value13, java.util.UUID value14, java.lang.String value15, java.lang.String value16, java.time.LocalDate value17, com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus value18, java.util.UUID value19, java.lang.String value20, com.ban.vehicle_management.shared.enumeration.people.CustomerType value21, com.ban.vehicle_management.shared.enumeration.people.CustomerStatus value22, com.ban.vehicle_management.shared.enumeration.people.CustomerApprovalStatus value23, java.util.List<java.lang.String> value24, java.util.UUID value25, java.lang.String value26, java.lang.String value27, java.lang.String value28, java.lang.String value29, java.lang.String value30, java.lang.String value31, java.lang.String value32, java.lang.String value33, java.lang.String value34, java.util.UUID value35, java.lang.String value36);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "userProfileId", source = "source0.userProfileId")
    void applyAccountEntityTransfer2(com.ban.vehicle_management.domain.people.userprofile.model.UserProfile source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.AccountEntity target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "userProfileId", source = "source0.userProfileId")
    @org.mapstruct.Mapping(target = "status", source = "value1")
    void applyAccountEntityTransfer3(com.ban.vehicle_management.domain.people.userprofile.model.UserProfile source0, com.ban.vehicle_management.shared.enumeration.iam.AccountStatus value1, @org.mapstruct.MappingTarget com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.AccountEntity target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "userProfileId", source = "source0.userProfileId")
    void applyAccountEntityTransfer4(com.ban.vehicle_management.domain.people.userprofile.model.UserProfile source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.AccountEntity target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "fullName", source = "source0.fullName")
    @org.mapstruct.Mapping(target = "phoneNumber", source = "source0.phoneNumber")
    @org.mapstruct.Mapping(target = "dateOfBirth", source = "source0.dateOfBirth")
    @org.mapstruct.Mapping(target = "gender", source = "source0.gender")
    @org.mapstruct.Mapping(target = "addressDetail", source = "source0.addressDetail")
    @org.mapstruct.Mapping(target = "provinceCode", source = "source0.provinceCode")
    @org.mapstruct.Mapping(target = "wardCode", source = "source0.wardCode")
    @org.mapstruct.Mapping(target = "districtCode", source = "source0.districtCode")
    @org.mapstruct.Mapping(target = "addressDisplay", source = "source0.addressDisplay")
    @org.mapstruct.Mapping(target = "identifyCard", source = "source0.identifyCard")
    @org.mapstruct.Mapping(target = "status", source = "source0.status")
    void applyUserProfileEntityTransfer5(com.ban.vehicle_management.domain.people.userprofile.model.UserProfile source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.infrastructure.persistence.database.entity.people.UserProfileEntity target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "username", source = "source0.username")
    @org.mapstruct.Mapping(target = "email", source = "source0.email")
    void applyAccountTransfer6(com.ban.vehicle_management.application.iam.account.model.command.RegisterAccountCommand source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.iam.account.model.Account target);
}
