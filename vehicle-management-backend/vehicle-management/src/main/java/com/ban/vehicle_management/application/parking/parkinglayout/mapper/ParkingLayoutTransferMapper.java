package com.ban.vehicle_management.application.parking.parkinglayout.mapper;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface ParkingLayoutTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "vehicleTypeId", source = "source0.vehicleTypeId")
    void applyParkingSpaceTransfer1(com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingSpaceLayoutItem source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "elementType", source = "source0.elementType")
    @org.mapstruct.Mapping(target = "geometry", source = "source0.geometry")
    @org.mapstruct.Mapping(target = "style", source = "source0.style")
    @org.mapstruct.Mapping(target = "label", source = "source0.label")
    void applyParkingLayoutElementTransfer2(com.ban.vehicle_management.application.parking.parkinglayout.model.command.SaveLayoutElementCommand source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingLayoutElement target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "vehicleTypeId", source = "source0.vehicleTypeId")
    @org.mapstruct.Mapping(target = "x", source = "source0.x")
    @org.mapstruct.Mapping(target = "y", source = "source0.y")
    @org.mapstruct.Mapping(target = "width", source = "source0.width")
    @org.mapstruct.Mapping(target = "height", source = "source0.height")
    @org.mapstruct.Mapping(target = "rotation", source = "source0.rotation")
    void applyParkingSpaceLayoutItemTransfer3(com.ban.vehicle_management.application.parking.parkinglayout.model.command.SaveLayoutItemCommand source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingSpaceLayoutItem target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "vehicleTypeId", source = "source0.vehicleTypeId")
    void applyParkingSpaceTransfer4(com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingSpaceLayoutItem source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "x", source = "source0.x")
    @org.mapstruct.Mapping(target = "y", source = "source0.y")
    @org.mapstruct.Mapping(target = "width", source = "source0.width")
    @org.mapstruct.Mapping(target = "height", source = "source0.height")
    @org.mapstruct.Mapping(target = "rotation", source = "source0.rotation")
    void applyParkingSpaceTransfer5(com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingSpaceLayoutItem source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace target);
}
