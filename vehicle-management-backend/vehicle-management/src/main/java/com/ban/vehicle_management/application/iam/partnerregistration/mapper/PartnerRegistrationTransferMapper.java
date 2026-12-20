package com.ban.vehicle_management.application.iam.partnerregistration.mapper;

import com.ban.vehicle_management.application.iam.partnerregistration.model.result.PartnerRegistrationResult;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import org.mapstruct.Mapping;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface PartnerRegistrationTransferMapper {
    @Mapping(target = "submittedAt", source = "approval.createdAt")
    PartnerRegistrationResult toPartnerRegistrationResult(
            ApprovalRequest approval,
            String organizationCode,
            String organizationName,
            String organizationAddressDisplay,
            String applicantFullName,
            String applicantPhoneNumber,
            String applicantEmail,
            Long reviewRevision);


    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "fullName", source = "value0")
    @org.mapstruct.Mapping(target = "phoneNumber", source = "value1")
    void applyUserProfileTransfer1(java.lang.String value0, java.lang.String value1, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.people.userprofile.model.UserProfile target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "code", source = "value0")
    @org.mapstruct.Mapping(target = "name", source = "value1")
    void applyOrganizationTransfer2(java.lang.String value0, java.lang.String value1, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.iam.organization.model.Organization target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "structuredAddress", source = "value0")
    void applyOrganizationTransfer3(com.ban.vehicle_management.domain.shared.address.VietnamAddress value0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.iam.organization.model.Organization target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "code", source = "value0")
    @org.mapstruct.Mapping(target = "name", source = "value1")
    @org.mapstruct.Mapping(target = "structuredAddress", source = "value2")
    void applyOrganizationTransfer4(java.lang.String value0, java.lang.String value1, com.ban.vehicle_management.domain.shared.address.VietnamAddress value2, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.iam.organization.model.Organization target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "structuredAddress", source = "source0.structuredAddress")
    void applyOrganizationAddressTransfer5(com.ban.vehicle_management.domain.iam.organization.model.Organization source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.iam.organization.model.Organization.OrganizationAddress target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "fullName", source = "source0.fullName")
    @org.mapstruct.Mapping(target = "dateOfBirth", source = "source0.dateOfBirth")
    @org.mapstruct.Mapping(target = "gender", source = "source0.gender")
    @org.mapstruct.Mapping(target = "phoneNumber", source = "source0.phoneNumber")
    @org.mapstruct.Mapping(target = "identifyCard", source = "source0.identifyCard")
    void applyUserProfileTransfer6(com.ban.vehicle_management.application.iam.partnerregistration.model.command.CompletePartnerProfileCommand source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.people.userprofile.model.UserProfile target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "structuredAddress", source = "source0.personalAddress")
    void applyUserProfileTransfer7(com.ban.vehicle_management.application.iam.partnerregistration.model.command.CompletePartnerProfileCommand source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.people.userprofile.model.UserProfile target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "code", source = "source0.organizationCode")
    @org.mapstruct.Mapping(target = "name", source = "source0.organizationName")
    @org.mapstruct.Mapping(target = "structuredAddress", source = "source0.organizationAddress")
    void applyOrganizationTransfer8(com.ban.vehicle_management.application.iam.partnerregistration.model.command.CompletePartnerProfileCommand source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.iam.organization.model.Organization target);
}
