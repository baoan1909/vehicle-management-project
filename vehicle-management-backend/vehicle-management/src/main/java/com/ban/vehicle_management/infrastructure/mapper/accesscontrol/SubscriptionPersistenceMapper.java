package com.ban.vehicle_management.infrastructure.mapper.accesscontrol;

import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.accesscontrol.SubscriptionEntity;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import com.ban.vehicle_management.infrastructure.persistence.database.projection.accesscontrol.SubscriptionParkingLocationProjection;

@Mapper(componentModel = "spring")
public interface SubscriptionPersistenceMapper {

    SubscriptionEntity toEntity(Subscription domain);

    @Mapping(target = "parkingLocation", ignore = true)
    Subscription toDomain(SubscriptionEntity entity);

    List<Subscription> toDomains(List<SubscriptionEntity> entities);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "parkingLocation", source = "location")
    void enrichParkingLocation(SubscriptionParkingLocationProjection location, @MappingTarget Subscription subscription);

    com.ban.vehicle_management.domain.accesscontrol.subscription.model.SubscriptionParkingLocation toParkingLocation(
            SubscriptionParkingLocationProjection location);

}


