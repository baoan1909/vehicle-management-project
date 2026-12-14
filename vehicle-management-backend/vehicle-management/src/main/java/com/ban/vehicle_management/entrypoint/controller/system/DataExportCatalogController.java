package com.ban.vehicle_management.entrypoint.controller.system;

import com.ban.vehicle_management.entrypoint.dto.system.dataexport.response.ExportDatasetResponse;
import com.ban.vehicle_management.entrypoint.export.DataExportApiMapper;
import com.ban.vehicle_management.application.system.dataexport.port.in.DataExportPortIn;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/data-exports")
public class DataExportCatalogController {
    private final DataExportPortIn portIn;
    private final DataExportApiMapper mapper;
    public DataExportCatalogController(DataExportPortIn portIn, DataExportApiMapper mapper) { this.portIn = portIn; this.mapper = mapper; }
    @GetMapping("/catalog")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<ExportDatasetResponse>> catalog() {
        return ApiResponse.ok("Danh sách dữ liệu được phép xuất", mapper.toResponses(portIn.availableDatasets()));
    }
}
