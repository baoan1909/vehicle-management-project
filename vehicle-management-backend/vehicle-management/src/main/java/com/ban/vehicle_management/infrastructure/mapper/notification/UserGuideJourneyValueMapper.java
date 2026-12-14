package com.ban.vehicle_management.infrastructure.mapper.notification;

import com.ban.vehicle_management.domain.notification.userguide.model.*;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.notification.UserGuideJourneyStepConfigEntity;
import com.ban.vehicle_management.shared.enumeration.notification.UserGuideJourneyStepState;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.mapstruct.*;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserGuideJourneyValueMapper {
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "stepId", source = "domain.stepId")
    @Mapping(target = "guideVersionId", source = "domain.guideVersionId")
    @Mapping(target = "stepKey", source = "domain.stepKey")
    @Mapping(target = "readinessKey", source = "domain.readinessKey")
    @Mapping(target = "routeTemplate", source = "domain.routeTemplate")
    @Mapping(target = "actionLabel", source = "domain.actionLabel")
    @Mapping(target = "linkedGuideId", source = "domain.linkedGuideId")
    @Mapping(target = "stateContent", expression = "java(stateContent)")
    UserGuideJourneyStepConfigEntity toEntity(UserGuideJourneyStepConfig domain, JsonNode stateContent);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "stepId", source = "entity.stepId")
    @Mapping(target = "guideVersionId", source = "entity.guideVersionId")
    @Mapping(target = "stepKey", source = "entity.stepKey")
    @Mapping(target = "readinessKey", source = "entity.readinessKey")
    @Mapping(target = "routeTemplate", source = "entity.routeTemplate")
    @Mapping(target = "actionLabel", source = "entity.actionLabel")
    @Mapping(target = "linkedGuideId", source = "entity.linkedGuideId")
    @Mapping(target = "stateContent", expression = "java(stateContent)")
    UserGuideJourneyStepConfig toDomain(UserGuideJourneyStepConfigEntity entity, Map<UserGuideJourneyStepState, UserGuideJourneyStateContent> stateContent);
}
