package com.ban.vehicle_management.application.catalog.pricerule.port.out;

import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface PriceRuleApprovalPortOut {
    String REQUEST_TYPE = "PRICE_RULE_PUBLICATION";
    Optional<ApprovalRequest> findLatest(UUID priceRuleId);
    List<ApprovalRequest> findLatestForRules(Set<UUID> priceRuleIds);
    ApprovalRequest save(ApprovalRequest request);
}
