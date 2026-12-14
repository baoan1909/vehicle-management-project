package com.ban.vehicle_management.domain.catalog.revision.policy;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.util.Map;
import java.util.UUID;
public final class CatalogRevisionPolicy {
    public static final String REQUEST_TYPE = "CATALOG_CONFIGURATION_REVISION";
    private CatalogRevisionPolicy() {}
    public static long version(ApprovalRequest request) {
        return Long.parseLong(data(request).getOrDefault("revision", "0"));
    }
    public static Map<String, String> data(ApprovalRequest request) { return request.getRequestData() == null ? Map.of() : request.getRequestData(); }
    public static String phase(ApprovalRequest request) {
        if (request.getStatus() == ApprovalRequestStatus.APPROVED) return "PUBLISHED";
        if (request.getStatus() != ApprovalRequestStatus.PENDING) return request.getStatus().name();
        return data(request).getOrDefault("phase", "DRAFT");
    }
    public static void requireCurrent(ApprovalRequest request, Long expected) {
        if (expected == null || expected != version(request)) throw new ConflictException("Bản nháp đã thay đổi. Hãy tải lại và kiểm tra bản mới nhất trước khi tiếp tục.");
    }
    public static void requireTarget(ApprovalRequest request, CatalogRevisionKind kind, UUID sourceId) {
        if (request == null || !REQUEST_TYPE.equals(request.getRequestType()) || !"catalog".equals(request.getTargetSchema())
                || !kind.targetTable().equals(request.getTargetTable()) || !sourceId.equals(request.getTargetId())
                || request.getStatus() != ApprovalRequestStatus.PENDING || !"PENDING".equals(phase(request)))
            throw new ConflictException("Không có bản nháp hợp lệ để xuất bản thay đổi.");
    }
}
