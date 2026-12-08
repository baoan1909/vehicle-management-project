package com.ban.vehicle_management.application.system.dataexport.model;

import java.util.List;

/** An allowlisted read projection, never a database table or client-supplied property selector. */
public record ExportDataset(String id, String title, String path, String method, List<List<String>> permissionGroups,
                            String rowKey, String itemsPath, List<ExportColumn> columns,
                            List<String> filterFields, List<String> screens, String scopeField) {
}
