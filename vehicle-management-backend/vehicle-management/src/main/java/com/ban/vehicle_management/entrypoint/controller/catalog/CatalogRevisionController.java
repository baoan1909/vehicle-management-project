package com.ban.vehicle_management.entrypoint.controller.catalog;
import com.ban.vehicle_management.application.catalog.revision.mapper.CatalogRevisionApiMapper;
import com.ban.vehicle_management.application.catalog.revision.port.in.CatalogRevisionPortIn;
import com.ban.vehicle_management.entrypoint.dto.catalog.revision.request.*;
import com.ban.vehicle_management.entrypoint.dto.catalog.revision.response.*;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/catalog/revisions/{kind}")
public class CatalogRevisionController {
    private final CatalogRevisionPortIn port;
    private final CatalogRevisionApiMapper mapper;
    @GetMapping("/sources")
    public ApiResponse<List<CatalogRevisionSourceResponse>> sources(@PathVariable CatalogRevisionKind kind, @RequestParam(required = false) UUID parkingLotId) {
        return ApiResponse.ok("Cấu hình đang áp dụng", mapper.sources(port.sources(kind, parkingLotId)));
    }
    @GetMapping
    public ApiResponse<List<CatalogRevisionResponse>> list(@PathVariable CatalogRevisionKind kind) {
        return ApiResponse.ok("Bản nháp thay đổi", mapper.responses(port.list(kind)));
    }
    @GetMapping("/{id}")
    public ApiResponse<CatalogRevisionResponse> get(@PathVariable CatalogRevisionKind kind, @PathVariable UUID id) {
        return ApiResponse.ok("Bản nháp thay đổi", mapper.response(port.get(kind, id)));
    }
    @PostMapping
    public ApiResponse<CatalogRevisionResponse> create(@PathVariable CatalogRevisionKind kind, @Valid @RequestBody CreateCatalogRevisionRequest request) {
        return ApiResponse.ok("Đã tạo hoặc mở bản nháp hiện có", mapper.response(port.create(kind, request.sourceId(), request.parkingLotId())));
    }
    @PutMapping("/{id}")
    public ApiResponse<CatalogRevisionResponse> save(@PathVariable CatalogRevisionKind kind, @PathVariable UUID id,
            @RequestParam(required = false) UUID parkingLotId, @Valid @RequestBody UpdateCatalogRevisionRequest request) {
        return ApiResponse.ok("Đã lưu bản nháp; bản đang áp dụng được giữ nguyên", mapper.response(port.save(kind, id, parkingLotId, mapper.command(request))));
    }
    @PostMapping("/{id}/{action:submit|publish|reject|cancel}")
    public ApiResponse<CatalogRevisionResponse> transition(@PathVariable CatalogRevisionKind kind, @PathVariable UUID id, @PathVariable String action,
            @RequestParam(required = false) UUID parkingLotId, @Valid @RequestBody ReviewCatalogRevisionRequest request) {
        return ApiResponse.ok("Đã cập nhật bản nháp", mapper.response(port.transition(kind, id, parkingLotId, action, mapper.command(request))));
    }
}
