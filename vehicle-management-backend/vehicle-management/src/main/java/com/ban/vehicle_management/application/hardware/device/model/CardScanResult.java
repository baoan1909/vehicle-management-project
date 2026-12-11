package com.ban.vehicle_management.application.hardware.device.model;

import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import java.util.UUID;

public record CardScanResult(UUID parkingLotId, UUID laneId, LaneDirection direction, String cardUid) {
}
