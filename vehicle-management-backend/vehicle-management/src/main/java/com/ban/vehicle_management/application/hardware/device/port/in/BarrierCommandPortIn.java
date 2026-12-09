package com.ban.vehicle_management.application.hardware.device.port.in;

import com.ban.vehicle_management.application.hardware.device.model.BarrierCommand;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import java.util.Optional;
import java.util.UUID;

public interface BarrierCommandPortIn {
    void scheduleAfterCommit(String cardUid, UUID laneId, LaneDirection direction, UUID eventId);

    Optional<BarrierCommand> pending(String deviceCode, String deviceToken);

    void acknowledge(String deviceCode, UUID commandId, String deviceToken);
}
