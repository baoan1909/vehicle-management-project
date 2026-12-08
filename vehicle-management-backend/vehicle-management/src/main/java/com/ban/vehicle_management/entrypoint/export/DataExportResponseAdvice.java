package com.ban.vehicle_management.entrypoint.export;

import com.ban.vehicle_management.application.system.dataexport.model.ExportDataset;
import com.ban.vehicle_management.application.system.dataexport.port.in.DataExportPortIn;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

@RestControllerAdvice
public class DataExportResponseAdvice implements ResponseBodyAdvice<Object> {
    private final DataExportPortIn portIn;
    private final ObjectMapper mapper;
    public DataExportResponseAdvice(DataExportPortIn portIn, ObjectMapper mapper) { this.portIn = portIn; this.mapper = mapper; }

    @Override public boolean supports(MethodParameter type, Class<? extends HttpMessageConverter<?>> converter) { return true; }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter type, MediaType contentType,
                                  Class<? extends HttpMessageConverter<?>> converter, ServerHttpRequest request,
                                  ServerHttpResponse response) {
        if (!(request instanceof ServletServerHttpRequest servlet) || !(body instanceof ApiResponse<?> api) || !api.isSuccess()) return body;
        var httpRequest = servlet.getServletRequest();
        if (!(httpRequest.getAttribute(DataExportRequest.DATASET_ATTRIBUTE) instanceof ExportDataset dataset)) return body;
        Object data = mapper.convertValue(api.getData(), Object.class);
        if (dataset.itemsPath() != null && !dataset.itemsPath().isEmpty()) {
            for (String segment : dataset.itemsPath().split("\\.")) data = data instanceof Map<?, ?> map ? map.get(segment) : null;
        }
        if (!(data instanceof List<?>)) throw new IllegalArgumentException("API không trả về danh sách có thể xuất");
        List<Map<String, Object>> rows = mapper.convertValue(data, new TypeReference<>() { });
        var selection = DataExportRequest.selection(httpRequest, mapper);
        var table = portIn.select(dataset, selection, rows);
        if ("count".equals(selection.format())) return ApiResponse.ok("Đã đếm dữ liệu xuất", Map.of("count", table.rows().size()));
        var file = portIn.write(dataset, selection, table);
        try {
            var raw = ((ServletServerHttpResponse) response).getServletResponse();
            raw.setContentType(file.contentType());
            raw.setHeader("Content-Disposition", "attachment; filename=\"" + file.filename() + "\"; filename*=UTF-8''"
                    + URLEncoder.encode(file.filename(), StandardCharsets.UTF_8).replace("+", "%20"));
            raw.setHeader("X-Export-Row-Count", String.valueOf(file.rowCount()));
            raw.setContentLengthLong(file.bytes().length);
            raw.getOutputStream().write(file.bytes());
            raw.flushBuffer();
            return null;
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Không thể tải file xuất dữ liệu", exception);
        }
    }
}
