package com.ban.vehicle_management.application.catalog.revision.model.result;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import java.util.UUID;
import java.util.Map;
import java.time.Instant;
public record CatalogRevisionResult(UUID revisionId, CatalogRevisionKind kind, UUID sourceId, UUID parkingLotId,
        String sourceName, String state, long revision, Map<String, String> fields, Map<String, String> originalFields,
        UUID requestedBy, UUID approvedBy, Instant createdAt, Instant updatedAt, String note, UUID publishedId, boolean sourceCurrent, boolean canEdit, boolean canPublish) {}
