package com.ban.vehicle_management.entrypoint.dto.hardware.device.response;

import java.util.UUID;

public record BarrierCommandResponse(UUID commandId, String action) {
}
