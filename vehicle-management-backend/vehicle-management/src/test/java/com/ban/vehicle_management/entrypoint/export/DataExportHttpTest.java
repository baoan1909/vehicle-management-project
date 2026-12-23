package com.ban.vehicle_management.entrypoint.export;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.system.dataexport.model.ExportColumn;
import com.ban.vehicle_management.application.system.dataexport.model.ExportDataset;
import com.ban.vehicle_management.application.system.dataexport.usecase.DataExportUseCaseImpl;
import com.ban.vehicle_management.infrastructure.dataexport.DataExportCatalogAdapter;
import com.ban.vehicle_management.infrastructure.dataexport.DataExportWriterAdapter;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DataExportHttpTest {
    final CurrentAccountPortIn account = mock(CurrentAccountPortIn.class);
    final ReadController controller = new ReadController();
    MockMvc mvc;

    @BeforeEach void setup() {
        var mapper = JsonMapper.builder().findAndAddModules().build();
        var dataset = new ExportDataset("example", "Danh sách", "/api/example", "GET", List.of(List.of("READ")),
                "id", "", List.of(new ExportColumn("code", "Mã", "code", "text", null)), List.of(), List.of(), null);
        var useCase = new DataExportUseCaseImpl(account, () -> List.of(dataset), new DataExportWriterAdapter(), (id, rows, context) -> rows);
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new DataExportResponseAdvice(useCase, mapper), new Errors())
                .addInterceptors(new DataExportInterceptor(useCase, mapper)).build();
        when(account.hasPermission("READ")).thenReturn(true);
    }

    @Test void realHttpResponseDownloadsBinaryInsteadOfJsonOrBase64() throws Exception {
        for (String format : List.of("excel", "csv", "pdf")) {
            var response = mvc.perform(get("/api/example").param("exportDataset", "example").param("exportFormat", format)
                            .param("exportScope", "page").param("exportColumns", "[\"code\"]").param("exportRows", "[\"1\"]"))
                    .andExpect(status().isOk()).andExpect(header().string("X-Export-Row-Count", "1"))
                    .andExpect(header().exists("Content-Disposition")).andReturn().getResponse();
            byte[] bytes = response.getContentAsByteArray();
            assertTrue(bytes.length > 10);
            if (format.equals("excel")) { assertEquals('P', bytes[0]); assertEquals('K', bytes[1]); }
            if (format.equals("pdf")) assertEquals('%', bytes[0]);
            if (format.equals("csv")) assertTrue(response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8).contains("0001"));
        }
    }

    @Test void countAndOrdinaryJsonResponsesStayJson() throws Exception {
        mvc.perform(get("/api/example")).andExpect(status().isOk()).andExpect(jsonPath("$.data[0].code").value("0001"));
        mvc.perform(get("/api/example").param("exportDataset", "example").param("exportFormat", "count")
                .param("exportScope", "all").param("exportColumns", "[\"code\"]"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.count").value(1));
    }

    @Test void unauthorizedReadAndSpoofedEndpointNeverExecuteTheListQuery() throws Exception {
        when(account.hasPermission("READ")).thenReturn(false);
        mvc.perform(get("/api/example").param("exportDataset", "example").param("exportFormat", "csv"))
                .andExpect(status().isForbidden());
        assertEquals(0, controller.calls.get());
        when(account.hasPermission("READ")).thenReturn(true);
        mvc.perform(get("/api/other").param("exportDataset", "example").param("exportFormat", "csv"))
                .andExpect(status().isBadRequest());
        assertEquals(0, controller.calls.get());
    }

    @Test void allCannotBypassTheOriginalParkingLotGuard() throws Exception {
        mvc.perform(get("/api/example").param("lotId", "other-lot").param("exportDataset", "example")
                .param("exportFormat", "csv").param("exportScope", "all").param("exportColumns", "[\"code\"]"))
                .andExpect(status().isForbidden());
    }

    @Test void catalogCoversExactly31ScreensAndContainsNoDuplicateColumns() throws Exception {
        var catalog = new DataExportCatalogAdapter(JsonMapper.builder().findAndAddModules().build(), matrix());
        assertEquals(31, catalog.datasets().stream().flatMap(dataset -> dataset.screens().stream()).distinct().count());
        catalog.datasets().forEach(dataset -> {
            assertFalse(dataset.columns().isEmpty(), dataset.id());
            assertEquals(dataset.columns().size(), dataset.columns().stream().map(ExportColumn::key).distinct().count(), dataset.id());
            assertTrue(dataset.path().startsWith("/api/"), dataset.id());
        });
    }

    @Test void shiftScheduleExportsMatchCurrentWorkspacesAndRejectRetiredDataset() throws Exception {
        var catalog = new DataExportCatalogAdapter(JsonMapper.builder().findAndAddModules().build(), matrix());
        var scheduleDatasets = catalog.datasets().stream()
                .filter(dataset -> dataset.screens().contains("/admin/shifts"))
                .map(ExportDataset::id)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(java.util.Set.of("shifts", "shift-assignments", "own-shift-assignments",
                "shift-templates", "parking-assignments"), scheduleDatasets);

        var useCase = new DataExportUseCaseImpl(account, catalog, new DataExportWriterAdapter(),
                (id, rows, context) -> rows);
        assertThrows(IllegalArgumentException.class, () -> useCase.requireDataset("roster-rules"));
    }

    @Test void everyExportDefinitionTargetsAnExistingReadEndpoint() throws Exception {
        var scanner = new org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new org.springframework.core.type.filter.AnnotationTypeFilter(RestController.class));
        java.util.Set<String> paths = new java.util.HashSet<>();
        for (var bean : scanner.findCandidateComponents("com.ban.vehicle_management.entrypoint.controller")) {
            Class<?> controller = Class.forName(bean.getBeanClassName());
            var base = controller.getAnnotation(RequestMapping.class);
            String[] bases = base == null ? new String[]{""} : base.value().length > 0 ? base.value() : base.path();
            if (bases.length == 0) bases = new String[]{""};
            for (var method : controller.getDeclaredMethods()) {
                var get = method.getAnnotation(GetMapping.class);
                var post = method.getAnnotation(PostMapping.class);
                if (get == null && post == null) continue;
                String verb = get != null ? "GET" : "POST";
                String[] suffixes = get != null ? (get.value().length > 0 ? get.value() : get.path())
                        : (post.value().length > 0 ? post.value() : post.path());
                if (suffixes.length == 0) suffixes = new String[]{""};
                for (String prefix : bases) for (String suffix : suffixes) paths.add(verb + " " + (prefix + suffix).replaceAll("\\{[^}]+}", "{}"));
            }
        }
        var catalog = new DataExportCatalogAdapter(JsonMapper.builder().findAndAddModules().build(), matrix());
        catalog.datasets().forEach(dataset -> assertTrue(paths.contains(dataset.method() + " " + dataset.path().replaceAll("\\{[^}]+}", "{}")), dataset.id() + " -> " + dataset.path()));
    }

    private com.ban.vehicle_management.infrastructure.dataexport.PermissionMatrixExportAdapter matrix() throws Exception {
        var repository = mock(com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.PermissionRepository.class);
        when(repository.findAll()).thenReturn(List.of());
        return new com.ban.vehicle_management.infrastructure.dataexport.PermissionMatrixExportAdapter(repository,
                mock(com.ban.vehicle_management.application.iam.permission.port.in.PermissionPortIn.class), account,
                JsonMapper.builder().findAndAddModules().build());
    }

    @RestController static class ReadController {
        final AtomicInteger calls = new AtomicInteger();
        @GetMapping("/api/example") ApiResponse<?> read(@RequestParam(required = false) String lotId) {
            calls.incrementAndGet();
            if ("other-lot".equals(lotId)) throw new AccessDeniedException("outside scope");
            return ApiResponse.ok("ok", List.of(Map.of("id", "1", "code", "0001", "secret", "never exported")));
        }
        @GetMapping("/api/other") ApiResponse<?> other() { calls.incrementAndGet(); return ApiResponse.ok("ok", List.of()); }
    }
    @RestControllerAdvice static class Errors {
        @ResponseStatus(HttpStatus.FORBIDDEN) @ExceptionHandler(AccessDeniedException.class) ApiResponse<?> denied() { return ApiResponse.fail("denied"); }
        @ResponseStatus(HttpStatus.BAD_REQUEST) @ExceptionHandler(IllegalArgumentException.class) ApiResponse<?> invalid() { return ApiResponse.fail("invalid"); }
    }
}
