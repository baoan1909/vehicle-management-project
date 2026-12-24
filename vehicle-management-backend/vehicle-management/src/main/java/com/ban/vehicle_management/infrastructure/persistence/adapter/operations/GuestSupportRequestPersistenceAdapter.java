package com.ban.vehicle_management.infrastructure.persistence.adapter.operations;

import com.ban.vehicle_management.application.operations.guestsupport.port.out.GuestSupportRequestPortOut;
import com.ban.vehicle_management.domain.operations.guestsupport.model.GuestSupportRequest;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.GuestSupportRequestEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.GuestSupportRequestRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.specification.operations.GuestSupportRequestSpecification;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

@Component
public class GuestSupportRequestPersistenceAdapter implements GuestSupportRequestPortOut {
    private static final com.ban.vehicle_management.infrastructure.mapper.operations.OperationsTransferMapper GENERATED_TRANSFERS = org.mapstruct.factory.Mappers.getMapper(com.ban.vehicle_management.infrastructure.mapper.operations.OperationsTransferMapper.class);

    private final GuestSupportRequestRepository repository;

    public GuestSupportRequestPersistenceAdapter(GuestSupportRequestRepository repository) {
        this.repository = repository;
    }
    @Override
    public long countUnread(UUID accountId, Instant retainedAfter) {
        return repository.countUnread(accountId, retainedAfter);
    }
    @Override
    public void markRead(UUID requestId, UUID accountId) {
        repository.markRead(requestId, accountId);
    }

    @Override
    public GuestSupportRequest save(GuestSupportRequest request) {
        return toDomain(repository.saveAndFlush(toEntity(request)));
    }

    @Override
    public Page<GuestSupportRequest> findForManagement(
            SupportTicketStatus status, String keyword, Instant retainedAfter, Pageable pageable) {
        return repository.findAll(GuestSupportRequestSpecification.filter(status, keyword, retainedAfter), pageable)
                .map(this::toDomain);
    }

    @Override
    public Optional<GuestSupportRequest> findById(UUID requestId) {
        return repository.findById(requestId).map(this::toDomain);
    }

    @Override
    public Optional<GuestSupportRequest> findByIdForUpdate(UUID requestId) {
        return repository.findByIdForUpdate(requestId).map(this::toDomain);
    }

    @Override
    public Optional<GuestSupportRequest> findByContactHashAndIdempotencyHash(String contactHash, String idempotencyHash) {
        return repository.findByContactHashAndIdempotencyHash(contactHash, idempotencyHash).map(this::toDomain);
    }

    @Override
    public Optional<GuestSupportRequest> findByPublicReferenceCode(String publicReferenceCode) {
        return repository.findByPublicReferenceCode(publicReferenceCode).map(this::toDomain);
    }

    @Override
    public long countByIpHashSince(String ipHash, Instant since) {
        return repository.countByIpHashAndCreatedAtGreaterThanEqual(ipHash, since);
    }

    @Override
    public long countByContactHashSince(String contactHash, Instant since) {
        return repository.countByContactHashAndCreatedAtGreaterThanEqual(contactHash, since);
    }

    @Override
    public long countBySessionHashSince(String sessionHash, Instant since) {
        return repository.countBySessionHashAndCreatedAtGreaterThanEqual(sessionHash, since);
    }

    @Override
    public void lockContact(String contactHash) {
        repository.lockContact(contactHash);
    }

    @Override
    public long deleteExpiredBefore(Instant now) {
        return repository.deleteByRetentionExpiresAtBefore(now);
    }

    private GuestSupportRequestEntity toEntity(GuestSupportRequest model) {
        GuestSupportRequestEntity entity = new GuestSupportRequestEntity();
        GENERATED_TRANSFERS.applyGuestSupportRequestEntityTransfer3(java.util.Objects.requireNonNull(model), entity);
        return entity;
    }

    private GuestSupportRequest toDomain(GuestSupportRequestEntity entity) {
        GuestSupportRequest model = new GuestSupportRequest();
        GENERATED_TRANSFERS.applyGuestSupportRequestTransfer4(java.util.Objects.requireNonNull(entity), model);
        return model;
    }
}
