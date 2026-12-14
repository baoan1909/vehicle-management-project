package com.ban.vehicle_management.application.iam.organizationprofile.mapper;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface OrganizationProfileTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "approvalRequestId", source = "source0.approvalRequestId")
    @org.mapstruct.Mapping(target = "organizationId", source = "source0.targetId")
    @org.mapstruct.Mapping(target = "organizationCode", source = "value1")
    @org.mapstruct.Mapping(target = "organizationName", source = "value2")
    @org.mapstruct.Mapping(target = "addressDetail", source = "value3")
    @org.mapstruct.Mapping(target = "provinceCode", source = "value4")
    @org.mapstruct.Mapping(target = "districtCode", source = "value5")
    @org.mapstruct.Mapping(target = "wardCode", source = "value6")
    @org.mapstruct.Mapping(target = "addressDisplay", source = "value7")
    @org.mapstruct.Mapping(target = "status", source = "source0.status")
    @org.mapstruct.Mapping(target = "submittedAt", source = "source0.createdAt")
    @org.mapstruct.Mapping(target = "note", source = "source0.note")
    @org.mapstruct.Mapping(target = "currentOrganizationName", expression = "java(null)")
    @org.mapstruct.Mapping(target = "currentAddressDisplay", expression = "java(null)")
    com.ban.vehicle_management.application.iam.organizationprofile.model.result.OrganizationProfileUpdateRequestResult mapOrganizationProfileUpdateRequestResultTransfer1(com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest source0, java.lang.String value1, java.lang.String value2, java.lang.String value3, java.lang.String value4, java.lang.String value5, java.lang.String value6, java.lang.String value7);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "approvalRequestId", source = "source0.approvalRequestId")
    @org.mapstruct.Mapping(target = "organizationId", source = "source0.organizationId")
    @org.mapstruct.Mapping(target = "organizationCode", source = "source0.organizationCode")
    @org.mapstruct.Mapping(target = "organizationName", source = "source0.organizationName")
    @org.mapstruct.Mapping(target = "addressDetail", source = "source0.addressDetail")
    @org.mapstruct.Mapping(target = "provinceCode", source = "source0.provinceCode")
    @org.mapstruct.Mapping(target = "districtCode", source = "source0.districtCode")
    @org.mapstruct.Mapping(target = "wardCode", source = "source0.wardCode")
    @org.mapstruct.Mapping(target = "addressDisplay", source = "source0.addressDisplay")
    @org.mapstruct.Mapping(target = "status", source = "source0.status")
    @org.mapstruct.Mapping(target = "submittedAt", source = "source0.submittedAt")
    @org.mapstruct.Mapping(target = "note", source = "source0.note")
    @org.mapstruct.Mapping(target = "currentOrganizationName", source = "source1.name")
    @org.mapstruct.Mapping(target = "currentAddressDisplay", source = "source1.addressDisplay")
    com.ban.vehicle_management.application.iam.organizationprofile.model.result.OrganizationProfileUpdateRequestResult mapOrganizationProfileUpdateRequestResultTransfer2(com.ban.vehicle_management.application.iam.organizationprofile.model.result.OrganizationProfileUpdateRequestResult source0, com.ban.vehicle_management.domain.iam.organization.model.Organization source1);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "name", source = "source0.name")
    @org.mapstruct.Mapping(target = "structuredAddress", source = "source0.structuredAddress")
    void applyOrganizationTransfer3(com.ban.vehicle_management.application.iam.organizationprofile.model.command.RequestOrganizationProfileUpdateCommand source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.iam.organization.model.Organization target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "name", source = "value0")
    @org.mapstruct.Mapping(target = "structuredAddress", source = "value1")
    void applyOrganizationTransfer4(java.lang.String value0, com.ban.vehicle_management.domain.shared.address.VietnamAddress value1, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.iam.organization.model.Organization target);
}
