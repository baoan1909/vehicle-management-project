package com.ban.vehicle_management.infrastructure.mapper.ai;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface AiCatalogTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "provider", source = "source0.provider")
    @org.mapstruct.Mapping(target = "modelId", source = "source0.modelId")
    @org.mapstruct.Mapping(target = "displayName", source = "source0.displayName")
    @org.mapstruct.Mapping(target = "modelVersion", source = "source0.modelVersion")
    @org.mapstruct.Mapping(target = "inputTokenLimit", source = "source0.inputTokenLimit")
    @org.mapstruct.Mapping(target = "outputTokenLimit", source = "source0.outputTokenLimit")
    @org.mapstruct.Mapping(target = "supportedActions", source = "value1")
    com.ban.vehicle_management.domain.ai.model.AiProviderModel mapAiProviderModelTransfer1(com.ban.vehicle_management.infrastructure.persistence.database.entity.ai.AiModelCatalogEntity source0, java.util.List<java.lang.String> value1);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "provider", source = "source0.provider")
    @org.mapstruct.Mapping(target = "modelId", source = "source0.modelId")
    void applyKeyTransfer2(com.ban.vehicle_management.domain.ai.model.AiProviderModel source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.infrastructure.persistence.database.entity.ai.AiModelCatalogEntity.Key target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "provider", source = "source0.provider")
    @org.mapstruct.Mapping(target = "modelId", source = "source0.modelId")
    void applyAiModelCatalogEntityTransfer3(com.ban.vehicle_management.domain.ai.model.AiProviderModel source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.infrastructure.persistence.database.entity.ai.AiModelCatalogEntity target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "displayName", source = "source0.displayName")
    @org.mapstruct.Mapping(target = "modelVersion", source = "source0.modelVersion")
    @org.mapstruct.Mapping(target = "inputTokenLimit", source = "source0.inputTokenLimit")
    @org.mapstruct.Mapping(target = "outputTokenLimit", source = "source0.outputTokenLimit")
    @org.mapstruct.Mapping(target = "supportedActions", source = "value1")
    void applyAiModelCatalogEntityTransfer4(com.ban.vehicle_management.domain.ai.model.AiProviderModel source0, java.lang.String value1, @org.mapstruct.MappingTarget com.ban.vehicle_management.infrastructure.persistence.database.entity.ai.AiModelCatalogEntity target);
}
