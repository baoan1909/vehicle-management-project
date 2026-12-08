package com.ban.vehicle_management.application.system.dataexport.model;

import java.util.List;

public record ExportTable(String title, List<ExportColumn> columns, List<List<Object>> rows) {
}
