package com.ban.vehicle_management.infrastructure.mapper.ai;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AiReadModelMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "documentId", source = "source0.documentId")
    @Mapping(target = "maxVersion", source = "source0.documentVersion")
    @Mapping(target = "status", source = "source0.status")
    com.ban.vehicle_management.application.ai.port.out.KnowledgeDocumentPortOut.LockedDocumentVersion toLockedDocumentVersion(com.ban.vehicle_management.infrastructure.persistence.database.entity.ai.KnowledgeDocumentEntity source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "chunkId", source = "source0.chunkId")
    @Mapping(target = "title", source = "source0.title")
    @Mapping(target = "content", source = "source0.content")
    @Mapping(target = "summary", source = "source0.summary")
    @Mapping(target = "documentVersion", source = "source0.documentVersion")
    com.ban.vehicle_management.domain.ai.model.KnowledgeChunk toKnowledgeChunk(com.ban.vehicle_management.infrastructure.persistence.database.repository.ai.KnowledgeChunkRepository.EligibleChunkProjection source0);
}
