package com.ban.vehicle_management.application.notification.userguide.mapper;

import com.ban.vehicle_management.domain.notification.userguide.model.UserGuide;
import com.ban.vehicle_management.domain.notification.userguide.model.UserGuideAudience;
import com.ban.vehicle_management.domain.notification.userguide.model.UserGuideFeature;
import com.ban.vehicle_management.domain.notification.userguide.model.UserGuideStep;
import com.ban.vehicle_management.domain.notification.userguide.model.UserGuideUserState;
import com.ban.vehicle_management.domain.notification.userguide.model.UserGuideVersion;
import com.ban.vehicle_management.entrypoint.dto.common.PageResponse;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.CreateUserGuideFeatureRequest;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.CreateUserGuideRequest;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.UpdateUserGuideFeatureRequest;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.UpdateUserGuideRequest;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.CreateUserGuideVersionRequest;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.UpdateUserGuideVersionRequest;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.UserGuideVersionPayload;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.UserGuideAudiencePayload;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.UserGuideStepPayload;
import com.ban.vehicle_management.domain.notification.userguide.model.UserGuideJourneyStateContent;
import com.ban.vehicle_management.domain.notification.userguide.model.UserGuideJourneyStepConfig;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.response.UserGuideAdminResponse;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.response.UserGuideAudienceResponse;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.response.UserGuideFeatureAdminResponse;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.response.UserGuideStepResponse;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.response.UserGuideStepUserResponse;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.response.UserGuideStatusCountsResponse;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.response.UserGuideUserResponse;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.response.UserGuideUserStateResponse;
import com.ban.vehicle_management.entrypoint.dto.notification.userguide.response.UserGuideVersionAdminResponse;
import com.ban.vehicle_management.application.notification.userguide.model.result.ResolvedUserGuide;
import com.ban.vehicle_management.shared.enumeration.notification.UserGuideStepPlacement;
import com.ban.vehicle_management.shared.enumeration.notification.UserGuideStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import java.util.List;
import java.util.Map;
import org.mapstruct.Mapper;
import org.mapstruct.Context;
import org.mapstruct.Named;
import org.mapstruct.Mapping;
import org.mapstruct.BeanMapping;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.springframework.data.domain.Page;

@Mapper(componentModel = "spring")
public interface UserGuideApiMapper {

    @Mapping(target = "featureId", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    UserGuideFeature toDomain(CreateUserGuideFeatureRequest request);

    @Mapping(target = "featureId", ignore = true)
    @Mapping(target = "code", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    UserGuideFeature toDomain(UpdateUserGuideFeatureRequest request);

    @Mapping(target = "guideId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "currentVersion", ignore = true)
    @Mapping(target = "lockVersion", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    UserGuide toDomain(CreateUserGuideRequest request);

    @Mapping(target = "guideId", ignore = true)
    @Mapping(target = "featureId", ignore = true)
    @Mapping(target = "code", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "currentVersion", ignore = true)
    @Mapping(target = "lockVersion", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    UserGuide toDomain(UpdateUserGuideRequest request);

    UserGuideVersion toDomain(UserGuideVersionPayload request);

    UserGuideVersion toDomain(CreateUserGuideVersionRequest request);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    UserGuideVersion toDomain(UpdateUserGuideVersionRequest request);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "displayOrder", source = "displayOrder")
    @Mapping(target = "title", source = "title")
    @Mapping(target = "body", source = "body")
    @Mapping(target = "mediaObjectKey", source = "mediaObjectKey")
    @Mapping(target = "anchorKey", source = "anchorKey")
    @Mapping(target = "placement", source = "placement")
    @Mapping(target = "collapseMs", source = "collapseMs")
    @Mapping(target = "journeyConfig", source = "journeyConfig")
    UserGuideStep toDomainStep(UserGuideStepPayload payload);

    default List<UserGuideStep> toDomainSteps(List<UserGuideStepPayload> payloads) {
        if (payloads == null) {
            return List.of();
        }
        return payloads.stream().map(this::toDomainStep).toList();
    }

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "targetType", source = "targetType")
    @Mapping(target = "roleId", source = "roleId")
    @Mapping(target = "permissionId", source = "permissionId")
    UserGuideAudience toDomainAudience(UserGuideAudiencePayload payload);

    default List<UserGuideAudience> toDomainAudiences(List<UserGuideAudiencePayload> payloads) {
        if (payloads == null) {
            return List.of();
        }
        return payloads.stream().map(this::toDomainAudience).toList();
    }

    default UserGuideStepPlacement toPlacement(String placement) {
        if (placement == null || placement.isBlank()) {
            return null;
        }
        try {
            return UserGuideStepPlacement.valueOf(placement.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("step.placement must be one of TOP, RIGHT, BOTTOM, LEFT, CENTER");
        }
    }

    UserGuideFeatureAdminResponse toFeatureAdminResponse(UserGuideFeature feature);

    List<UserGuideFeatureAdminResponse> toFeatureAdminResponses(List<UserGuideFeature> features);

    UserGuideAdminResponse toAdminResponse(UserGuide guide);

    List<UserGuideAdminResponse> toAdminResponses(List<UserGuide> guides);

    UserGuideVersionAdminResponse toVersionAdminResponse(UserGuideVersion version);

    List<UserGuideVersionAdminResponse> toVersionAdminResponses(List<UserGuideVersion> versions);

    default UserGuideStatusCountsResponse toStatusCountsResponse(Map<UserGuideStatus, Long> counts) {
        long draft = counts.getOrDefault(UserGuideStatus.DRAFT, 0L);
        long published = counts.getOrDefault(UserGuideStatus.PUBLISHED, 0L);
        long inactive = counts.getOrDefault(UserGuideStatus.INACTIVE, 0L);
        long archived = counts.getOrDefault(UserGuideStatus.ARCHIVED, 0L);
        return new UserGuideStatusCountsResponse(
                draft + published + inactive + archived,
                draft,
                published,
                inactive,
                archived);
    }

    UserGuideStepResponse toStepResponse(UserGuideStep step);

    List<UserGuideStepResponse> toStepResponses(List<UserGuideStep> steps);

    UserGuideAudienceResponse toAudienceResponse(UserGuideAudience audience);

    List<UserGuideAudienceResponse> toAudienceResponses(List<UserGuideAudience> audiences);

    UserGuideUserStateResponse toUserStateResponse(UserGuideUserState state);

    @Mapping(target = "mediaUrl", ignore = true)
    UserGuideStepUserResponse toStepUserResponse(UserGuideStep step);

    List<UserGuideStepUserResponse> toStepUserResponses(List<UserGuideStep> steps);

    default UserGuideUserResponse toUserResponse(UserGuide guide, UserGuideVersion version,
            UserGuideUserState state, java.util.Map<String, String> mediaUrls) {
        return mapUserResponse(java.util.Objects.requireNonNull(guide), java.util.Objects.requireNonNull(version), state, mediaUrls);
    }

    default UserGuideUserResponse toUserResponse(ResolvedUserGuide resolved) {
        return toUserResponse(
                resolved.guide(),
                resolved.version(),
                resolved.userState(),
                resolved.mediaUrls()
        );
    }

    List<UserGuideUserResponse> toUserResponses(List<ResolvedUserGuide> resolvedGuides);

    @SuppressWarnings("unchecked")
    default <T> PageResponse<T> toPageResponse(Page<T> page) {
        return (PageResponse<T>) (PageResponse<?>) mapObjectPage((Page<Object>) (Page<?>) java.util.Objects.requireNonNull(page));
    }

    default PageResponse<UserGuideAdminResponse> toAdminPageResponse(Page<UserGuide> page) {
        return mapAdminPage(java.util.Objects.requireNonNull(page));
    }

    default PageResponse<UserGuideFeatureAdminResponse> toFeatureAdminPageResponse(Page<UserGuideFeature> page) {
        return mapFeaturePage(java.util.Objects.requireNonNull(page));
    }

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "stepKey", source = "stepKey")
    @Mapping(target = "readinessKey", source = "readinessKey")
    @Mapping(target = "routeTemplate", source = "routeTemplate")
    @Mapping(target = "actionLabel", source = "actionLabel")
    @Mapping(target = "linkedGuideId", source = "linkedGuideId")
    @Mapping(target = "stateContent", source = "stateContent")
    UserGuideJourneyStepConfig toDomainJourneyConfig(
            com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.UserGuideJourneyStepConfigPayload payload);

    UserGuideJourneyStateContent toDomainJourneyContent(
            com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.UserGuideJourneyStateContentPayload payload);

    default Map<com.ban.vehicle_management.shared.enumeration.notification.UserGuideJourneyStepState, UserGuideJourneyStateContent> toDomainJourneyContents(
            Map<com.ban.vehicle_management.shared.enumeration.notification.UserGuideJourneyStepState,
                    com.ban.vehicle_management.entrypoint.dto.notification.userguide.request.UserGuideJourneyStateContentPayload> payloads) {
        if (payloads == null) return null;
        var result = new java.util.EnumMap<com.ban.vehicle_management.shared.enumeration.notification.UserGuideJourneyStepState, UserGuideJourneyStateContent>(
                com.ban.vehicle_management.shared.enumeration.notification.UserGuideJourneyStepState.class);
        payloads.forEach((state, content) -> { if (content != null) result.put(state, toDomainJourneyContent(content)); });
        return result;
    }

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "guideId", source = "guide.guideId")
    @Mapping(target = "code", source = "guide.code")
    @Mapping(target = "title", source = "version.title")
    @Mapping(target = "summary", source = "version.summary")
    @Mapping(target = "deepLink", source = "version.deepLink")
    @Mapping(target = "displayType", source = "guide.displayType")
    @Mapping(target = "replayPolicy", source = "guide.replayPolicy")
    @Mapping(target = "priority", source = "guide.priority")
    @Mapping(target = "displayOrder", source = "guide.displayOrder")
    @Mapping(target = "versionNumber", source = "version.versionNumber")
    @Mapping(target = "userState", source = "state")
    @Mapping(target = "startAt", source = "guide.startAt")
    @Mapping(target = "endAt", source = "guide.endAt")
    @Mapping(target = "steps", source = "version.steps", qualifiedByName = "stepsWithMedia")
    UserGuideUserResponse mapUserResponse(UserGuide guide, UserGuideVersion version, UserGuideUserState state,
            @Context java.util.Map<String, String> mediaUrls);

    @Named("stepsWithMedia")
    default List<UserGuideStepUserResponse> stepsWithMedia(List<UserGuideStep> steps,
            @Context java.util.Map<String, String> mediaUrls) {
        return java.util.Objects.requireNonNull(steps).stream().map(step -> {
            UserGuideStepUserResponse response = toStepUserResponse(step);
            if (step.getMediaObjectKey() != null && mediaUrls != null) response.setMediaUrl(mediaUrls.get(step.getMediaObjectKey()));
            return response;
        }).toList();
    }

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "content", source = "content")
    @Mapping(target = "page", source = "number")
    @Mapping(target = "size", source = "size")
    @Mapping(target = "totalElements", source = "totalElements")
    @Mapping(target = "totalPages", source = "totalPages")
    @Mapping(target = "first", source = "first")
    @Mapping(target = "last", source = "last")
    PageResponse<UserGuideAdminResponse> mapAdminPage(Page<UserGuide> page);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "content", source = "content")
    @Mapping(target = "page", source = "number")
    @Mapping(target = "size", source = "size")
    @Mapping(target = "totalElements", source = "totalElements")
    @Mapping(target = "totalPages", source = "totalPages")
    @Mapping(target = "first", source = "first")
    @Mapping(target = "last", source = "last")
    PageResponse<UserGuideFeatureAdminResponse> mapFeaturePage(Page<UserGuideFeature> page);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "content", source = "content")
    @Mapping(target = "page", source = "number")
    @Mapping(target = "size", source = "size")
    @Mapping(target = "totalElements", source = "totalElements")
    @Mapping(target = "totalPages", source = "totalPages")
    @Mapping(target = "first", source = "first")
    @Mapping(target = "last", source = "last")
    PageResponse<Object> mapObjectPage(Page<Object> page);
}
