package com.ban.vehicle_management.infrastructure.mapper.parking;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ParkingReadModelMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "parkingLotId", source = "source0.parkingLotId")
    @Mapping(target = "name", source = "source0.name")
    @Mapping(target = "addressDisplay", source = "source0.addressDisplay")
    @Mapping(target = "latitude", source = "source0.latitude")
    @Mapping(target = "longitude", source = "source0.longitude")
    @Mapping(target = "status", source = "source0.status")
    @Mapping(target = "distanceMeters", source = "source0.distanceMeters")
    com.ban.vehicle_management.application.parking.parkinglot.model.result.NearbyParkingLotResult toNearbyParkingLotResult(com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.NearbyParkingLotProjection source0);
}
