package com.ban.vehicle_management.infrastructure.mapper.iam;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface IamReadModelMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "cleanupItemId", source = "source0.cleanupItemId")
    @Mapping(target = "requestId", source = "source0.requestId")
    @Mapping(target = "resourceType", source = "source0.resourceType")
    @Mapping(target = "externalIdentifier", source = "source0.externalIdentifier")
    @Mapping(target = "attemptCount", source = "source0.attemptCount")
    com.ban.vehicle_management.domain.iam.account.model.AccountDeletionCleanupItem toAccountDeletionCleanupItem(com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.AccountDeletionCleanupItemEntity source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "requestId", source = "source0.requestId")
    @Mapping(target = "accountId", source = "source0.accountId")
    @Mapping(target = "status", source = "source0.status")
    @Mapping(target = "requestedAt", source = "source0.requestedAt")
    @Mapping(target = "scheduledDeletionAt", source = "source0.scheduledDeletionAt")
    @Mapping(target = "cancelledAt", source = "source0.cancelledAt")
    @Mapping(target = "completedAt", source = "source0.completedAt")
    @Mapping(target = "attemptCount", source = "source0.attemptCount")
    @Mapping(target = "lastErrorCode", source = "source0.lastErrorCode")
    @Mapping(target = "previousAccountStatus", source = "source0.previousAccountStatus")
    @Mapping(target = "activeSubscriptionNoRefundConfirmed", source = "source0.activeSubscriptionNoRefundConfirmed")
    com.ban.vehicle_management.domain.iam.account.model.AccountDeletionRequest toAccountDeletionRequest(com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.AccountDeletionRequestEntity source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "accountId", source = "source0.accountId")
    @Mapping(target = "requestId", source = "source0.requestId")
    @Mapping(target = "identityType", source = "source0.identityType")
    @Mapping(target = "capturedAt", source = "source0.createdAt")
    com.ban.vehicle_management.application.iam.account.model.result.DeletedIdentityMatch toDeletedIdentityMatch(com.ban.vehicle_management.infrastructure.persistence.database.entity.audit.DeletedIdentityFingerprintEntity source0);
}
