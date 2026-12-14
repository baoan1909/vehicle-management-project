package com.ban.vehicle_management.entrypoint.controller.ai;

import com.ban.vehicle_management.entrypoint.export.DataExportPagination;
import com.ban.vehicle_management.application.ai.command.ArchiveKnowledgeDocumentCommand;
import com.ban.vehicle_management.application.ai.command.PublishKnowledgeDocumentCommand;
import com.ban.vehicle_management.application.ai.command.ReindexKnowledgeDocumentCommand;
import com.ban.vehicle_management.application.ai.command.RejectKnowledgeDocumentCommand;
import com.ban.vehicle_management.application.ai.mapper.KnowledgeDocumentApiMapper;
import com.ban.vehicle_management.application.ai.port.in.KnowledgeDocumentPortIn;
import com.ban.vehicle_management.domain.ai.knowledge.model.KnowledgeDocument;
import com.ban.vehicle_management.entrypoint.dto.ai.knowledge.response.KnowledgeChunkResponse;
import com.ban.vehicle_management.entrypoint.dto.ai.knowledge.request.UploadKnowledgeDocumentRequest;
import com.ban.vehicle_management.entrypoint.dto.ai.knowledge.request.KnowledgeDocumentFilterRequest;
import com.ban.vehicle_management.entrypoint.dto.ai.knowledge.response.KnowledgeDocumentBlockResponse;
import com.ban.vehicle_management.entrypoint.dto.ai.knowledge.response.KnowledgeDocumentResponse;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import com.ban.vehicle_management.entrypoint.dto.common.PageResponse;
import com.ban.vehicle_management.entrypoint.converter.KnowledgeDocumentUploadConverter;
import com.ban.vehicle_management.entrypoint.policy.EndpointOutcomePolicy;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/ai/knowledge/documents")
public class KnowledgeDocumentController {

    private final KnowledgeDocumentPortIn documentPortIn;
    private final KnowledgeDocumentApiMapper mapper;
    private final KnowledgeDocumentUploadConverter uploadConverter;
    private final EndpointOutcomePolicy endpointOutcomePolicy;

    public KnowledgeDocumentController(
            KnowledgeDocumentPortIn documentPortIn,
            KnowledgeDocumentApiMapper mapper,
            KnowledgeDocumentUploadConverter uploadConverter,
            EndpointOutcomePolicy endpointOutcomePolicy
    ) {
        this.documentPortIn = documentPortIn;
        this.mapper = mapper;
        this.uploadConverter = uploadConverter;
        this.endpointOutcomePolicy = endpointOutcomePolicy;
    }

    @PostMapping("/upload")
    @PreAuthorize("@permissionAuthorizer.hasPermission('AI_KNOWLEDGE_MANAGE_ALL')")
    public ResponseEntity<ApiResponse<KnowledgeDocumentResponse>> upload(
            @RequestParam("sourceId") UUID sourceId,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "idempotencyKey", required = false) String idempotencyKey,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @RequestParam("file") MultipartFile file
    ) {
        var result = documentPortIn.uploadDocument(uploadConverter.convert(
                sourceId, title, idempotencyKey, idempotencyKeyHeader, file));
        KnowledgeDocumentResponse response = mapper.toResponse(result.document());
        return endpointOutcomePolicy.acceptedOrOk(
                result.created(), response,
                "Tải lên tài liệu thành công, đang chờ xử lý",
                "Tài liệu đã tồn tại trong hệ thống");
    }

    @GetMapping
    @PreAuthorize("@permissionAuthorizer.hasPermission('AI_KNOWLEDGE_READ_ALL')")
    public ResponseEntity<ApiResponse<PageResponse<KnowledgeDocumentResponse>>> list(
            @ModelAttribute KnowledgeDocumentFilterRequest filter,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy danh sách tài liệu thành công",
                mapper.toPageResponse(DataExportPagination.pages(pageable, next -> documentPortIn.listDocuments(mapper.toQuery(filter), next)))
        ));
    }

    @GetMapping("/{documentId}")
    @PreAuthorize("@permissionAuthorizer.hasPermission('AI_KNOWLEDGE_READ_ALL')")
    public ResponseEntity<ApiResponse<KnowledgeDocumentResponse>> detail(@PathVariable UUID documentId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy thông tin tài liệu thành công",
                mapper.toResponse(documentPortIn.documentDetail(documentId))
        ));
    }

    @GetMapping("/{documentId}/blocks")
    @PreAuthorize("@permissionAuthorizer.hasPermission('AI_KNOWLEDGE_READ_ALL')")
    public ResponseEntity<ApiResponse<List<KnowledgeDocumentBlockResponse>>> blocks(
            @PathVariable UUID documentId,
            @RequestParam("documentVersion") int documentVersion
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy danh sách khối văn bản thành công",
                mapper.toBlockResponses(documentPortIn.documentBlocks(documentId, documentVersion))
        ));
    }

    @GetMapping("/{documentId}/chunks")
    @PreAuthorize("@permissionAuthorizer.hasPermission('AI_KNOWLEDGE_READ_ALL')")
    public ResponseEntity<ApiResponse<List<KnowledgeChunkResponse>>> chunks(
            @PathVariable UUID documentId,
            @RequestParam("documentVersion") int documentVersion
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Lấy danh sách đoạn chỉ mục thành công",
                mapper.toChunkResponses(documentPortIn.documentChunks(documentId, documentVersion))
        ));
    }

    @PostMapping("/{documentId}/publish")
    @PreAuthorize("@permissionAuthorizer.hasPermission('AI_KNOWLEDGE_APPROVE_ALL')")
    public ResponseEntity<ApiResponse<KnowledgeDocumentResponse>> publish(@PathVariable UUID documentId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Duyệt tài liệu thành công",
                mapper.toResponse(documentPortIn.publishDocument(mapper.toPublishCommand(documentId)))
        ));
    }

    @PostMapping("/{documentId}/reject")
    @PreAuthorize("@permissionAuthorizer.hasPermission('AI_KNOWLEDGE_APPROVE_ALL')")
    public ResponseEntity<ApiResponse<KnowledgeDocumentResponse>> reject(@PathVariable UUID documentId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Từ chối tài liệu thành công",
                mapper.toResponse(documentPortIn.rejectDocument(mapper.toRejectCommand(documentId)))
        ));
    }

    @PostMapping("/{documentId}/archive")
    @PreAuthorize("@permissionAuthorizer.hasPermission('AI_KNOWLEDGE_APPROVE_ALL')")
    public ResponseEntity<ApiResponse<KnowledgeDocumentResponse>> archive(@PathVariable UUID documentId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Lưu trữ tài liệu thành công",
                mapper.toResponse(documentPortIn.archiveDocument(mapper.toArchiveCommand(documentId)))
        ));
    }

    @PostMapping("/{documentId}/reindex")
    @PreAuthorize("@permissionAuthorizer.hasPermission('AI_KNOWLEDGE_REINDEX_ALL')")
    public ResponseEntity<ApiResponse<KnowledgeDocumentResponse>> reindex(
            @PathVariable UUID documentId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        KnowledgeDocument reindexed = documentPortIn.reindexDocument(
                mapper.toReindexCommand(documentId, idempotencyKey));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.ok(
                "Yêu cầu lập chỉ mục lại đã được chấp nhận",
                mapper.toResponse(reindexed)));
    }
}
