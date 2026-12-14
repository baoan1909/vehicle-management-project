package com.ban.vehicle_management.application.catalog.revision.model.result;
import com.ban.vehicle_management.application.catalog.revision.model.command.CatalogRevisionValues;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import java.util.UUID;
public record CatalogRevisionSource(CatalogRevisionKind kind, UUID sourceId, UUID organizationId, UUID parkingLotId,
        String name, String fingerprint, CatalogRevisionValues values, boolean active) {}
