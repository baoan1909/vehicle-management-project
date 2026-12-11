package com.ban.vehicle_management.entrypoint.dto.hardware.device.request;

import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;

public record CreateCardScanRequest(String deviceCode, String cardUid, LaneDirection direction) {
}
