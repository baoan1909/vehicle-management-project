package com.ban.vehicle_management.application.hardware.device.mapper;

import com.ban.vehicle_management.application.hardware.device.model.CardScanCommand;
import com.ban.vehicle_management.application.hardware.device.model.CardScanResult;
import com.ban.vehicle_management.entrypoint.dto.hardware.device.request.CreateCardScanRequest;
import com.ban.vehicle_management.entrypoint.dto.hardware.device.response.CardScanResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CardScanApiMapper {
    CardScanCommand toCommand(CreateCardScanRequest request);
    CardScanResponse toResponse(CardScanResult result);
}
