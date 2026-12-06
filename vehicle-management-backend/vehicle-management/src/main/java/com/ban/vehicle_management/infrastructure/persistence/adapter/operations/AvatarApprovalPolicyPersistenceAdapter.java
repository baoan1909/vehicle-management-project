package com.ban.vehicle_management.infrastructure.persistence.adapter.operations;

import com.ban.vehicle_management.application.operations.approvalrequest.port.out.AvatarApprovalPolicyPortOut;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.AvatarApprovalPolicy;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.AvatarApprovalPolicyEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.AvatarApprovalPolicyRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class AvatarApprovalPolicyPersistenceAdapter implements AvatarApprovalPolicyPortOut {
    private static final com.ban.vehicle_management.infrastructure.mapper.operations.OperationsTransferMapper GENERATED_TRANSFERS = org.mapstruct.factory.Mappers.getMapper(com.ban.vehicle_management.infrastructure.mapper.operations.OperationsTransferMapper.class);

    private static final UUID POLICY_ID = UUID.fromString("62000000-0000-4000-8000-000000000003");

    private final AvatarApprovalPolicyRepository repository;

    public AvatarApprovalPolicyPersistenceAdapter(AvatarApprovalPolicyRepository repository) {
        this.repository = repository;
    }

    @Override public Optional<AvatarApprovalPolicy> findPolicy() {
        return repository.findFirstByOrderByCreatedAtAsc().map(this::toDomain);
    }
    @Override public Optional<AvatarApprovalPolicy> findPolicyForUpdate() {
        return repository.findPolicyForUpdate(POLICY_ID).map(this::toDomain);
    }
    @Override public AvatarApprovalPolicy save(AvatarApprovalPolicy policy) {
        AvatarApprovalPolicyEntity entity = new AvatarApprovalPolicyEntity();
        GENERATED_TRANSFERS.applyAvatarApprovalPolicyEntityTransfer1(java.util.Objects.requireNonNull(policy), entity);
        return toDomain(repository.saveAndFlush(entity));
    }

    private AvatarApprovalPolicy toDomain(AvatarApprovalPolicyEntity entity) {
        AvatarApprovalPolicy policy = new AvatarApprovalPolicy();
        GENERATED_TRANSFERS.applyAvatarApprovalPolicyTransfer2(java.util.Objects.requireNonNull(entity), policy);
        return policy;
    }
}
