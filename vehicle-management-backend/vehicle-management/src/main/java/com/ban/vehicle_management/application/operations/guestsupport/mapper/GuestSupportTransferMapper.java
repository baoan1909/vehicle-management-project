package com.ban.vehicle_management.application.operations.guestsupport.mapper;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface GuestSupportTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "categoryId", source = "source0.categoryId")
    void applyGuestSupportRequestTransfer1(com.ban.vehicle_management.entrypoint.dto.operations.guestsupport.request.CreateGuestSupportRequest source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.operations.guestsupport.model.GuestSupportRequest target);
}
