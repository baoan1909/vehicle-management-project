package com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response;

import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceStatus;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SubscriptionSpaceOptionResponse {
    private UUID parkingSpaceId;
    private String code;
    private ParkingSpaceStatus status;
    private BigDecimal x;
    private BigDecimal y;
    private BigDecimal width;
    private BigDecimal height;
    private BigDecimal rotation;
    private boolean selected;
    private boolean selectable;
}
