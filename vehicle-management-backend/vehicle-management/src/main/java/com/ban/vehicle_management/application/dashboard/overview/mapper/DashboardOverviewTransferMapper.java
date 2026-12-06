package com.ban.vehicle_management.application.dashboard.overview.mapper;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface DashboardOverviewTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "parkingLotId", source = "source0.parkingLotId")
    @org.mapstruct.Mapping(target = "currentParkingCount", source = "value1")
    @org.mapstruct.Mapping(target = "offlineDeviceCount", source = "value2")
    com.ban.vehicle_management.application.dashboard.overview.model.DashboardParkingLotMetric mapDashboardParkingLotMetricTransfer1(com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot source0, long value1, long value2);
}
