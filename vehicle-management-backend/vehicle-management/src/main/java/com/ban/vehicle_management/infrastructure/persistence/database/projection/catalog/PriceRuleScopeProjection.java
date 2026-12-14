package com.ban.vehicle_management.infrastructure.persistence.database.projection.catalog;

import java.util.UUID;

public interface PriceRuleScopeProjection {
    UUID getOrganizationId();
    UUID getParkingLotId();
}
