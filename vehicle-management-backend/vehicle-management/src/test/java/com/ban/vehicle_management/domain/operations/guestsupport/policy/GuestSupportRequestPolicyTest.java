package com.ban.vehicle_management.domain.operations.guestsupport.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ban.vehicle_management.domain.operations.guestsupport.model.GuestSupportRequest;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import org.junit.jupiter.api.Test;

class GuestSupportRequestPolicyTest {
    private final GuestSupportRequestPolicy policy = new GuestSupportRequestPolicy();

    @Test
    void progressesAnOpenRequestToResolved() {
        GuestSupportRequest request = request(SupportTicketStatus.OPEN);
        policy.changeStatus(request, SupportTicketStatus.IN_PROGRESS);
        assertEquals(SupportTicketStatus.IN_PROGRESS, request.getStatus());
        policy.changeStatus(request, SupportTicketStatus.RESOLVED);
        assertEquals(SupportTicketStatus.RESOLVED, request.getStatus());
        policy.changeStatus(request, SupportTicketStatus.RESOLVED);
        assertEquals(SupportTicketStatus.RESOLVED, request.getStatus());
    }

    @Test
    void canResolveDirectlyAfterContactingTheGuest() {
        GuestSupportRequest request = request(SupportTicketStatus.OPEN);
        policy.changeStatus(request, SupportTicketStatus.RESOLVED);
        assertEquals(SupportTicketStatus.RESOLVED, request.getStatus());
    }

    @Test
    void rejectsUnsupportedTargetsAndTerminalStateRegression() {
        for (SupportTicketStatus target : new SupportTicketStatus[]{null, SupportTicketStatus.OPEN, SupportTicketStatus.CLOSED}) {
            assertThrows(BadRequestException.class, () -> policy.changeStatus(request(SupportTicketStatus.OPEN), target));
        }
        for (SupportTicketStatus current : new SupportTicketStatus[]{SupportTicketStatus.RESOLVED, SupportTicketStatus.CLOSED}) {
            assertThrows(ConflictException.class, () -> policy.changeStatus(request(current), SupportTicketStatus.IN_PROGRESS));
        }
    }

    private GuestSupportRequest request(SupportTicketStatus status) {
        GuestSupportRequest request = new GuestSupportRequest();
        request.setStatus(status);
        return request;
    }
}
