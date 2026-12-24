package com.ban.vehicle_management.entrypoint.dto.operations.guestsupport.response;

import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class GuestSupportRequestAdminResponse {
    private UUID requestId;
    private String referenceCode;
    private UUID categoryId;
    private String title;
    private String content;
    private String email;
    private String phone;
    private SupportTicketStatus status;
    private Instant createdAt;
    private Instant updatedAt;
}
