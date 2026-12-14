package com.ban.vehicle_management.infrastructure.mapper.dashboard;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DashboardReadModelMapper {
    record VehicleTypeGroup(java.util.UUID id, String code, String name, long count) { }

    @Mapping(target = "id", source = "source.vehicleTypeId")
    @Mapping(target = "count", source = "source.total")
    @Mapping(target = "code", source = "code")
    @Mapping(target = "name", source = "name")
    VehicleTypeGroup toVehicleTypeGroup(com.ban.vehicle_management.infrastructure.persistence.database.repository.dashboard.VehicleTypeCountProjection source,
            String code, String name);

    @Mapping(target = "count", source = "count")
    VehicleTypeGroup withVehicleTypeCount(VehicleTypeGroup source, long count);

    @Mapping(target = "vehicleTypeId", source = "source.id")
    @Mapping(target = "vehicleTypeName", source = "label")
    @Mapping(target = "percentage", source = "percentage")
    com.ban.vehicle_management.entrypoint.dto.dashboard.response.VehicleTypeRatioItemResponse toVehicleTypeRatioItemResponse(
            VehicleTypeGroup source, String label, java.math.BigDecimal percentage);


    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "memberCardCount", source = "source0.memberCards")
    @Mapping(target = "visitorCardCount", source = "source0.visitorCards")
    @Mapping(target = "lostCardCount", source = "source0.lostCards")
    com.ban.vehicle_management.entrypoint.dto.dashboard.response.CardStatusOverviewResponse toCardStatusOverviewResponse(com.ban.vehicle_management.infrastructure.persistence.database.repository.dashboard.CardStatusCountProjection source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "parkingLotId", source = "source0.parkingLotId")
    @Mapping(target = "currentParkingCount", source = "source0.currentParkingCount")
    @Mapping(target = "offlineDeviceCount", source = "source0.offlineDeviceCount")
    com.ban.vehicle_management.application.dashboard.overview.model.DashboardParkingLotMetric toDashboardParkingLotMetric(com.ban.vehicle_management.infrastructure.persistence.database.repository.dashboard.ParkingLotDashboardMetricProjection source0);
}
