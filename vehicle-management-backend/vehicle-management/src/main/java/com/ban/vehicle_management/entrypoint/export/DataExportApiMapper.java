package com.ban.vehicle_management.entrypoint.export;

import com.ban.vehicle_management.application.system.dataexport.model.ExportDataset;
import com.ban.vehicle_management.entrypoint.dto.system.dataexport.response.ExportDatasetResponse;
import java.util.List;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface DataExportApiMapper {
    ExportDatasetResponse toResponse(ExportDataset dataset);
    List<ExportDatasetResponse> toResponses(List<ExportDataset> datasets);
}
