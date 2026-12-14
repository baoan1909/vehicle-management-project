package com.ban.vehicle_management.application.catalog.revision.model.command;
import java.util.Map;
public record UpdateCatalogRevisionCommand(Long expectedRevision, Map<String, String> fields) {}
