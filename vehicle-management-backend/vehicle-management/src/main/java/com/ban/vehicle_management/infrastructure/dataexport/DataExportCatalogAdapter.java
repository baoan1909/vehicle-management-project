package com.ban.vehicle_management.infrastructure.dataexport;

import com.ban.vehicle_management.application.system.dataexport.model.ExportDataset;
import com.ban.vehicle_management.application.system.dataexport.model.ExportColumn;
import com.ban.vehicle_management.application.system.dataexport.port.out.DataExportCatalogPortOut;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class DataExportCatalogAdapter implements DataExportCatalogPortOut {
    private final List<ExportDataset> datasets;
    private final PermissionMatrixExportAdapter matrix;

    public DataExportCatalogAdapter(ObjectMapper objectMapper, PermissionMatrixExportAdapter matrix) throws IOException {
        this.matrix = matrix;
        try (var input = new ClassPathResource("exports/list-exports.json").getInputStream()) {
            CatalogDocument document = objectMapper.readValue(input, CatalogDocument.class);
            datasets = document.datasets().stream().map(dataset -> new ExportDataset(dataset.id(), dataset.title(),
                    dataset.path(), dataset.method(), dataset.permissionGroups(), dataset.rowKey(), dataset.itemsPath(),
                    dataset.columns().stream().map(column -> new ExportColumn(column.key(), column.label(), column.path(),
                            column.type(), column.labels() != null ? column.labels() : "enum".equals(column.type()) ? document.enumLabels() : null)).toList(),
                    dataset.filterFields(), dataset.screens(), dataset.scopeField())).toList();
        }
        if (datasets.stream().map(ExportDataset::id).distinct().count() != datasets.size()) {
            throw new IllegalStateException("Duplicate export dataset");
        }
    }

    @Override
    public List<ExportDataset> datasets() {
        return datasets.stream().map(dataset -> !"role-permissions".equals(dataset.id()) ? dataset : new ExportDataset(
                dataset.id(), dataset.title(), dataset.path(), dataset.method(), dataset.permissionGroups(), "moduleKey",
                dataset.itemsPath(), matrix.columns(), List.of("scope", "moduleLabel", "moduleKey"), dataset.screens(), dataset.scopeField())).toList();
    }

    private record CatalogDocument(Map<String, String> enumLabels, List<ExportDataset> datasets) { }
}
