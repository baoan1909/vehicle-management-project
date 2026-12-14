package com.ban.vehicle_management.entrypoint.dto.catalog.pricerule.request;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ReviewPriceRuleRequest(@NotNull UUID approvalRequestId, @Size(max = 2000) String note) {}
