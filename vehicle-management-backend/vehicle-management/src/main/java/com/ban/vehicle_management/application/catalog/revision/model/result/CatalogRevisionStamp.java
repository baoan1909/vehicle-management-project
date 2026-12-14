package com.ban.vehicle_management.application.catalog.revision.model.result;
import com.ban.vehicle_management.application.catalog.revision.model.command.CatalogRevisionValues;
/** Stable machine snapshot, including audit fields to detect a source changed and restored. */
public record CatalogRevisionStamp(CatalogRevisionValues values, String createdAt, String updatedAt,
        String createdBy, String updatedBy, String status) {}
