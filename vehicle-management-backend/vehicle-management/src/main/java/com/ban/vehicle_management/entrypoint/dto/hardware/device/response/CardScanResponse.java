package com.ban.vehicle_management.entrypoint.dto.hardware.device.response;

import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import java.util.UUID;

public record CardScanResponse(UUID parkingLotId, UUID laneId, LaneDirection direction, String cardUid) {
}
