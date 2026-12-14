package com.ban.vehicle_management.application.catalog.pricerule.mapper;

import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.entrypoint.dto.catalog.pricerule.response.PriceRuleApprovalAdminResponse;
import com.ban.vehicle_management.entrypoint.dto.catalog.pricerule.request.CreatePriceRuleRequest;
import com.ban.vehicle_management.entrypoint.dto.catalog.pricerule.request.UpdatePriceRuleRequest;
import com.ban.vehicle_management.entrypoint.dto.catalog.pricerule.response.InitializePriceRuleDraftsResponse;
import com.ban.vehicle_management.entrypoint.dto.catalog.pricerule.response.PriceRuleAdminResponse;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.time.Instant;
import java.util.List;
import com.ban.vehicle_management.entrypoint.dto.catalog.pricerule.response.PriceRuleUserResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PriceRuleApiMapper {
    @Mapping(target = "priceRuleId", source = "targetId")
    PriceRuleApprovalAdminResponse toApprovalAdminResponse(ApprovalRequest approval);
    List<PriceRuleApprovalAdminResponse> toApprovalAdminResponses(List<ApprovalRequest> approvals);

    @Mapping(target = "priceRuleId", ignore = true)
    @Mapping(target = "organizationId", ignore = true)
    @Mapping(target = "isActive", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    PriceRule toDomain(CreatePriceRuleRequest request);

    @Mapping(target = "priceRuleId", ignore = true)
    @Mapping(target = "organizationId", ignore = true)
    @Mapping(target = "parkingLotId", ignore = true)
    @Mapping(target = "pricePlanId", ignore = true)
    @Mapping(target = "isActive", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    PriceRule toDomain(UpdatePriceRuleRequest request);

    PriceRuleAdminResponse toAdminResponse(PriceRule priceRule);

    List<PriceRuleUserResponse> toUserResponses(List<PriceRule> items);

    List<PriceRuleAdminResponse> toAdminResponses(List<PriceRule> priceRules);

    default InitializePriceRuleDraftsResponse toInitializeDraftsResponse(int createdCount) {
        return new InitializePriceRuleDraftsResponse(createdCount, createdCount == 0);
    }

}
