package com.ban.vehicle_management.application.ai.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AiValueMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "documentId", source = "source0.documentId")
    @Mapping(target = "chunkId", source = "source0.chunkId")
    @Mapping(target = "title", source = "source0.title")
    @Mapping(target = "content", source = "source0.content")
    @Mapping(target = "summary", source = "source0.summary")
    @Mapping(target = "sourcePage", source = "source0.sourcePage")
    @Mapping(target = "sourceSection", source = "source0.sourceSection")
    @Mapping(target = "score", source = "source0.fusedScore")
    com.ban.vehicle_management.domain.ai.model.KnowledgeSearchResult toKnowledgeSearchResult(com.ban.vehicle_management.application.ai.cache.model.CachedHybridRow source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "documentId", source = "source0.documentId")
    @Mapping(target = "chunkId", source = "source0.chunkId")
    @Mapping(target = "title", source = "source0.title")
    @Mapping(target = "content", source = "source0.content")
    @Mapping(target = "summary", source = "source0.summary")
    @Mapping(target = "sourcePage", source = "source0.sourcePage")
    @Mapping(target = "sourceSection", source = "source0.sourceSection")
    @Mapping(target = "vectorRank", source = "source0.vectorRank")
    @Mapping(target = "lexicalRank", source = "source0.lexicalRank")
    @Mapping(target = "vectorScore", source = "source0.vectorScore")
    @Mapping(target = "lexicalScore", source = "source0.lexicalScore")
    @Mapping(target = "fusedScore", source = "source0.fusedScore")
    @Mapping(target = "finalRank", source = "source0.finalRank")
    com.ban.vehicle_management.domain.ai.model.HybridSearchRow toHybridSearchRow(com.ban.vehicle_management.application.ai.cache.model.CachedHybridRow source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "documentId", source = "source0.documentId")
    @Mapping(target = "chunkId", source = "source0.chunkId")
    @Mapping(target = "title", source = "source0.title")
    @Mapping(target = "content", source = "source0.content")
    @Mapping(target = "summary", source = "source0.summary")
    @Mapping(target = "sourcePage", source = "source0.sourcePage")
    @Mapping(target = "sourceSection", source = "source0.sourceSection")
    @Mapping(target = "vectorRank", source = "source0.vectorRank")
    @Mapping(target = "lexicalRank", source = "source0.lexicalRank")
    @Mapping(target = "vectorScore", source = "source0.vectorScore")
    @Mapping(target = "lexicalScore", source = "source0.lexicalScore")
    @Mapping(target = "fusedScore", source = "source0.fusedScore")
    @Mapping(target = "finalRank", source = "source0.finalRank")
    com.ban.vehicle_management.application.ai.cache.model.CachedHybridRow toCachedHybridRow(com.ban.vehicle_management.domain.ai.model.HybridSearchRow source0);
}
