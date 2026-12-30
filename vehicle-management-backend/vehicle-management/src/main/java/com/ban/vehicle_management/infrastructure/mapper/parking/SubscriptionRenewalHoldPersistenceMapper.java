package com.ban.vehicle_management.infrastructure.mapper.parking;

import com.ban.vehicle_management.domain.parking.capacityallocation.model.SubscriptionRenewalHold;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.SubscriptionRenewalHoldEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SubscriptionRenewalHoldPersistenceMapper {
    SubscriptionRenewalHold toDomain(SubscriptionRenewalHoldEntity entity);
    SubscriptionRenewalHoldEntity toEntity(SubscriptionRenewalHold domain);
}
