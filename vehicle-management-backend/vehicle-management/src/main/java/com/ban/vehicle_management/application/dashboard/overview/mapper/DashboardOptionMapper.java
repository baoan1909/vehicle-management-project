package com.ban.vehicle_management.application.dashboard.overview.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DashboardOptionMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "organizationId", source = "source0.organizationId")
    @Mapping(target = "name", source = "source0.name")
    com.ban.vehicle_management.entrypoint.dto.dashboard.response.DashboardOrganizationOptionResponse toDashboardOrganizationOptionResponse(com.ban.vehicle_management.domain.iam.organization.model.Organization source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "parkingLotId", source = "source0.parkingLotId")
    @Mapping(target = "organizationId", source = "source0.organizationId")
    @Mapping(target = "name", source = "source0.name")
    com.ban.vehicle_management.entrypoint.dto.dashboard.response.DashboardParkingLotOptionResponse toDashboardParkingLotOptionResponse(com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot source0);
}
