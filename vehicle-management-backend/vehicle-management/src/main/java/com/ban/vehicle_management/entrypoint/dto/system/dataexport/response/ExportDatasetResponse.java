package com.ban.vehicle_management.entrypoint.dto.system.dataexport.response;

import java.util.List;

public record ExportDatasetResponse(String id, String title, String path, String method, String scopeField, List<Column> columns) {
    public record Column(String key, String label) { }
}
