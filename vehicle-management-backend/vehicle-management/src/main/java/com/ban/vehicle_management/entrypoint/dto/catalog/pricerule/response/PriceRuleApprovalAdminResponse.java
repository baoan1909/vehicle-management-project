package com.ban.vehicle_management.entrypoint.dto.catalog.pricerule.response;

import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PriceRuleApprovalAdminResponse {
    private UUID approvalRequestId;
    private UUID priceRuleId;
    private ApprovalRequestStatus status;
    private UUID requestedBy;
    private UUID approvedBy;
    private Instant approvedAt;
    private Instant createdAt;
    private String note;
}
