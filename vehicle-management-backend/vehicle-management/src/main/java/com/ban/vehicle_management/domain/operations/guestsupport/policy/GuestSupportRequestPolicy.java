package com.ban.vehicle_management.domain.operations.guestsupport.policy;

import com.ban.vehicle_management.domain.operations.guestsupport.model.GuestSupportRequest;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import org.springframework.stereotype.Component;

@Component
public class GuestSupportRequestPolicy {
    public void validateTargetStatus(SupportTicketStatus status) {
        if (status != SupportTicketStatus.IN_PROGRESS && status != SupportTicketStatus.RESOLVED) {
            throw new BadRequestException("Chỉ được chuyển yêu cầu sang đang xử lý hoặc đã giải quyết.");
        }
    }

    public void changeStatus(GuestSupportRequest request, SupportTicketStatus status) {
        validateTargetStatus(status);
        if (request.getStatus() == status) {
            return;
        }
        if (request.getStatus() != SupportTicketStatus.OPEN && request.getStatus() != SupportTicketStatus.IN_PROGRESS) {
            throw new ConflictException("Yêu cầu đã giải quyết hoặc đã đóng không thể đổi trạng thái.");
        }
        request.setStatus(status);
    }
}
