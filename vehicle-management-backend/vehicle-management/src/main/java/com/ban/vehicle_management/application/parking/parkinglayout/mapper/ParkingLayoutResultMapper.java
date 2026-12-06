package com.ban.vehicle_management.application.parking.parkinglayout.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ParkingLayoutResultMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "layoutItemId", source = "source0.layoutItemId")
    @Mapping(target = "layoutVersionId", source = "source0.layoutVersionId")
    @Mapping(target = "parkingSpaceId", source = "source0.parkingSpaceId")
    @Mapping(target = "spaceCode", source = "source0.code")
    @Mapping(target = "vehicleTypeId", source = "source0.vehicleTypeId")
    @Mapping(target = "x", source = "source0.x")
    @Mapping(target = "y", source = "source0.y")
    @Mapping(target = "width", source = "source0.width")
    @Mapping(target = "height", source = "source0.height")
    @Mapping(target = "rotation", source = "source0.rotation")
    com.ban.vehicle_management.application.parking.parkinglayout.model.result.ZoneLayoutResult.LayoutItemView toLayoutItemView(com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingSpaceLayoutItem source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "layoutElementId", source = "source0.layoutElementId")
    @Mapping(target = "elementType", source = "source0.elementType")
    @Mapping(target = "geometry", source = "source0.geometry")
    @Mapping(target = "style", source = "source0.style")
    @Mapping(target = "label", source = "source0.label")
    @Mapping(target = "displayOrder", source = "source0.displayOrder")
    com.ban.vehicle_management.application.parking.parkinglayout.model.result.ZoneLayoutResult.LayoutElementView toLayoutElementView(com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingLayoutElement source0);
}
