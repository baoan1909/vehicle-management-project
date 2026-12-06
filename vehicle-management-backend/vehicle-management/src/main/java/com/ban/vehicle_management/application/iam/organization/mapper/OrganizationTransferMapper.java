package com.ban.vehicle_management.application.iam.organization.mapper;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface OrganizationTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "unrestricted", source = "value0")
    @org.mapstruct.Mapping(target = "organizationIds", source = "source0.activeOrganizationIds")
    @org.mapstruct.Mapping(target = "parkingLotIds", source = "value2")
    com.ban.vehicle_management.application.iam.organization.model.result.ParkingLotAccessScope mapParkingLotAccessScopeTransfer1(boolean value0, com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess source0, java.util.Set<java.util.UUID> value2);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "unrestricted", source = "value0")
    @org.mapstruct.Mapping(target = "organizationIds", source = "value1")
    @org.mapstruct.Mapping(target = "parkingLotIds", source = "source0.assignedParkingLotIds")
    com.ban.vehicle_management.application.iam.organization.model.result.ParkingLotAccessScope mapParkingLotAccessScopeTransfer2(boolean value0, java.util.Set<java.util.UUID> value1, com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess source0);
}
