package com.ban.vehicle_management.application.hardware.device.port.out;

import com.ban.vehicle_management.domain.hardware.device.model.Device;
import com.ban.vehicle_management.domain.hardware.device.model.DeviceLaneOption;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceType;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface DevicePortOut {

    List<DeviceLaneOption> findLaneOptions(Set<UUID> accessibleParkingLotIds);
    Device save(Device device);

    Optional<Device> findById(UUID deviceId);

    Optional<Device> findByDeviceCode(String deviceCode);

    List<Device> findAll(
            UUID parkingLotId,
            UUID laneId,
            DeviceType deviceType,
            DeviceStatus status,
            String keyword,
            Set<UUID> accessibleParkingLotIds
    );

    boolean existsByDeviceCode(String deviceCode);

    boolean existsByDeviceCodeAndDeviceIdNot(
            String deviceCode,
            UUID deviceId
    );

    boolean existsLaneInParkingLot(UUID laneId, UUID parkingLotId);

    boolean existsNonClosedLaneById(UUID laneId);
}
