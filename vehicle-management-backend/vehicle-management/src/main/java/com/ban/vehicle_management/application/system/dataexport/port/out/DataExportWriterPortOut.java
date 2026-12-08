package com.ban.vehicle_management.application.system.dataexport.port.out;

import com.ban.vehicle_management.application.system.dataexport.model.*;

public interface DataExportWriterPortOut {
    ExportFile write(String datasetId, String format, ExportTable table);
}
