package com.ban.vehicle_management.application.system.dataexport.port.out;

import com.ban.vehicle_management.application.system.dataexport.model.ExportDataset;
import java.util.List;

public interface DataExportCatalogPortOut {
    List<ExportDataset> datasets();
}
