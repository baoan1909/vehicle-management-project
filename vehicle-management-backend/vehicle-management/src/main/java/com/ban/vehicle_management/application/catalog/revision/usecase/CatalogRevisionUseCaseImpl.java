package com.ban.vehicle_management.application.catalog.revision.usecase;

import com.ban.vehicle_management.application.catalog.revision.port.in.CatalogRevisionPortIn;
import com.ban.vehicle_management.application.catalog.revision.port.out.CatalogRevisionPortOut;
import com.ban.vehicle_management.application.catalog.revision.model.command.*;
import com.ban.vehicle_management.application.catalog.revision.model.result.*;
import com.ban.vehicle_management.application.catalog.revision.mapper.CatalogRevisionTransferMapper;
import com.ban.vehicle_management.application.catalog.revision.service.*;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.domain.catalog.revision.policy.CatalogRevisionPolicy;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.exception.*;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogRevisionUseCaseImpl implements CatalogRevisionPortIn {
    private final CatalogRevisionPortOut port;
    private final CatalogRevisionCatalogService catalog;
    private final CatalogRevisionCodec codec;
    private final CatalogRevisionTransferMapper mapper;
    private final CurrentAccountPortIn account;

    @Override @Transactional(readOnly = true)
    public List<CatalogRevisionSource> sources(CatalogRevisionKind kind, UUID parkingLotId) {
        return catalog.sources(kind, parkingLotId);
    }

    @Override @Transactional(readOnly = true)
    public List<CatalogRevisionResult> list(CatalogRevisionKind kind) {
        account.requirePermission(kind.readPermission());
        List<CatalogRevisionResult> results = new ArrayList<>();
        for (ApprovalRequest request : port.findAll(kind.targetTable())) {
            try { results.add(result(request, catalog.load(kind, request.getTargetId(), context(request), false))); }
            catch (org.springframework.security.access.AccessDeniedException | NotFoundException ignored) {
                // A request never grants access beyond the current source scope.
            }
        }
        return results;
    }

    @Override @Transactional(readOnly = true)
    public CatalogRevisionResult get(CatalogRevisionKind kind, UUID id) {
        account.requirePermission(kind.readPermission());
        ApprovalRequest request = port.findById(id, kind.targetTable()).orElseThrow(this::missing);
        return result(request, catalog.load(kind, request.getTargetId(), context(request), false));
    }

    @Override @Transactional
    public CatalogRevisionResult create(CatalogRevisionKind kind, UUID sourceId, UUID parkingLotId) {
        account.requirePermission(kind.createPermission());
        CatalogRevisionSource source = catalog.load(kind, sourceId, parkingLotId, true);
        requireActive(source);
        Optional<ApprovalRequest> pending = port.findPending(sourceId, kind.targetTable());
        if (pending.isPresent()) return result(pending.get(), source);
        ApprovalRequest request = new ApprovalRequest();
        request.setApprovalRequestId(UUID.randomUUID());
        request.setRequestType(CatalogRevisionPolicy.REQUEST_TYPE);
        request.setTargetSchema("catalog");
        request.setTargetTable(kind.targetTable());
        request.setTargetId(sourceId);
        request.setStatus(ApprovalRequestStatus.PENDING);
        request.setRequestedBy(account.getCurrentAccountIdOrThrow());
        Map<String, String> data = new HashMap<>();
        String fields = codec.json(codec.fields(source.values()));
        data.put("fields", fields);
        data.put("originalFields", fields);
        data.put("fingerprint", source.fingerprint());
        data.put("sourceName", source.name());
        data.put("phase", "DRAFT");
        data.put("revision", "1");
        UUID context = parkingLotId == null ? source.parkingLotId() : parkingLotId;
        if (context != null) data.put("parkingLotId", context.toString());
        request.setRequestData(data);
        return result(port.save(request), source);
    }

    @Override @Transactional
    public CatalogRevisionResult save(CatalogRevisionKind kind, UUID id, UUID parkingLotId, UpdateCatalogRevisionCommand command) {
        Locked locked = lock(kind, id, parkingLotId, command.expectedRevision());
        ApprovalRequest request = locked.request();
        requireOpen(request);
        requireSourceCurrent(request, locked.source());
        if (command.fields() == null || !kind.editableFields().containsAll(command.fields().keySet())) {
            throw new BadRequestException("Chỉ được sửa các trường cấu hình cho phép; không được đổi phạm vi hoặc trạng thái.");
        }
        Map<String, String> fields = codec.parse(request.getRequestData().get("fields"));
        fields.putAll(command.fields());
        CatalogRevisionValues values = catalog.validate(kind, fields);
        Map<String, String> data = new HashMap<>(request.getRequestData());
        data.put("fields", codec.json(codec.fields(values)));
        advance(request, data);
        return result(port.save(request), locked.source());
    }

    @Override @Transactional
    public CatalogRevisionResult transition(CatalogRevisionKind kind, UUID id, UUID parkingLotId, String action, ReviewCatalogRevisionCommand command) {
        Locked locked = lock(kind, id, parkingLotId, command.expectedRevision());
        ApprovalRequest request = locked.request();
        CatalogRevisionSource source = locked.source();
        requireOpen(request);
        Map<String, String> data = new HashMap<>(request.getRequestData());
        switch (action) {
            case "submit" -> {
                requireSourceCurrent(request, source);
                if (!"DRAFT".equals(CatalogRevisionPolicy.phase(request))) throw new ConflictException("Bản nháp đã được gửi duyệt.");
                catalog.validate(kind, codec.parse(data.get("fields")));
                data.put("phase", "PENDING");
            }
            case "publish" -> {
                catalog.requirePublisher(kind, source.sourceId(), parkingLotId);
                if (!"PENDING".equals(CatalogRevisionPolicy.phase(request))) throw new ConflictException("Cần gửi bản nháp để duyệt trước khi xuất bản.");
                requireSourceCurrent(request, source);
                CatalogRevisionValues values = catalog.validate(kind, codec.parse(data.get("fields")));
                UUID publishedId = catalog.publish(source, values, request);
                request.setStatus(ApprovalRequestStatus.APPROVED);
                request.setApprovedBy(account.getCurrentAccountIdOrThrow());
                request.setApprovedAt(Instant.now());
                request.setDecisionData(Map.of("publishedId", publishedId.toString()));
            }
            case "reject" -> {
                catalog.requirePublisher(kind, source.sourceId(), parkingLotId);
                if (!"PENDING".equals(CatalogRevisionPolicy.phase(request))) throw new ConflictException("Bản nháp chưa gửi duyệt.");
                if (command.note() == null || command.note().isBlank()) throw new BadRequestException("Vui lòng nhập lý do từ chối.");
                request.setStatus(ApprovalRequestStatus.REJECTED);
                request.setApprovedBy(account.getCurrentAccountIdOrThrow());
                request.setApprovedAt(Instant.now());
            }
            case "cancel" -> request.setStatus(ApprovalRequestStatus.CANCELLED);
            default -> throw new BadRequestException("Thao tác không hợp lệ.");
        }
        mapper.applyReviewNote(command, request);
        advance(request, data);
        return result(port.save(request), source);
    }

    private Locked lock(CatalogRevisionKind kind, UUID id, UUID parkingLotId, Long expectedRevision) {
        account.requirePermission(kind.updatePermission());
        account.requirePermission(kind.readPermission());
        UUID targetId = port.findTargetId(id, kind.targetTable()).orElseThrow(this::missing);
        // Scalar lookup does not populate the persistence context. Lock the source first,
        // then load the approval row so a concurrent save cannot leave a cached stale revision.
        CatalogRevisionSource source = catalog.load(kind, targetId, parkingLotId, true);
        ApprovalRequest request = port.findByIdForUpdate(id, kind.targetTable()).orElseThrow(this::missing);
        if (!targetId.equals(request.getTargetId()) || (context(request) != null && !context(request).equals(parkingLotId))) {
            throw new ConflictException("Phạm vi bản nháp đã thay đổi. Hãy tải lại.");
        }
        CatalogRevisionPolicy.requireCurrent(request, expectedRevision);
        return new Locked(request, source);
    }
    private CatalogRevisionResult result(ApprovalRequest request, CatalogRevisionSource source) {
        Map<String, String> data = request.getRequestData();
        UUID publishedId = request.getDecisionData() == null ? null : UUID.fromString(request.getDecisionData().get("publishedId"));
        return mapper.result(request, source, CatalogRevisionPolicy.phase(request), CatalogRevisionPolicy.version(request),
                editable(source.kind(), codec.parse(data.get("fields"))), editable(source.kind(), codec.parse(data.get("originalFields"))),
                publishedId, current(request, source), context(request), catalog.canWrite(source.kind()), catalog.canPublish(source.kind()));
    }
    private Map<String, String> editable(CatalogRevisionKind kind, Map<String, String> fields) {
        fields.keySet().retainAll(kind.editableFields());
        return fields;
    }
    private void advance(ApprovalRequest request, Map<String, String> data) {
        data.put("revision", Long.toString(CatalogRevisionPolicy.version(request) + 1));
        request.setRequestData(data);
    }
    private void requireOpen(ApprovalRequest request) {
        if (request.getStatus() != ApprovalRequestStatus.PENDING) throw new ConflictException("Bản nháp đã kết thúc. Hãy tạo bản nháp mới.");
    }
    private void requireActive(CatalogRevisionSource source) {
        if (!source.active()) throw new ConflictException("Chỉ tạo bản nháp từ mục đang áp dụng.");
    }
    private boolean current(ApprovalRequest request, CatalogRevisionSource source) {
        return source.active() && source.fingerprint().equals(request.getRequestData().get("fingerprint"));
    }
    private void requireSourceCurrent(ApprovalRequest request, CatalogRevisionSource source) {
        if (!current(request, source)) throw new ConflictException("Bản đang áp dụng đã thay đổi. Hãy hủy bản nháp này và tạo lại từ phiên bản mới nhất.");
    }
    private UUID context(ApprovalRequest request) {
        String value = request.getRequestData().get("parkingLotId");
        return value == null ? null : UUID.fromString(value);
    }
    private NotFoundException missing() { return new NotFoundException("Không tìm thấy bản nháp cấu hình."); }
    private record Locked(ApprovalRequest request, CatalogRevisionSource source) {}
}
