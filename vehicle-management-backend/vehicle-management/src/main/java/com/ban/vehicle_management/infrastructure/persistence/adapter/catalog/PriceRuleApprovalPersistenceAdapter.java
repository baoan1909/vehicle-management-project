package com.ban.vehicle_management.infrastructure.persistence.adapter.catalog;

import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRuleApprovalPortOut;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.infrastructure.mapper.operations.ApprovalRequestPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.ApprovalRequestRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class PriceRuleApprovalPersistenceAdapter implements PriceRuleApprovalPortOut {
    private final ApprovalRequestRepository repository;
    private final ApprovalRequestPersistenceMapper mapper;

    public PriceRuleApprovalPersistenceAdapter(ApprovalRequestRepository repository, ApprovalRequestPersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<ApprovalRequest> findLatest(UUID priceRuleId) {
        return findLatestForRules(Set.of(priceRuleId)).stream().findFirst();
    }

    @Override
    public List<ApprovalRequest> findLatestForRules(Set<UUID> priceRuleIds) {
        if (priceRuleIds.isEmpty()) return List.of();
        return repository.findLatestPriceRuleApprovals(priceRuleIds).stream().map(mapper::toDomain).toList();
    }

    @Override
    public ApprovalRequest save(ApprovalRequest request) {
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(request)));
    }
}
