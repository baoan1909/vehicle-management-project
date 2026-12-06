package com.ban.vehicle_management.entrypoint.dto.operations.shifttemplate.request;

import java.time.LocalTime;
import java.util.UUID;

public record CreateShiftTemplateRequest(
        UUID parkingLotId,
        String name,
        LocalTime startLocalTime,
        LocalTime endLocalTime
) {
}
