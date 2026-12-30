package com.ban.vehicle_management.domain.accesscontrol.subscription.model;

import java.util.UUID;

/** Read-only location of the physical space allocated to a subscription. */
public record SubscriptionParkingLocation(
        UUID parkingSpaceId,
        String parkingSpaceCode,
        String parkingLevelName,
        String zoneName
) {
}
