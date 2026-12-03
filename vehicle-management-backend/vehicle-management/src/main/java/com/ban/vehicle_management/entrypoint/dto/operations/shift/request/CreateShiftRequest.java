package com.ban.vehicle_management.entrypoint.dto.operations.shift.request;

import com.ban.vehicle_management.shared.enumeration.operations.ShiftType;
import java.time.Instant;
import java.util.UUID;

public record CreateShiftRequest(UUID parkingLotId, ShiftType shiftType,
                                 Instant startTime, Instant endTime, Integer targetStaffCount,
                                 String note) {
}
