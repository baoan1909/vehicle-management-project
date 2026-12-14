package com.ban.vehicle_management.infrastructure.persistence.adapter.catalog;
import com.ban.vehicle_management.application.catalog.revision.port.out.CatalogRevisionPortOut;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.ApprovalRequestRepository;
import com.ban.vehicle_management.infrastructure.mapper.operations.ApprovalRequestPersistenceMapper;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
@Component @RequiredArgsConstructor
public class CatalogRevisionPersistenceAdapter implements CatalogRevisionPortOut {
    private final ApprovalRequestRepository repository;
    private final ApprovalRequestPersistenceMapper mapper;
    public Optional<UUID> findTargetId(UUID id, String table) { return repository.findCatalogRevisionTargetId(id, table); }
    public Optional<ApprovalRequest> findById(UUID id, String table) { return repository.findCatalogRevision(id, table).map(mapper::toDomain); }
    public Optional<ApprovalRequest> findByIdForUpdate(UUID id, String table) { return repository.findCatalogRevisionForUpdate(id, table).map(mapper::toDomain); }
    public List<ApprovalRequest> findAll(String table) { return repository.findCatalogRevisions(table).stream().map(mapper::toDomain).toList(); }
    public Optional<ApprovalRequest> findPending(UUID sourceId, String table) { return repository.findPendingCatalogRevision(sourceId, table).map(mapper::toDomain); }
    public ApprovalRequest save(ApprovalRequest request) { return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(request))); }
}
