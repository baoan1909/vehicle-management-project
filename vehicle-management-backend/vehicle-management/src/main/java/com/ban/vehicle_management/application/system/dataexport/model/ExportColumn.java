package com.ban.vehicle_management.application.system.dataexport.model;

import java.util.Map;

public record ExportColumn(String key, String label, String path, String type, Map<String, String> labels) {
}
