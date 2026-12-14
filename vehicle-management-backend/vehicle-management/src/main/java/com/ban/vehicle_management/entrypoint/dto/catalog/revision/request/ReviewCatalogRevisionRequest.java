package com.ban.vehicle_management.entrypoint.dto.catalog.revision.request;
import jakarta.validation.constraints.*;
public record ReviewCatalogRevisionRequest(@NotNull @Positive Long expectedRevision, @Size(max = 2000) String note) {}
