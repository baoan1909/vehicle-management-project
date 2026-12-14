package com.ban.vehicle_management.entrypoint.export;

import com.ban.vehicle_management.application.system.dataexport.model.ExportSelection;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

public final class DataExportRequest {
    public static final String DATASET_ATTRIBUTE = DataExportRequest.class.getName() + ".dataset";
    private DataExportRequest() { }

    public static ExportSelection selection(HttpServletRequest request, ObjectMapper mapper) {
        return new ExportSelection(request.getParameter("exportFormat"), request.getParameter("exportScope"),
                read(request, mapper, "exportColumns", new TypeReference<List<String>>() { }, List.of()),
                read(request, mapper, "exportRows", new TypeReference<List<String>>() { }, null),
                read(request, mapper, "exportFilters", new TypeReference<List<ExportSelection.Filter>>() { }, List.of()),
                read(request, mapper, "exportSort", new TypeReference<List<ExportSelection.Order>>() { }, List.of()),
                read(request, mapper, "exportContext", new TypeReference<List<ExportSelection.Filter>>() { }, List.of()));
    }

    private static <T> T read(HttpServletRequest request, ObjectMapper mapper, String key, TypeReference<T> type, T fallback) {
        String value = request.getParameter(key);
        if (value == null) return fallback;
        if (value.length() > 100_000) throw new IllegalArgumentException("Yêu cầu xuất dữ liệu quá lớn");
        try { return mapper.readValue(value, type); }
        catch (java.io.IOException exception) { throw new IllegalArgumentException("Tham số xuất dữ liệu không hợp lệ", exception); }
    }
}
