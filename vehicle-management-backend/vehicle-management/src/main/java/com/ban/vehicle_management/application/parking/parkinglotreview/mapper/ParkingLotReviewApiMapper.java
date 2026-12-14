package com.ban.vehicle_management.application.parking.parkinglotreview.mapper;

import com.ban.vehicle_management.application.parking.parkinglotreview.model.MyParkingLotReviewResult;
import com.ban.vehicle_management.application.parking.parkinglotreview.model.ReviewListItem;
import com.ban.vehicle_management.application.parking.parkinglotreview.model.ReviewPageResult;
import com.ban.vehicle_management.domain.parking.parkinglotreview.model.ParkingLotReview;
import com.ban.vehicle_management.entrypoint.dto.parking.parkinglotreview.response.MyParkingLotReviewResponse;
import com.ban.vehicle_management.entrypoint.dto.parking.parkinglotreview.response.ParkingLotReviewPageResponse;
import com.ban.vehicle_management.entrypoint.dto.parking.parkinglotreview.response.ParkingLotReviewResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ParkingLotReviewApiMapper {
    default ParkingLotReviewPageResponse toPublicPageResponse(ReviewPageResult result) {
        return toPageResponse(result, false);
    }

    default ParkingLotReviewPageResponse toManagementPageResponse(ReviewPageResult result) {
        return toPageResponse(result, true);
    }

    private ParkingLotReviewPageResponse toPageResponse(ReviewPageResult result, boolean includeReviewerCustomerId) {
        return new ParkingLotReviewPageResponse(
                mapSummaryTransfer1(java.util.Objects.requireNonNull(result.summary())),
                result.content().stream()
                        .map(item -> toResponse(item, includeReviewerCustomerId))
                        .toList(),
                result.page(), result.size(), result.totalElements(), result.totalPages(),
                result.first(), result.last());
    }

    private ParkingLotReviewResponse toResponse(ReviewListItem item, boolean includeReviewerCustomerId) {
        return mapParkingLotReviewResponseTransfer3(java.util.Objects.requireNonNull(item), includeReviewerCustomerId ? item.reviewerCustomerId() : null, true);
    }

    default MyParkingLotReviewResponse toMyResponse(MyParkingLotReviewResult result) {
        return mapMyParkingLotReviewResponseTransfer2(java.util.Objects.requireNonNull(result), toCurrentReview(result.currentReview()));
    }

    default MyParkingLotReviewResponse.CurrentReview toCurrentReview(ParkingLotReview review) {
        if (review == null) {
            return null;
        }
        boolean edited = review.getUpdatedAt() != null && review.getCreatedAt() != null
                && review.getUpdatedAt().isAfter(review.getCreatedAt());
        return mapCurrentReviewTransfer4(java.util.Objects.requireNonNull(review), edited);
    }

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "averageRating", source = "source0.averageRating")
    @org.mapstruct.Mapping(target = "reviewCount", source = "source0.reviewCount")
    @org.mapstruct.Mapping(target = "distribution", source = "source0.distribution")
    com.ban.vehicle_management.entrypoint.dto.parking.parkinglotreview.response.ParkingLotReviewPageResponse.Summary mapSummaryTransfer1(com.ban.vehicle_management.application.parking.parkinglotreview.model.ReviewAggregate source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "eligible", source = "source0.eligible")
    @org.mapstruct.Mapping(target = "reasonCode", source = "source0.reasonCode")
    @org.mapstruct.Mapping(target = "parkingLotId", source = "source0.parkingLotId")
    @org.mapstruct.Mapping(target = "parkingLotName", source = "source0.parkingLotName")
    @org.mapstruct.Mapping(target = "currentReview", source = "value1")
    com.ban.vehicle_management.entrypoint.dto.parking.parkinglotreview.response.MyParkingLotReviewResponse mapMyParkingLotReviewResponseTransfer2(com.ban.vehicle_management.application.parking.parkinglotreview.model.MyParkingLotReviewResult source0, com.ban.vehicle_management.entrypoint.dto.parking.parkinglotreview.response.MyParkingLotReviewResponse.CurrentReview value1);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "parkingLotName", source = "source0.parkingLotName")
    @org.mapstruct.Mapping(target = "reviewerDisplayName", source = "source0.reviewerDisplayName")
    @org.mapstruct.Mapping(target = "reviewerCustomerId", source = "value1")
    @org.mapstruct.Mapping(target = "rating", source = "source0.rating")
    @org.mapstruct.Mapping(target = "comment", source = "source0.comment")
    @org.mapstruct.Mapping(target = "verified", source = "value2")
    @org.mapstruct.Mapping(target = "createdAt", source = "source0.createdAt")
    @org.mapstruct.Mapping(target = "updatedAt", source = "source0.updatedAt")
    @org.mapstruct.Mapping(target = "edited", expression = "java(source0.edited())")
    com.ban.vehicle_management.entrypoint.dto.parking.parkinglotreview.response.ParkingLotReviewResponse mapParkingLotReviewResponseTransfer3(com.ban.vehicle_management.application.parking.parkinglotreview.model.ReviewListItem source0, java.util.UUID value1, boolean value2);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "rating", source = "source0.rating")
    @org.mapstruct.Mapping(target = "comment", source = "source0.comment")
    @org.mapstruct.Mapping(target = "createdAt", source = "source0.createdAt")
    @org.mapstruct.Mapping(target = "updatedAt", source = "source0.updatedAt")
    @org.mapstruct.Mapping(target = "edited", source = "value1")
    com.ban.vehicle_management.entrypoint.dto.parking.parkinglotreview.response.MyParkingLotReviewResponse.CurrentReview mapCurrentReviewTransfer4(com.ban.vehicle_management.domain.parking.parkinglotreview.model.ParkingLotReview source0, boolean value1);

    @org.mapstruct.Mapping(target = "summary", ignore = true)
    @org.mapstruct.Mapping(target = "content", source = "items")
    ParkingLotReviewPageResponse toExportPageResponse(com.ban.vehicle_management.entrypoint.export.DataExportPage<ParkingLotReviewResponse> page);
}
