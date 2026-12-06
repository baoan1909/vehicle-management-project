package com.ban.vehicle_management.entrypoint.dto.operations.shift.request;

import java.time.Instant;
import java.util.UUID;

public record CreateShiftRequest(UUID parkingLotId, String name,
                                 Instant startTime, Instant endTime,
                                 String note) {
}
