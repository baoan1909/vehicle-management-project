package com.ban.vehicle_management.application.hardware.device.port.in;

import com.ban.vehicle_management.application.hardware.device.model.CardScanCommand;
import com.ban.vehicle_management.application.hardware.device.model.CardScanResult;

public interface CardScanPortIn {
    CardScanResult accept(CardScanCommand command, String deviceToken);
}
