package com.ban.vehicle_management.application.hardware.device.model;

import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;

public record CardScanCommand(String deviceCode, String cardUid, LaneDirection direction) {
}
