package com.ban.vehicle_management.application.parking.customerreservation.mapper;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface CustomerReservationTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "parkingLotId", source = "source0.parkingLotId")
    @org.mapstruct.Mapping(target = "latitude", source = "value1")
    @org.mapstruct.Mapping(target = "longitude", source = "value2")
    @org.mapstruct.Mapping(target = "licensePlate", source = "source0.licensePlate")
    @org.mapstruct.Mapping(target = "prepaidAmount", source = "source0.prepaidAmount")
    @org.mapstruct.Mapping(target = "paidAt", source = "source0.paidAt")
    @org.mapstruct.Mapping(target = "checkInDeadline", source = "source0.checkInDeadline")
    @org.mapstruct.Mapping(target = "parkingLotName", source = "value3")
    @org.mapstruct.Mapping(target = "parkingLevelName", source = "value4")
    @org.mapstruct.Mapping(target = "zoneName", source = "value5")
    @org.mapstruct.Mapping(target = "parkingSpaceCode", source = "value6")
    com.ban.vehicle_management.application.parking.customerreservation.model.ParkingPlateLookupResult.Reservation mapReservationTransfer1(com.ban.vehicle_management.domain.parking.customerreservation.model.CustomerReservation source0, java.math.BigDecimal value1, java.math.BigDecimal value2, java.lang.String value3, java.lang.String value4, java.lang.String value5, java.lang.String value6);
}
