package com.ban.vehicle_management.infrastructure.persistence.database.projection.accesscontrol;

import java.util.UUID;

public interface SubscriptionParkingLocationProjection {
    UUID getSubscriptionId();
    UUID getParkingSpaceId();
    String getParkingSpaceCode();
    String getParkingLevelName();
    String getZoneName();
}
