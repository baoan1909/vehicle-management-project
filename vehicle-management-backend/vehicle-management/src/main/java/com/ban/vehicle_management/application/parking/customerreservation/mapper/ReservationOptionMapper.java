package com.ban.vehicle_management.application.parking.customerreservation.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ReservationOptionMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "parkingSpaceId", source = "source0.parkingSpaceId")
    @Mapping(target = "code", source = "source0.code")
    com.ban.vehicle_management.application.parking.customerreservation.model.ReservationOption.SpaceOption toSpaceOption(com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace source0);
}
