package com.ban.vehicle_management.infrastructure.mapper.operations;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface OperationsReadModelMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "accountId", source = "source0.accountId")
    @Mapping(target = "userProfileId", source = "source1.userProfileId")
    @Mapping(target = "customerId", source = "source1.customerId")
    @Mapping(target = "roleCode", source = "source2.code")
    @Mapping(target = "keycloakUserId", source = "source0.keycloakUserId")
    @Mapping(target = "accountStatus", source = "source0.status")
    @Mapping(target = "customerStatus", source = "source1.status")
    @Mapping(target = "customerApprovalStatus", source = "source1.approvalStatus")
    com.ban.vehicle_management.application.operations.approvalrequest.model.result.CustomerOnboardingApprovalCandidate toCustomerOnboardingApprovalCandidate(com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.AccountEntity source0, com.ban.vehicle_management.infrastructure.persistence.database.entity.people.CustomerEntity source1, com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.RoleEntity source2);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "accountId", source = "source0.accountId")
    @Mapping(target = "userProfileId", source = "source1.userProfileId")
    @Mapping(target = "employeeId", source = "source1.employeeId")
    @Mapping(target = "roleCode", source = "source2.code")
    @Mapping(target = "accountStatus", source = "source0.status")
    @Mapping(target = "employeeStatus", source = "source1.status")
    com.ban.vehicle_management.application.operations.approvalrequest.model.result.InternalEmployeeApprovalCandidate toInternalEmployeeApprovalCandidate(com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.AccountEntity source0, com.ban.vehicle_management.infrastructure.persistence.database.entity.people.EmployeeEntity source1, com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.RoleEntity source2);
}
