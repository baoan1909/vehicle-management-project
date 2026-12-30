package com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response;

import java.util.UUID;

public record SubscriptionParkingLocationResponse(
        UUID parkingSpaceId,
        String parkingSpaceCode,
        String parkingLevelName,
        String zoneName
) {
}
