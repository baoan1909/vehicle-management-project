package com.ban.vehicle_management.application.accesscontrol.subscription.model.result;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SubscriptionRegistrationZone(UUID zoneId, String code, BigDecimal canvasWidth,
        BigDecimal canvasHeight, List<SubscriptionSpaceOption> spaces) {
}
