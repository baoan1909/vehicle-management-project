package com.ban.vehicle_management.application.system.dataexport.port.in;

import com.ban.vehicle_management.application.system.dataexport.model.*;
import java.util.List;
import java.util.Map;

public interface DataExportPortIn {
    List<ExportDataset> availableDatasets();
    ExportDataset requireDataset(String id);
    ExportTable select(ExportDataset dataset, ExportSelection selection, List<Map<String, Object>> rows);
    ExportFile write(ExportDataset dataset, ExportSelection selection, ExportTable table);
}
