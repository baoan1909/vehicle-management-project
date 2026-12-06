package com.ban.vehicle_management.application.iam.account.mapper;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface AccountTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "accountId", source = "source0.accountId")
    @org.mapstruct.Mapping(target = "accountStatus", source = "source1")
    @org.mapstruct.Mapping(target = "nextAction", source = "value2")
    @org.mapstruct.Mapping(target = "onboardingRequired", source = "value3")
    com.ban.vehicle_management.application.iam.account.model.result.RegisterAccountResult mapRegisterAccountResultTransfer1(com.ban.vehicle_management.domain.iam.account.model.Account source0, com.ban.vehicle_management.shared.enumeration.iam.AccountStatus source1, java.lang.String value2, boolean value3);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "accountId", source = "source0.accountId")
    @org.mapstruct.Mapping(target = "notificationType", source = "value1")
    @org.mapstruct.Mapping(target = "title", source = "value2")
    @org.mapstruct.Mapping(target = "message", source = "value3")
    @org.mapstruct.Mapping(target = "relatedSchema", source = "value4")
    @org.mapstruct.Mapping(target = "relatedTable", source = "value5")
    @org.mapstruct.Mapping(target = "relatedId", source = "source0.accountId")
    com.ban.vehicle_management.application.notification.notification.model.SendNotificationCommand mapSendNotificationCommandTransfer2(com.ban.vehicle_management.domain.iam.account.model.Account source0, com.ban.vehicle_management.shared.enumeration.notification.NotificationType value1, java.lang.String value2, java.lang.String value3, java.lang.String value4, java.lang.String value5);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "fullName", source = "source0.fullName")
    @org.mapstruct.Mapping(target = "phoneNumber", source = "source0.phoneNumber")
    @org.mapstruct.Mapping(target = "dateOfBirth", source = "source0.dateOfBirth")
    @org.mapstruct.Mapping(target = "gender", source = "source0.gender")
    @org.mapstruct.Mapping(target = "structuredAddress", source = "source0.structuredAddress")
    @org.mapstruct.Mapping(target = "identifyCard", source = "source0.identifyCard")
    void applyUserProfileTransfer3(com.ban.vehicle_management.application.iam.account.model.command.CompleteAccountProfileCommand source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.people.userprofile.model.UserProfile target);
}
