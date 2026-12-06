package com.ban.vehicle_management.application.operations.supportticket.mapper;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface SupportTicketTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "accountId", source = "source0.accountId")
    @org.mapstruct.Mapping(target = "roleCode", source = "source0.roleCode")
    @org.mapstruct.Mapping(target = "displayName", source = "source0.username")
    @org.mapstruct.Mapping(target = "email", source = "source0.email")
    @org.mapstruct.Mapping(target = "permissionCodes", source = "source0.effectivePermissionCodes")
    @org.mapstruct.Mapping(target = "organizationIds", source = "source0.activeOrganizationIds")
    @org.mapstruct.Mapping(target = "parkingLotIds", source = "source0.assignedParkingLotIds")
    com.ban.vehicle_management.application.operations.supportticket.model.SupportRequesterContext mapSupportRequesterContextTransfer1(com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "accountId", source = "source0.requesterAccountId")
    @org.mapstruct.Mapping(target = "notificationType", source = "value1")
    @org.mapstruct.Mapping(target = "title", source = "value2")
    @org.mapstruct.Mapping(target = "message", source = "value3")
    @org.mapstruct.Mapping(target = "relatedSchema", source = "value4")
    @org.mapstruct.Mapping(target = "relatedTable", source = "value5")
    @org.mapstruct.Mapping(target = "relatedId", source = "source0.supportTicketId")
    com.ban.vehicle_management.application.notification.notification.model.SendNotificationCommand mapSendNotificationCommandTransfer2(com.ban.vehicle_management.domain.operations.supportticket.model.SupportTicket source0, com.ban.vehicle_management.shared.enumeration.notification.NotificationType value1, java.lang.String value2, java.lang.String value3, java.lang.String value4, java.lang.String value5);
}
