package com.ban.vehicle_management.infrastructure.mapper.parking;

import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.ZoneEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface ZonePersistenceMapper {

    @org.mapstruct.Mapping(target = "vehicleTypeConfigurations", source = "configurations")
    @org.mapstruct.Mapping(target = "vehicleTypeIds", source = "typeIds")
    @org.mapstruct.Mapping(target = "vehicleTypeImpact", ignore = true)
    Zone toLockedDomain(
            com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ZoneRepository.LockedZone row,
            java.util.Map<java.util.UUID, com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleConfiguration> configurations,
            java.util.Set<java.util.UUID> typeIds);

    com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleConfiguration toVehicleConfiguration(
            com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ZoneRepository.LockedVehicleConfiguration row);
    com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleImpact toImpact(
            com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ZoneRepository.VehicleImpact projection);

    @Mapping(target = "vehicleTypeIds", ignore = true)
    ZoneEntity toEntity(Zone domain);

    @Mapping(target = "vehicleTypeIds", ignore = true)
    void updateEntity(Zone domain, @MappingTarget ZoneEntity entity);

    Zone toDomain(ZoneEntity entity);
}
