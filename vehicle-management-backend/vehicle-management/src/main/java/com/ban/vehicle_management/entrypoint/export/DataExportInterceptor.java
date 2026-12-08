package com.ban.vehicle_management.entrypoint.export;

import com.ban.vehicle_management.application.system.dataexport.port.in.DataExportPortIn;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.pattern.PathPatternParser;
import org.springframework.http.server.PathContainer;

@Component
public class DataExportInterceptor implements HandlerInterceptor {
    private final DataExportPortIn portIn;
    private final ObjectMapper mapper;

    public DataExportInterceptor(DataExportPortIn portIn, ObjectMapper mapper) {
        this.portIn = portIn; this.mapper = mapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (request.getParameter("exportDataset") == null && request.getParameter("exportFormat") == null) return true;
        var dataset = portIn.requireDataset(request.getParameter("exportDataset"));
        if (!dataset.method().equals(request.getMethod())) throw new IllegalArgumentException("Phương thức xuất không hợp lệ");
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!new PathPatternParser().parse(dataset.path()).matches(PathContainer.parsePath(path))) {
            throw new IllegalArgumentException("Danh sách xuất không khớp API được phép");
        }
        // Validate before executing a query. The original controller/use case still enforces row-level access.
        portIn.select(dataset, DataExportRequest.selection(request, mapper), java.util.List.of());
        request.setAttribute(DataExportRequest.DATASET_ATTRIBUTE, dataset);
        response.setHeader("Cache-Control", "no-store");
        return true;
    }
}
