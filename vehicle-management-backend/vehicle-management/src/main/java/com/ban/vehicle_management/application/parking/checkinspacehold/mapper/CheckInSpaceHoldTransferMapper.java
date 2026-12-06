package com.ban.vehicle_management.application.parking.checkinspacehold.mapper;

/** Generated field transfers; business decisions remain in the caller. */
@org.mapstruct.Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.ERROR)
public interface CheckInSpaceHoldTransferMapper {

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "requestId", source = "source0.requestId")
    void applyCheckInSpaceHoldTransfer1(com.ban.vehicle_management.application.parking.checkinspacehold.model.command.CreateCheckInSpaceHoldCommand source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.parking.checkinspacehold.model.CheckInSpaceHold target);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "laneId", source = "source0.laneId")
    void applyCheckInSpaceHoldTransfer2(com.ban.vehicle_management.application.parking.checkinspacehold.model.command.CreateCheckInSpaceHoldCommand source0, @org.mapstruct.MappingTarget com.ban.vehicle_management.domain.parking.checkinspacehold.model.CheckInSpaceHold target);
}
