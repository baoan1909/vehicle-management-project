package com.ban.vehicle_management.entrypoint.dto.catalog.revision.request;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
public record CreateCatalogRevisionRequest(@NotNull UUID sourceId, UUID parkingLotId) {}
