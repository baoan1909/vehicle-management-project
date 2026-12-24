package com.ban.vehicle_management.entrypoint.dto.operations.guestsupport.request;

import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateGuestSupportRequestStatusRequest(
        @NotNull SupportTicketStatus status, @NotNull SupportTicketStatus expectedStatus) {
}
