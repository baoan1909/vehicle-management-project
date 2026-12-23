package com.ban.vehicle_management.entrypoint.dto.operations.guestsupport.request;

import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import jakarta.validation.constraints.Size;

public record GuestSupportRequestFilterRequest(
        SupportTicketStatus status, @Size(max = 150) String keyword, Integer page, Integer size) {
}
