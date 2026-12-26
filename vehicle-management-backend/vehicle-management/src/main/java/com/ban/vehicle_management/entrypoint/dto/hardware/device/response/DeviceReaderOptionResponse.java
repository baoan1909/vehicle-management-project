package com.ban.vehicle_management.entrypoint.dto.hardware.device.response;

import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class DeviceReaderOptionResponse {
    private UUID deviceId;
    private UUID parkingLotId;
    private String deviceCode;
    private String name;
}
