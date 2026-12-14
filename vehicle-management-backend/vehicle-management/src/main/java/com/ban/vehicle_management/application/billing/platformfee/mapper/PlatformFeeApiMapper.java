package com.ban.vehicle_management.application.billing.platformfee.mapper;

import com.ban.vehicle_management.application.billing.platformfee.model.result.PlatformFeePageResult;
import com.ban.vehicle_management.application.billing.platformfee.model.result.PlatformFeePreviewResult;
import com.ban.vehicle_management.application.billing.platformfee.model.result.PlatformFeeTypeDetailResult;
import com.ban.vehicle_management.application.billing.platformfee.model.result.PlatformFeeConfigurationResult;
import com.ban.vehicle_management.domain.billing.platformfee.model.PlatformFeeRuleVersion;
import com.ban.vehicle_management.domain.billing.platformfee.model.PlatformFeeType;
import com.ban.vehicle_management.entrypoint.dto.billing.platformfee.request.CreatePlatformFeeTypeRequest;
import com.ban.vehicle_management.entrypoint.dto.billing.platformfee.request.UpdatePlatformFeeTypeRequest;
import com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeePageResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeePreviewResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeeTypeAdminResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeeTypeDetailResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeeVersionAdminResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeeConfigurationResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PlatformFeeApiMapper {

    @Mapping(target = "platformFeeTypeId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "archivedAt", ignore = true)
    @Mapping(target = "archivedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "stackable", source = "stackable")
    PlatformFeeType toDomain(CreatePlatformFeeTypeRequest request);

    @Mapping(target = "platformFeeTypeId", ignore = true)
    @Mapping(target = "feeCode", ignore = true)
    @Mapping(target = "scopeType", ignore = true)
    @Mapping(target = "transactionType", ignore = true)
    @Mapping(target = "calculationType", ignore = true)
    @Mapping(target = "chargedTo", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "archivedAt", ignore = true)
    @Mapping(target = "archivedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "stackable", source = "stackable")
    PlatformFeeType toDraftChanges(UpdatePlatformFeeTypeRequest request);

    PlatformFeeTypeAdminResponse toAdminResponse(PlatformFeeType domain);

    PlatformFeeVersionAdminResponse toVersionResponse(PlatformFeeRuleVersion domain);

    PlatformFeeConfigurationResponse toConfigurationResponse(PlatformFeeConfigurationResult result);

    java.util.List<PlatformFeeVersionAdminResponse> toVersionResponses(
            java.util.List<PlatformFeeRuleVersion> domains);

    default PlatformFeePageResponse toPageResponse(PlatformFeePageResult result) {
        return mapPlatformFeePageResponseTransfer1(result.items().stream().map(this::toAdminResponse).toList(), java.util.Objects.requireNonNull(result));
    }

    default PlatformFeeTypeDetailResponse toDetailResponse(PlatformFeeTypeDetailResult result) {
        return mapPlatformFeeTypeDetailResponseTransfer3(toAdminResponse(result.feeType()), result.effectiveVersion() == null ? null : toVersionResponse(result.effectiveVersion()), result.upcomingVersion() == null ? null : toVersionResponse(result.upcomingVersion()), java.util.Objects.requireNonNull(result), toVersionResponses(result.recentVersions()));
    }

    default PlatformFeePreviewResponse toPreviewResponse(PlatformFeePreviewResult result) {
        return mapPreviewResponse(java.util.Objects.requireNonNull(result), result.feeLines().stream()
                .map(line -> mapPlatformFeePreviewLineResponseTransfer2(java.util.Objects.requireNonNull(line)))
                .toList());
    }

    default boolean mapStackable(Boolean stackable) {
        return stackable == null || stackable;
    }

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "items", source = "value0")
    @org.mapstruct.Mapping(target = "page", source = "source0.page")
    @org.mapstruct.Mapping(target = "size", source = "source0.size")
    @org.mapstruct.Mapping(target = "totalElements", source = "source0.totalElements")
    @org.mapstruct.Mapping(target = "totalPages", source = "source0.totalPages")
    com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeePageResponse mapPlatformFeePageResponseTransfer1(java.util.List<com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeeTypeAdminResponse> value0, com.ban.vehicle_management.application.billing.platformfee.model.result.PlatformFeePageResult source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "feeTypeId", source = "source0.feeTypeId")
    @org.mapstruct.Mapping(target = "ruleVersionId", source = "source0.ruleVersionId")
    @org.mapstruct.Mapping(target = "feeCode", source = "source0.feeCode")
    @org.mapstruct.Mapping(target = "feeName", source = "source0.feeName")
    @org.mapstruct.Mapping(target = "version", source = "source0.version")
    @org.mapstruct.Mapping(target = "feeRate", source = "source0.feeRate")
    @org.mapstruct.Mapping(target = "feeBasis", source = "source0.feeBasis")
    @org.mapstruct.Mapping(target = "chargedTo", source = "source0.chargedTo")
    @org.mapstruct.Mapping(target = "basisAmount", source = "source0.basisAmount")
    @org.mapstruct.Mapping(target = "feeAmount", source = "source0.feeAmount")
    com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeePreviewResponse.PlatformFeePreviewLineResponse mapPlatformFeePreviewLineResponseTransfer2(com.ban.vehicle_management.application.billing.platformfee.model.result.PlatformFeePreviewResult.PlatformFeePreviewLineResult source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "feeType", source = "value0")
    @org.mapstruct.Mapping(target = "effectiveVersion", source = "value1")
    @org.mapstruct.Mapping(target = "upcomingVersion", source = "value2")
    @org.mapstruct.Mapping(target = "totalVersions", source = "source0.totalVersions")
    @org.mapstruct.Mapping(target = "recentVersions", source = "value4")
    com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeeTypeDetailResponse mapPlatformFeeTypeDetailResponseTransfer3(com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeeTypeAdminResponse value0, com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeeVersionAdminResponse value1, com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeeVersionAdminResponse value2, com.ban.vehicle_management.application.billing.platformfee.model.result.PlatformFeeTypeDetailResult source0, java.util.List<com.ban.vehicle_management.entrypoint.dto.billing.platformfee.response.PlatformFeeVersionAdminResponse> value4);

    @org.mapstruct.BeanMapping(ignoreByDefault = true)
    @Mapping(target = "requestedTransactionType", source = "result.requestedTransactionType")
    @Mapping(target = "resolvedScope", source = "result.resolvedScope")
    @Mapping(target = "fallbackApplied", source = "result.fallbackApplied")
    @Mapping(target = "configurationFound", source = "result.configurationFound")
    @Mapping(target = "missingConfigurationReason", source = "result.missingConfigurationReason")
    @Mapping(target = "effectiveAt", source = "result.effectiveAt")
    @Mapping(target = "grossAmount", source = "result.grossAmount")
    @Mapping(target = "customerPaidAmount", source = "result.customerPaidAmount")
    @Mapping(target = "totalFeeAmount", source = "result.totalFeeAmount")
    @Mapping(target = "effectiveTotalRate", source = "result.effectiveTotalRate")
    @Mapping(target = "partnerRemainingAmount", source = "result.partnerRemainingAmount")
    @Mapping(target = "feeLines", source = "feeLines")
    PlatformFeePreviewResponse mapPreviewResponse(PlatformFeePreviewResult result, java.util.List<PlatformFeePreviewResponse.PlatformFeePreviewLineResponse> feeLines);

    PlatformFeePageResponse toExportPageResponse(com.ban.vehicle_management.entrypoint.export.DataExportPage<PlatformFeeTypeAdminResponse> page);
}
