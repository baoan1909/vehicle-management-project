package com.ban.vehicle_management.application.iam.account.mapper;

import com.ban.vehicle_management.application.iam.account.model.command.CreateProvisionedAccountCommand;
import com.ban.vehicle_management.application.iam.account.model.command.ProvisionedAccountFilterCommand;
import com.ban.vehicle_management.application.iam.account.model.command.UpdateProvisionedAccountRoleCommand;
import com.ban.vehicle_management.application.iam.account.model.command.UpdateProvisionedAccountStatusCommand;
import com.ban.vehicle_management.application.iam.account.model.result.ProvisionedAccountResult;
import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.entrypoint.dto.iam.account.request.CreateProvisionedAccountRequest;
import com.ban.vehicle_management.entrypoint.dto.iam.account.request.ProvisionedAccountFilterRequest;
import com.ban.vehicle_management.entrypoint.dto.iam.account.request.UpdateProvisionedAccountRoleRequest;
import com.ban.vehicle_management.entrypoint.dto.iam.account.request.UpdateProvisionedAccountStatusRequest;
import com.ban.vehicle_management.entrypoint.dto.iam.account.response.ProvisionedAccountAdminResponse;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.time.Instant;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ProvisionedAccountApiMapper {

    default CreateProvisionedAccountCommand toCreateCommand(CreateProvisionedAccountRequest request) {
        if (request == null) {
            return null;
        }
        return mapCreateProvisionedAccountCommandTransfer2(toAccount(request), java.util.Objects.requireNonNull(request));
    }

    default ProvisionedAccountFilterCommand toFilterCommand(ProvisionedAccountFilterRequest request) {
        if (request == null) {
            return null;
        }
        return mapProvisionedAccountFilterCommandTransfer1(java.util.Objects.requireNonNull(request));
    }

    UpdateProvisionedAccountStatusCommand toStatusCommand(UpdateProvisionedAccountStatusRequest request);

    UpdateProvisionedAccountRoleCommand toRoleCommand(UpdateProvisionedAccountRoleRequest request);

    ProvisionedAccountAdminResponse toResponse(ProvisionedAccountResult result);

    List<ProvisionedAccountAdminResponse> toResponses(List<ProvisionedAccountResult> results);

    @Mapping(target = "accountId", ignore = true)
    @Mapping(target = "userProfileId", ignore = true)
    @Mapping(target = "keycloakUserId", ignore = true)
    @Mapping(target = "roleId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "lastLoginAt", ignore = true)
    @Mapping(target = "failedLoginCount", ignore = true)
    @Mapping(target = "lockedUntil", ignore = true)
    @Mapping(target = "passwordChangedAt", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    Account toAccount(CreateProvisionedAccountRequest request);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "keyword", source = "source0.keyword")
    @org.mapstruct.Mapping(target = "roleCode", source = "source0.roleCode")
    @org.mapstruct.Mapping(target = "accountStatus", source = "source0.accountStatus")
    @org.mapstruct.Mapping(target = "managedRoleCodes", expression = "java(null)")
    com.ban.vehicle_management.application.iam.account.model.command.ProvisionedAccountFilterCommand mapProvisionedAccountFilterCommandTransfer1(com.ban.vehicle_management.entrypoint.dto.iam.account.request.ProvisionedAccountFilterRequest source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "account", source = "value0")
    @org.mapstruct.Mapping(target = "password", expression = "java(null)")
    @org.mapstruct.Mapping(target = "roleCode", source = "source0.roleCode")
    @org.mapstruct.Mapping(target = "fullName", source = "source0.fullName")
    com.ban.vehicle_management.application.iam.account.model.command.CreateProvisionedAccountCommand mapCreateProvisionedAccountCommandTransfer2(com.ban.vehicle_management.domain.iam.account.model.Account value0, com.ban.vehicle_management.entrypoint.dto.iam.account.request.CreateProvisionedAccountRequest source0);
}
