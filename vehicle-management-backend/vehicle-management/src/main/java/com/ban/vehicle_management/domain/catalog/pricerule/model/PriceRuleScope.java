package com.ban.vehicle_management.domain.catalog.pricerule.model;

import java.util.UUID;

public record PriceRuleScope(UUID organizationId, UUID parkingLotId) {}
