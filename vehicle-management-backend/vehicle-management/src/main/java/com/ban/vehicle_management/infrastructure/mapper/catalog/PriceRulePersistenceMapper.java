package com.ban.vehicle_management.infrastructure.mapper.catalog;

import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRuleScope;
import com.ban.vehicle_management.infrastructure.persistence.database.projection.catalog.PriceRuleScopeProjection;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.catalog.PriceRuleEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface PriceRulePersistenceMapper {
    PriceRuleScope toScope(PriceRuleScopeProjection projection);

    PriceRuleEntity toEntity(PriceRule domain);

    PriceRule toDomain(PriceRuleEntity entity);
}


