package com.ban.vehicle_management.entrypoint.dto.catalog.revision.request;
import jakarta.validation.constraints.*;
import java.util.Map;
public record UpdateCatalogRevisionRequest(@NotNull @Positive Long expectedRevision, @NotNull Map<String, String> fields) {}
