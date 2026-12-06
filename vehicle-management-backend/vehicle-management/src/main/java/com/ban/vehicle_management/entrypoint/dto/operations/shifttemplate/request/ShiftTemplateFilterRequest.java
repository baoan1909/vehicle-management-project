package com.ban.vehicle_management.entrypoint.dto.operations.shifttemplate.request;

import com.ban.vehicle_management.shared.enumeration.operations.ShiftTemplateStatus;
import java.util.UUID;

public record ShiftTemplateFilterRequest(
        UUID parkingLotId,
        ShiftTemplateStatus status,
        String keyword
) {
}
