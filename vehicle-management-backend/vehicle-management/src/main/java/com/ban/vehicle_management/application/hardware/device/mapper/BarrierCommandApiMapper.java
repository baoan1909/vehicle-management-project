package com.ban.vehicle_management.application.hardware.device.mapper;

import com.ban.vehicle_management.application.hardware.device.model.BarrierCommand;
import com.ban.vehicle_management.entrypoint.dto.hardware.device.response.BarrierCommandResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface BarrierCommandApiMapper {
    BarrierCommandResponse toResponse(BarrierCommand command);
}
