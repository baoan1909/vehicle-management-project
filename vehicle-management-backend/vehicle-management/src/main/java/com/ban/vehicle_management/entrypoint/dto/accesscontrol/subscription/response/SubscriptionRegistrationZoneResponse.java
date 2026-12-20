package com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SubscriptionRegistrationZoneResponse {
    private UUID zoneId;
    private String code;
    private BigDecimal canvasWidth;
    private BigDecimal canvasHeight;
    private List<SubscriptionSpaceOptionResponse> spaces;
}
