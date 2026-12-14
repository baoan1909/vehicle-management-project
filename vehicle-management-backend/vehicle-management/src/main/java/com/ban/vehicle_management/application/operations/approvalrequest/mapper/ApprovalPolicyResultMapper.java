package com.ban.vehicle_management.application.operations.approvalrequest.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ApprovalPolicyResultMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "customerAutoApproveEnabled", source = "source0.autoApproveEnabled")
    @Mapping(target = "customerEffectiveFrom", source = "source0.effectiveFrom")
    @Mapping(target = "partnerAutoApproveEnabled", source = "source1.autoApproveEnabled")
    @Mapping(target = "partnerEffectiveFrom", source = "source1.effectiveFrom")
    @Mapping(target = "avatarAutoApproveEnabled", source = "source2.autoApproveEnabled")
    @Mapping(target = "avatarEffectiveFrom", source = "source2.effectiveFrom")
    com.ban.vehicle_management.application.operations.approvalrequest.model.result.OnboardingApprovalPoliciesResult toOnboardingApprovalPoliciesResult(com.ban.vehicle_management.domain.operations.approvalrequest.model.OnboardingApprovalPolicy source0, com.ban.vehicle_management.domain.operations.approvalrequest.model.OnboardingApprovalPolicy source1, com.ban.vehicle_management.domain.operations.approvalrequest.model.AvatarApprovalPolicy source2);
}
