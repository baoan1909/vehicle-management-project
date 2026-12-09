package com.ban.vehicle_management.application.hardware.device.model;

import java.util.UUID;

public record BarrierCommand(UUID commandId, String action) {
}
