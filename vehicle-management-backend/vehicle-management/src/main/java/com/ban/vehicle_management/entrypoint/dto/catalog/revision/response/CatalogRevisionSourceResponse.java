package com.ban.vehicle_management.entrypoint.dto.catalog.revision.response;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import java.util.UUID;
public record CatalogRevisionSourceResponse(CatalogRevisionKind kind, UUID sourceId, UUID organizationId, UUID parkingLotId, String name, boolean active) {}
