package com.ban.vehicle_management.application.operations.guestsupport.port.out;

import com.ban.vehicle_management.domain.operations.guestsupport.model.GuestSupportRequest;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface GuestSupportRequestPortOut {
    long countUnread(UUID accountId, Instant retainedAfter);
    void markRead(UUID requestId, UUID accountId);
    GuestSupportRequest save(GuestSupportRequest request);
    Page<GuestSupportRequest> findForManagement(SupportTicketStatus status, String keyword, Instant retainedAfter, Pageable pageable);
    Optional<GuestSupportRequest> findById(UUID requestId);
    Optional<GuestSupportRequest> findByIdForUpdate(UUID requestId);
    Optional<GuestSupportRequest> findByContactHashAndIdempotencyHash(String contactHash, String idempotencyHash);
    Optional<GuestSupportRequest> findByPublicReferenceCode(String publicReferenceCode);
    long countByIpHashSince(String ipHash, Instant since);
    long countByContactHashSince(String contactHash, Instant since);
    long countBySessionHashSince(String sessionHash, Instant since);
    void lockContact(String contactHash);
    long deleteExpiredBefore(Instant now);
}
