package com.ban.vehicle_management.infrastructure.mapper.people;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PeopleReadModelMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "customerId", source = "source0.customerId")
    @Mapping(target = "parkingLotId", source = "source0.parkingLotId")
    com.ban.vehicle_management.infrastructure.persistence.database.entity.people.CustomerFavoriteParkingLotId toCustomerFavoriteParkingLotId(com.ban.vehicle_management.domain.people.customerfavoriteparkinglot.model.CustomerFavoriteParkingLot source0);
}
