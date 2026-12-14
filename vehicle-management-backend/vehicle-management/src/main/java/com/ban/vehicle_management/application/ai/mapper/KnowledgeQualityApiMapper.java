package com.ban.vehicle_management.application.ai.mapper;

import com.ban.vehicle_management.application.ai.service.KnowledgeQualityService.KnowledgeQualityDashboard;
import com.ban.vehicle_management.application.ai.service.KnowledgeQualityService.KnowledgeQualityWarning;
import com.ban.vehicle_management.entrypoint.dto.ai.knowledge.response.KnowledgeQualityDashboardResponse;
import com.ban.vehicle_management.entrypoint.dto.ai.knowledge.response.KnowledgeQualityWarningResponse;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface KnowledgeQualityApiMapper {

    default KnowledgeQualityDashboardResponse toResponse(KnowledgeQualityDashboard dashboard) {
        return mapDashboard(java.util.Objects.requireNonNull(dashboard));
    }

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "sourcesByStatus", source = "sourcesByStatus")
    @Mapping(target = "documentsByStatus", source = "documentsByStatus")
    @Mapping(target = "jobsByStatus", source = "jobsByStatus")
    @Mapping(target = "indexVersionsByStatus", source = "indexVersionsByStatus")
    @Mapping(target = "activeIndexCount", source = "activeIndexCount")
    @Mapping(target = "totalIndexVersionCount", source = "totalIndexVersionCount")
    @Mapping(target = "warnings", source = "warnings", qualifiedByName = "qualityWarnings")
    KnowledgeQualityDashboardResponse mapDashboard(KnowledgeQualityDashboard dashboard);

    @Named("qualityWarnings")
    default List<KnowledgeQualityWarningResponse> toWarnings(List<KnowledgeQualityWarning> warnings) {
        if (warnings == null) {
            return List.of();
        }
        return warnings.stream()
                .map(warning -> mapWarning(java.util.Objects.requireNonNull(warning)))
                .toList();
    }
    KnowledgeQualityWarningResponse mapWarning(KnowledgeQualityWarning warning);
}
