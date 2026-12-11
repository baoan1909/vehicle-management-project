package com.ban.vehicle_management.application.hardware.device.port.out;

import com.ban.vehicle_management.application.hardware.device.model.BarrierCommand;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import java.util.Optional;
import java.util.UUID;

public interface BarrierCommandStorePortOut {
    void rememberScan(String deviceCode, String cardUid, UUID laneId, LaneDirection direction);

    Optional<String> consumeScan(String cardUid, UUID laneId, LaneDirection direction);

    void enqueue(String deviceCode, UUID eventId);

    Optional<BarrierCommand> pending(String deviceCode);

    void acknowledge(String deviceCode, UUID commandId);
}
