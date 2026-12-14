package com.ban.vehicle_management.infrastructure.mapper.billing;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BillingReadModelMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "maxPartnerTotalRate", source = "source0.maxPartnerTotalRate")
    @Mapping(target = "version", source = "source0.rowVersion")
    @Mapping(target = "updatedAt", source = "source0.updatedAt")
    @Mapping(target = "updatedBy", source = "source0.updatedBy")
    com.ban.vehicle_management.application.billing.platformfee.model.result.PlatformFeeConfigurationResult toPlatformFeeConfigurationResult(com.ban.vehicle_management.infrastructure.persistence.database.entity.billing.PlatformFeeConfigurationEntity source0);
}
