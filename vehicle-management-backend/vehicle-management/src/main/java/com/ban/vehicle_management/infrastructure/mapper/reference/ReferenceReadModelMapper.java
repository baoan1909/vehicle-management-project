package com.ban.vehicle_management.infrastructure.mapper.reference;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ReferenceReadModelMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "code", source = "source0.code")
    @Mapping(target = "name", source = "source0.name")
    @Mapping(target = "fullName", source = "source0.fullName")
    com.ban.vehicle_management.domain.reference.administrativedivision.model.AdministrativeDivision toAdministrativeDivision(com.ban.vehicle_management.infrastructure.persistence.database.entity.reference.ProvinceEntity source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "code", source = "source0.code")
    @Mapping(target = "name", source = "source0.name")
    @Mapping(target = "fullName", source = "source0.fullName")
    com.ban.vehicle_management.domain.reference.administrativedivision.model.AdministrativeDivision toAdministrativeDivision2(com.ban.vehicle_management.infrastructure.persistence.database.entity.reference.WardEntity source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "code", source = "source0.code")
    @Mapping(target = "name", source = "source0.name")
    @Mapping(target = "fullName", source = "source0.fullName")
    com.ban.vehicle_management.domain.reference.administrativedivision.model.AdministrativeDivision toAdministrativeDivision3(com.ban.vehicle_management.infrastructure.persistence.database.entity.reference.LegacyProvinceEntity source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "code", source = "source0.code")
    @Mapping(target = "name", source = "source0.name")
    @Mapping(target = "fullName", source = "source0.fullName")
    com.ban.vehicle_management.domain.reference.administrativedivision.model.AdministrativeDivision toAdministrativeDivision4(com.ban.vehicle_management.infrastructure.persistence.database.entity.reference.LegacyDistrictEntity source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "code", source = "source0.code")
    @Mapping(target = "name", source = "source0.name")
    @Mapping(target = "fullName", source = "source0.fullName")
    com.ban.vehicle_management.domain.reference.administrativedivision.model.AdministrativeDivision toAdministrativeDivision5(com.ban.vehicle_management.infrastructure.persistence.database.entity.reference.LegacyWardEntity source0);
}
