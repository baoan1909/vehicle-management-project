package com.ban.vehicle_management.application.ai.mapper;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface AiTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "label", source = "source0.label")
    @org.mapstruct.Mapping(target = "chunkId", source = "source0.chunkId")
    @org.mapstruct.Mapping(target = "documentId", source = "source0.documentId")
    @org.mapstruct.Mapping(target = "title", source = "source0.title")
    @org.mapstruct.Mapping(target = "page", source = "source0.sourcePage")
    @org.mapstruct.Mapping(target = "section", source = "source0.sourceSection")
    com.ban.vehicle_management.domain.ai.model.AssistantResponseEnvelope.AssistantCitation mapAssistantCitationTransfer1(com.ban.vehicle_management.application.ai.cache.model.CachedCitation source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "citationId", source = "value0")
    @org.mapstruct.Mapping(target = "messageId", expression = "java(null)")
    @org.mapstruct.Mapping(target = "documentId", source = "source0.documentId")
    @org.mapstruct.Mapping(target = "chunkId", source = "source0.chunkId")
    @org.mapstruct.Mapping(target = "label", source = "source0.label")
    @org.mapstruct.Mapping(target = "title", source = "source0.title")
    @org.mapstruct.Mapping(target = "sourcePage", source = "source0.sourcePage")
    @org.mapstruct.Mapping(target = "sourceSection", source = "source0.sourceSection")
    @org.mapstruct.Mapping(target = "retrievalScore", source = "source0.retrievalScore")
    @org.mapstruct.Mapping(target = "retrievalAuditId", source = "source1.retrievalAuditId")
    @org.mapstruct.Mapping(target = "indexVersionId", source = "source1.activeIndexVersionId")
    @org.mapstruct.Mapping(target = "citationOrder", source = "value3")
    com.ban.vehicle_management.domain.ai.model.AiMessageCitation mapAiMessageCitationTransfer2(java.util.UUID value0, com.ban.vehicle_management.application.ai.cache.model.CachedCitation source0, com.ban.vehicle_management.domain.ai.model.KnowledgeRetrievalResult source1, int value3);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "documentId", source = "source0.documentId")
    @org.mapstruct.Mapping(target = "chunkId", source = "source0.chunkId")
    @org.mapstruct.Mapping(target = "label", source = "source0.label")
    @org.mapstruct.Mapping(target = "title", source = "source0.title")
    @org.mapstruct.Mapping(target = "sourcePage", source = "source0.sourcePage")
    @org.mapstruct.Mapping(target = "sourceSection", source = "source0.sourceSection")
    @org.mapstruct.Mapping(target = "retrievalScore", source = "source0.retrievalScore")
    com.ban.vehicle_management.application.ai.cache.model.CachedCitation mapCachedCitationTransfer3(com.ban.vehicle_management.domain.ai.model.AiMessageCitation source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "citationId", source = "value0")
    @org.mapstruct.Mapping(target = "messageId", expression = "java(null)")
    @org.mapstruct.Mapping(target = "documentId", source = "source0.documentId")
    @org.mapstruct.Mapping(target = "chunkId", source = "source0.chunkId")
    @org.mapstruct.Mapping(target = "label", source = "value2")
    @org.mapstruct.Mapping(target = "title", source = "source0.title")
    @org.mapstruct.Mapping(target = "sourcePage", source = "value3")
    @org.mapstruct.Mapping(target = "sourceSection", source = "value4")
    @org.mapstruct.Mapping(target = "retrievalScore", source = "value5")
    @org.mapstruct.Mapping(target = "retrievalAuditId", source = "source1.retrievalAuditId")
    @org.mapstruct.Mapping(target = "indexVersionId", source = "source1.activeIndexVersionId")
    @org.mapstruct.Mapping(target = "citationOrder", source = "value7")
    com.ban.vehicle_management.domain.ai.model.AiMessageCitation mapAiMessageCitationTransfer4(java.util.UUID value0, com.ban.vehicle_management.domain.ai.model.GroundedContextPack.PackChunk source0, java.lang.String value2, java.lang.Integer value3, java.lang.String value4, java.math.BigDecimal value5, com.ban.vehicle_management.domain.ai.model.KnowledgeRetrievalResult source1, int value7);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "label", source = "source0.label")
    @org.mapstruct.Mapping(target = "chunkId", source = "source0.chunkId")
    @org.mapstruct.Mapping(target = "documentId", source = "source0.documentId")
    @org.mapstruct.Mapping(target = "title", source = "source0.title")
    @org.mapstruct.Mapping(target = "page", source = "source0.sourcePage")
    @org.mapstruct.Mapping(target = "section", source = "source0.sourceSection")
    com.ban.vehicle_management.domain.ai.model.AssistantResponseEnvelope.AssistantCitation mapAssistantCitationTransfer5(com.ban.vehicle_management.domain.ai.model.AiMessageCitation source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "citationId", source = "source0.citationId")
    @org.mapstruct.Mapping(target = "messageId", source = "value1")
    @org.mapstruct.Mapping(target = "documentId", source = "source0.documentId")
    @org.mapstruct.Mapping(target = "chunkId", source = "source0.chunkId")
    @org.mapstruct.Mapping(target = "label", source = "source0.label")
    @org.mapstruct.Mapping(target = "title", source = "source0.title")
    @org.mapstruct.Mapping(target = "sourcePage", source = "source0.sourcePage")
    @org.mapstruct.Mapping(target = "sourceSection", source = "source0.sourceSection")
    @org.mapstruct.Mapping(target = "retrievalScore", source = "source0.retrievalScore")
    @org.mapstruct.Mapping(target = "retrievalAuditId", source = "source0.retrievalAuditId")
    @org.mapstruct.Mapping(target = "indexVersionId", source = "source0.indexVersionId")
    @org.mapstruct.Mapping(target = "citationOrder", source = "source0.citationOrder")
    com.ban.vehicle_management.domain.ai.model.AiMessageCitation mapAiMessageCitationTransfer6(com.ban.vehicle_management.domain.ai.model.AiMessageCitation source0, java.util.UUID value1);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "schemaVersion", source = "value0")
    @org.mapstruct.Mapping(target = "createdAt", source = "value1")
    @org.mapstruct.Mapping(target = "values", source = "source0.values")
    @org.mapstruct.Mapping(target = "dimension", source = "source0.dimension")
    com.ban.vehicle_management.application.ai.cache.model.CachedEmbedding mapCachedEmbeddingTransfer7(int value0, java.lang.String value1, com.ban.vehicle_management.domain.ai.model.EmbeddingVector source0);
}
