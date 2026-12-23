package com.ban.vehicle_management.application.operations.guestsupport.usecase;

import com.ban.vehicle_management.application.audit.auditlog.port.out.AuditLogPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.operations.guestsupport.port.in.GuestSupportManagementPortIn;
import com.ban.vehicle_management.application.operations.guestsupport.port.out.GuestSupportRequestPortOut;
import com.ban.vehicle_management.domain.audit.auditlog.model.AuditLog;
import com.ban.vehicle_management.domain.operations.guestsupport.model.GuestSupportRequest;
import com.ban.vehicle_management.domain.operations.guestsupport.policy.GuestSupportRequestPolicy;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.TextValidationUtils;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GuestSupportManagementUseCaseImpl implements GuestSupportManagementPortIn {
    private final GuestSupportRequestPortOut requestPortOut;
    private final CurrentAccountPortIn currentAccountPortIn;
    private final GuestSupportRequestPolicy policy;
    private final AuditLogPortOut auditLogPortOut;

    public GuestSupportManagementUseCaseImpl(GuestSupportRequestPortOut requestPortOut,
                                            CurrentAccountPortIn currentAccountPortIn,
                                            GuestSupportRequestPolicy policy,
                                            AuditLogPortOut auditLogPortOut) {
        this.requestPortOut = requestPortOut;
        this.currentAccountPortIn = currentAccountPortIn;
        this.policy = policy;
        this.auditLogPortOut = auditLogPortOut;
    }

    @Override
    @Transactional(readOnly = true)
    public long getUnreadCount() {
        currentAccountPortIn.requirePermission("SUPPORT_TICKET_READ_ALL");
        return requestPortOut.countUnread(currentAccountPortIn.getCurrentAccountIdOrThrow(), Instant.now());
    }
    @Override
    @Transactional
    public long markRead(UUID requestId) {
        currentAccountPortIn.requirePermission("SUPPORT_TICKET_READ_ALL");
        UUID accountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        requireRetained(requestPortOut.findByIdForUpdate(requestId));
        requestPortOut.markRead(requestId, accountId);
        return requestPortOut.countUnread(accountId, Instant.now());
    }
    @Override
    @Transactional(readOnly = true)
    public Page<GuestSupportRequest> getRequests(SupportTicketStatus status, String keyword, int page, int size) {
        currentAccountPortIn.requirePermission("SUPPORT_TICKET_READ_ALL");
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Trang không hợp lệ hoặc số dòng vượt quá 100.");
        }
        String normalizedKeyword = TextValidationUtils.normalizeNullableText(keyword, "keyword", 150);
        return requestPortOut.findForManagement(status, normalizedKeyword, Instant.now(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "requestId")));
    }

    @Override
    @Transactional(readOnly = true)
    public GuestSupportRequest getRequest(UUID requestId) {
        currentAccountPortIn.requirePermission("SUPPORT_TICKET_READ_ALL");
        return requireRetained(requestPortOut.findById(requestId));
    }

    @Override
    @Transactional
    public GuestSupportRequest updateStatus(UUID requestId, SupportTicketStatus status, SupportTicketStatus expectedStatus) {
        currentAccountPortIn.requirePermission("SUPPORT_TICKET_READ_ALL");
        currentAccountPortIn.requirePermission("SUPPORT_TICKET_PROCESS_ALL");
        policy.validateTargetStatus(status);
        if (expectedStatus == null) {
            throw new BadRequestException("Thiếu trạng thái hiện tại của yêu cầu.");
        }
        GuestSupportRequest request = requireRetained(requestPortOut.findByIdForUpdate(requestId));
        if (request.getStatus() == status) {
            return request;
        }
        if (request.getStatus() != expectedStatus) {
            throw new ConflictException("Yêu cầu đã được cập nhật. Vui lòng tải lại trước khi đổi trạng thái.");
        }
        SupportTicketStatus previousStatus = request.getStatus();
        policy.changeStatus(request, status);
        GuestSupportRequest saved = requestPortOut.save(request);
        AuditLog log = new AuditLog();
        log.setAuditLogId(UUID.randomUUID());
        log.setActorAccountId(currentAccountPortIn.getCurrentAccountIdOrThrow());
        log.setAction("GUEST_SUPPORT_REQUEST_STATUS_CHANGED");
        log.setTargetSchema("operations");
        log.setTargetTable("guest_support_requests");
        log.setTargetId(requestId);
        log.setOldData(Map.of("status", previousStatus.name()));
        log.setNewData(Map.of("referenceCode", saved.getPublicReferenceCode(), "status", saved.getStatus().name()));
        auditLogPortOut.save(log);
        return saved;
    }

    private GuestSupportRequest requireRetained(Optional<GuestSupportRequest> request) {
        return request.filter(value -> value.getRetentionExpiresAt() != null
                        && value.getRetentionExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new NotFoundException("Không tìm thấy yêu cầu hỗ trợ."));
    }
}
