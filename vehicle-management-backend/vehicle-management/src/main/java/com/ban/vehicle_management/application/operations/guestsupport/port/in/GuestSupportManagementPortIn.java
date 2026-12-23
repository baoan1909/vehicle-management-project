package com.ban.vehicle_management.application.operations.guestsupport.port.in;

import com.ban.vehicle_management.domain.operations.guestsupport.model.GuestSupportRequest;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import java.util.UUID;
import org.springframework.data.domain.Page;

public interface GuestSupportManagementPortIn {
    long getUnreadCount();
    long markRead(UUID requestId);
    Page<GuestSupportRequest> getRequests(SupportTicketStatus status, String keyword, int page, int size);
    GuestSupportRequest getRequest(UUID requestId);
    GuestSupportRequest updateStatus(UUID requestId, SupportTicketStatus status, SupportTicketStatus expectedStatus);
}
