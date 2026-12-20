package com.ban.vehicle_management.application.accesscontrol.subscription.model.result;

import java.util.List;
import java.time.Instant;
import java.util.UUID;

public record SubscriptionRegistrationSpaces(boolean spaceSelectionRequired, List<SubscriptionRegistrationZone> zones,
        UUID holdId, UUID selectedParkingSpaceId, String selectedParkingSpaceCode, Instant holdExpiresAt) {
    public SubscriptionRegistrationSpaces(boolean spaceSelectionRequired, List<SubscriptionRegistrationZone> zones) {
        this(spaceSelectionRequired, zones, null, null, null, null);
    }
}
