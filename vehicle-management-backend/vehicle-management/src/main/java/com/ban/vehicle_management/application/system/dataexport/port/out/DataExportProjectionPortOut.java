package com.ban.vehicle_management.application.system.dataexport.port.out;

import java.util.List;
import java.util.Map;
import com.ban.vehicle_management.application.system.dataexport.model.ExportSelection;

public interface DataExportProjectionPortOut {
    List<Map<String, Object>> enrich(String datasetId, List<Map<String, Object>> scopedRows, List<ExportSelection.Filter> context);
}
