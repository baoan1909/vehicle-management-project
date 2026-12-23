package com.ban.vehicle_management.infrastructure.persistence.database.repository.operations;

import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.GuestSupportRequestEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GuestSupportRequestRepository extends JpaRepository<GuestSupportRequestEntity, UUID>, JpaSpecificationExecutor<GuestSupportRequestEntity> {
    @Query(value = """
            SELECT count(*) FROM operations.guest_support_requests request
            WHERE request.retention_expires_at > :retainedAfter
              AND NOT EXISTS (
                SELECT 1 FROM operations.guest_support_request_reads receipt
                WHERE receipt.guest_support_request_id = request.guest_support_request_id
                  AND receipt.account_id = :accountId)
            """, nativeQuery = true)
    long countUnread(@Param("accountId") UUID accountId, @Param("retainedAfter") Instant retainedAfter);
    @Modifying
    @Query(value = """
            INSERT INTO operations.guest_support_request_reads (guest_support_request_id, account_id)
            VALUES (:requestId, :accountId)
            ON CONFLICT (account_id, guest_support_request_id) DO NOTHING
            """, nativeQuery = true)
    int markRead(@Param("requestId") UUID requestId, @Param("accountId") UUID accountId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select request from GuestSupportRequestEntity request where request.requestId = :requestId")
    Optional<GuestSupportRequestEntity> findByIdForUpdate(@Param("requestId") UUID requestId);

    Optional<GuestSupportRequestEntity> findByContactHashAndIdempotencyHash(String contactHash, String idempotencyHash);
    Optional<GuestSupportRequestEntity> findByPublicReferenceCode(String publicReferenceCode);
    long countByIpHashAndCreatedAtGreaterThanEqual(String ipHash, Instant since);
    long countByContactHashAndCreatedAtGreaterThanEqual(String contactHash, Instant since);
    long countBySessionHashAndCreatedAtGreaterThanEqual(String sessionHash, Instant since);
    @Query(value = "SELECT 1::bigint FROM pg_advisory_xact_lock(hashtextextended(:contactHash, 0))", nativeQuery = true)
    Long lockContact(@Param("contactHash") String contactHash);
    long deleteByRetentionExpiresAtBefore(Instant now);
}
