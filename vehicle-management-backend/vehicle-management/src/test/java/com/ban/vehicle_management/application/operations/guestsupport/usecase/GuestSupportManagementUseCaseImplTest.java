package com.ban.vehicle_management.application.operations.guestsupport.usecase;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ban.vehicle_management.application.audit.auditlog.port.out.AuditLogPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.operations.guestsupport.port.out.GuestSupportRequestPortOut;
import com.ban.vehicle_management.domain.audit.auditlog.model.AuditLog;
import com.ban.vehicle_management.domain.operations.guestsupport.model.GuestSupportRequest;
import com.ban.vehicle_management.domain.operations.guestsupport.policy.GuestSupportRequestPolicy;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class GuestSupportManagementUseCaseImplTest {
    @Mock GuestSupportRequestPortOut requestPortOut;
    @Mock CurrentAccountPortIn currentAccountPortIn;
    @Mock AuditLogPortOut auditLogPortOut;
    @Spy GuestSupportRequestPolicy policy = new GuestSupportRequestPolicy();
    @InjectMocks GuestSupportManagementUseCaseImpl useCase;

    @Test
    void deniesReadBeforeLoadingContactDetails() {
        doThrow(new AccessDeniedException("denied")).when(currentAccountPortIn).requirePermission("SUPPORT_TICKET_READ_ALL");
        assertThrows(AccessDeniedException.class, () -> useCase.getRequest(UUID.randomUUID()));
        assertThrows(AccessDeniedException.class, () -> useCase.getRequests(null, null, 0, 20));
        assertThrows(AccessDeniedException.class, () -> useCase.getUnreadCount());
        assertThrows(AccessDeniedException.class, () -> useCase.markRead(UUID.randomUUID()));
        verifyNoInteractions(requestPortOut);
    }
    @Test
    void marksOnlyTheCurrentAccountsViewAndReturnsTheRemainingUnreadCount() {
        GuestSupportRequest request = request();
        UUID actorId = UUID.randomUUID();
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(actorId);
        when(requestPortOut.findByIdForUpdate(request.getRequestId())).thenReturn(Optional.of(request));
        when(requestPortOut.countUnread(eq(actorId), any())).thenReturn(4L, 3L);
        assertEquals(4, useCase.getUnreadCount());
        assertEquals(3, useCase.markRead(request.getRequestId()));
        verify(requestPortOut).markRead(request.getRequestId(), actorId);
        verify(currentAccountPortIn, never()).requirePermission("SUPPORT_TICKET_PROCESS_ALL");
        verify(requestPortOut, never()).save(any());
        verifyNoInteractions(auditLogPortOut);
        assertEquals(SupportTicketStatus.OPEN, request.getStatus());
    }
    @Test
    void doesNotMarkMissingOrExpiredRequestsAsRead() {
        UUID id = UUID.randomUUID();
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        when(requestPortOut.findByIdForUpdate(id)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> useCase.markRead(id));
        GuestSupportRequest request = request();
        request.setRetentionExpiresAt(Instant.EPOCH);
        when(requestPortOut.findByIdForUpdate(id)).thenReturn(Optional.of(request));
        assertThrows(NotFoundException.class, () -> useCase.markRead(id));
        verify(requestPortOut, never()).markRead(any(), any());
        verify(requestPortOut, never()).countUnread(any(), any());
    }

    @Test
    void deniesUpdatesWithoutProcessingPermission() {
        doNothing().when(currentAccountPortIn).requirePermission("SUPPORT_TICKET_READ_ALL");
        doThrow(new AccessDeniedException("denied")).when(currentAccountPortIn).requirePermission("SUPPORT_TICKET_PROCESS_ALL");
        assertThrows(AccessDeniedException.class, () -> useCase.updateStatus(UUID.randomUUID(), SupportTicketStatus.RESOLVED, SupportTicketStatus.OPEN));
        verifyNoInteractions(requestPortOut, auditLogPortOut);
    }

    @Test
    void boundsPaginationAndNormalizesSearch() {
        assertThrows(BadRequestException.class, () -> useCase.getRequests(null, null, -1, 20));
        assertThrows(BadRequestException.class, () -> useCase.getRequests(null, null, 0, 101));
        when(requestPortOut.findForManagement(eq(SupportTicketStatus.OPEN), eq("guest@example.com"), any(), any())).thenReturn(Page.empty());
        assertTrue(useCase.getRequests(SupportTicketStatus.OPEN, " guest@example.com ", 0, 20).isEmpty());
    }

    @Test
    void returnsMissingOrExpiredRequestsAsNotFound() {
        UUID id = UUID.randomUUID();
        when(requestPortOut.findById(id)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> useCase.getRequest(id));
        GuestSupportRequest request = request();
        request.setRetentionExpiresAt(Instant.EPOCH);
        when(requestPortOut.findById(id)).thenReturn(Optional.of(request));
        assertThrows(NotFoundException.class, () -> useCase.getRequest(id));
    }

    @Test
    void savesStateAndAuditsTheHandlerWithoutCopyingContactDataIntoAudit() {
        GuestSupportRequest request = request();
        UUID actorId = UUID.randomUUID();
        when(requestPortOut.findByIdForUpdate(request.getRequestId())).thenReturn(Optional.of(request));
        when(requestPortOut.save(request)).thenReturn(request);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(actorId);
        GuestSupportRequest saved = useCase.updateStatus(request.getRequestId(), SupportTicketStatus.IN_PROGRESS, SupportTicketStatus.OPEN);
        assertEquals(SupportTicketStatus.IN_PROGRESS, saved.getStatus());
        assertEquals("guest@example.com", saved.getEmail());
        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogPortOut).save(audit.capture());
        assertEquals(actorId, audit.getValue().getActorAccountId());
        assertEquals("OPEN", audit.getValue().getOldData().get("status"));
        assertEquals("IN_PROGRESS", audit.getValue().getNewData().get("status"));
        assertFalse(audit.getValue().getNewData().containsKey("email"));
    }

    @Test
    void rejectsStaleUpdatesAndAllowsRetryOfAnAlreadyAppliedTransition() {
        GuestSupportRequest request = request();
        request.setStatus(SupportTicketStatus.RESOLVED);
        when(requestPortOut.findByIdForUpdate(request.getRequestId())).thenReturn(Optional.of(request));
        assertThrows(ConflictException.class, () -> useCase.updateStatus(request.getRequestId(), SupportTicketStatus.IN_PROGRESS, SupportTicketStatus.OPEN));
        assertSame(request, useCase.updateStatus(request.getRequestId(), SupportTicketStatus.RESOLVED, SupportTicketStatus.OPEN));
        verify(requestPortOut, never()).save(any());
        verifyNoInteractions(auditLogPortOut);
    }

    @Test
    void rejectsUnsupportedTargetsBeforeLockingAnyRecord() {
        assertThrows(BadRequestException.class, () -> useCase.updateStatus(UUID.randomUUID(), SupportTicketStatus.CLOSED, SupportTicketStatus.OPEN));
        verifyNoInteractions(requestPortOut);
    }

    private GuestSupportRequest request() {
        GuestSupportRequest request = new GuestSupportRequest();
        request.setRequestId(UUID.randomUUID());
        request.setPublicReferenceCode("GS-UNIT-TEST");
        request.setEmail("guest@example.com");
        request.setStatus(SupportTicketStatus.OPEN);
        request.setRetentionExpiresAt(Instant.parse("2099-01-01T00:00:00Z"));
        return request;
    }
}
