package com.ban.vehicle_management.application.catalog.pricerule.port.in;

import com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import java.util.List;
import java.util.UUID;

public interface PriceRulePortIn {
    ApprovalRequest submitPriceRule(UUID priceRuleId);
    ApprovalRequest reviewPriceRule(UUID priceRuleId, UUID approvalRequestId, boolean approve, String note);
    List<ApprovalRequest> getPriceRuleApprovals(UUID parkingLotId);
    int initializePriceRuleDrafts(UUID parkingLotId);

    List<PriceRule> getPriceRules(
            UUID parkingLotId,
            UUID pricePlanId,
            UUID vehicleTypeId,
            UUID ticketTypeId,
            Boolean isActive,
            String keyword,
            CatalogLifecycleStatus lifecycleStatus
    );

    PriceRule createPriceRule(PriceRule priceRule);

    PriceRule getPriceRuleById(UUID priceRuleId);

    List<PriceRule> getPriceRules(
            UUID parkingLotId,
            UUID pricePlanId,
            UUID vehicleTypeId,
            UUID ticketTypeId,
            Boolean isActive,
            String keyword
    );

    PriceRule updatePriceRule(UUID priceRuleId, PriceRule priceRule);

    void deletePriceRule(UUID priceRuleId);

    PriceRule activatePriceRule(UUID priceRuleId);
    PriceRule applyRevision(UUID sourceId, PriceRule changes, ApprovalRequest approval);
}
