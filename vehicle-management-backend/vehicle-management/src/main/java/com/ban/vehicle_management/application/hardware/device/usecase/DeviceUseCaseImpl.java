package com.ban.vehicle_management.application.hardware.device.usecase;

import com.ban.vehicle_management.application.hardware.device.port.in.DevicePortIn;
import com.ban.vehicle_management.application.hardware.device.port.out.DevicePortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.notification.notification.model.BroadcastNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.model.NotificationAudience;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.domain.hardware.device.model.Device;
import com.ban.vehicle_management.domain.hardware.device.model.DeviceLaneOption;
import com.ban.vehicle_management.domain.hardware.device.policy.DevicePolicy;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceType;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import org.springframework.security.access.AccessDeniedException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.IdentifierGenerationUtils;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceUseCaseImpl implements DevicePortIn {

    private static final String DEVICE_CREATE_ALL = "DEVICE_CREATE_ALL";
    private static final String DEVICE_READ_ALL = "DEVICE_READ_ALL";
    private static final String DEVICE_UPDATE_ALL = "DEVICE_UPDATE_ALL";
    private static final String DEVICE_STATUS_UPDATE_ALL = "DEVICE_STATUS_UPDATE_ALL";
    private static final String DEVICE_DELETE_ALL = "DEVICE_DELETE_ALL";

    private final CurrentAccountPortIn currentAccountPortIn;
    private final DevicePortOut devicePortOut;
    private final ParkingLotPortOut parkingLotPortOut;
    private final OrganizationAccessGuard organizationAccessGuard;
    private final NotificationPortIn notificationPortIn;
    private final DevicePolicy devicePolicy = new DevicePolicy();

    public DeviceUseCaseImpl(
            CurrentAccountPortIn currentAccountPortIn,
            DevicePortOut devicePortOut,
            ParkingLotPortOut parkingLotPortOut,
            OrganizationAccessGuard organizationAccessGuard,
            NotificationPortIn notificationPortIn
    ) {
        this.currentAccountPortIn = currentAccountPortIn;
        this.devicePortOut = devicePortOut;
        this.parkingLotPortOut = parkingLotPortOut;
        this.organizationAccessGuard = organizationAccessGuard;
        this.notificationPortIn = notificationPortIn;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Device> getCardReaderOptions(UUID parkingLotId) {
        if (!currentAccountPortIn.hasPermission("PARKING_SESSION_CHECK_IN_ALL")
                && !currentAccountPortIn.hasPermission("PARKING_SESSION_CHECK_OUT_ALL")) {
            throw new AccessDeniedException("Không có quyền sử dụng đầu đọc thẻ để vận hành vào/ra.");
        }
        if (parkingLotId == null) throw new BadRequestException("Vui lòng chọn bãi xe.");
        ensureCanReadParkingLot(parkingLotId);
        return devicePortOut.findAll(parkingLotId, null, DeviceType.CARD_READER,
                        DeviceStatus.ACTIVE, null, Set.of(parkingLotId)).stream()
                .filter(device -> parkingLotId.equals(device.getParkingLotId())
                        && device.getDeviceType() == DeviceType.CARD_READER
                        && device.getStatus() == DeviceStatus.ACTIVE)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeviceLaneOption> getLaneOptions(UUID parkingLotId) {
        currentAccountPortIn.requirePermission(DEVICE_READ_ALL);
        Set<UUID> scope;
        if (parkingLotId != null) {
            ensureCanReadParkingLot(parkingLotId);
            scope = Set.of(parkingLotId);
        } else {
            scope = organizationAccessGuard.resolveAccessibleParkingLotIds(parkingLotPortOut);
        }
        if (scope != null && scope.isEmpty()) return List.of();
        return devicePortOut.findLaneOptions(scope).stream()
                .filter(lane -> scope == null || scope.contains(lane.parkingLotId()))
                .toList();
    }

    @Override
    @Transactional
    public Device createDevice(Device device) {
        currentAccountPortIn.requirePermission(DEVICE_CREATE_ALL);

        UUID deviceId = UUID.randomUUID();
        device.setDeviceId(deviceId);
        if (device.getDeviceType() != null) {
            device.setDeviceCode(IdentifierGenerationUtils.generateDeviceCode(deviceId, device.getDeviceType()));
        }
        devicePolicy.initializeNew(device);
        ensureParkingLotAvailable(device.getParkingLotId());
        ensureLaneBelongsToParkingLotIfPresent(device);
        ensureDeviceCodeNotExists(device.getDeviceCode());

        return devicePortOut.save(device);
    }

    @Override
    @Transactional(readOnly = true)
    public Device getDeviceById(UUID deviceId) {
        currentAccountPortIn.requirePermission(DEVICE_READ_ALL);
        Device device = findExistingDevice(deviceId);
        ensureCanReadParkingLot(device.getParkingLotId());
        return device;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Device> getDevices(
            UUID parkingLotId,
            UUID laneId,
            DeviceType deviceType,
            DeviceStatus status,
            String keyword
    ) {
        currentAccountPortIn.requirePermission(DEVICE_READ_ALL);

        if (parkingLotId != null) {
            ensureCanReadParkingLot(parkingLotId);
        }
        Set<UUID> accessibleParkingLotIds = organizationAccessGuard.resolveAccessibleParkingLotIds(parkingLotPortOut);
        return devicePortOut.findAll(
                parkingLotId,
                laneId,
                deviceType,
                status,
                normalizeKeyword(keyword),
                accessibleParkingLotIds
        ).stream()
                .filter(device -> accessibleParkingLotIds == null
                        || accessibleParkingLotIds.contains(device.getParkingLotId()))
                .toList();
    }

    @Override
    @Transactional
    public Device updateDevice(UUID deviceId, Device request) {
        currentAccountPortIn.requirePermission(DEVICE_UPDATE_ALL);

        Device existing = findExistingDevice(deviceId);
        ensureCanConfigureParkingLot(existing.getParkingLotId());

        request.setDeviceId(existing.getDeviceId());
        request.setStatus(existing.getStatus());
        request.setDeviceCode(existing.getDeviceCode());

        devicePolicy.validateForUpdate(request);
        ensureParkingLotAvailable(request.getParkingLotId());
        ensureLaneBelongsToParkingLotIfPresent(request);

        existing.setParkingLotId(request.getParkingLotId());
        existing.setLaneId(request.getLaneId());
        existing.setDeviceType(request.getDeviceType());
        existing.setName(request.getName());
        existing.setIpAddress(request.getIpAddress());
        existing.setConfig(request.getConfig());

        return devicePortOut.save(existing);
    }

    @Override
    @Transactional
    public Device activateDevice(UUID deviceId) {
        currentAccountPortIn.requirePermission(DEVICE_STATUS_UPDATE_ALL);

        Device existing = findExistingDevice(deviceId);
        ensureCanConfigureParkingLot(existing.getParkingLotId());

        if (existing.getStatus() == DeviceStatus.ACTIVE) {
            return existing;
        }

        ensureParkingLotAvailable(existing.getParkingLotId());
        ensureLaneOperationalIfPresent(existing);

        devicePolicy.activate(existing);

        return devicePortOut.save(existing);
    }

    @Override
    @Transactional
    public Device markDeviceOffline(UUID deviceId) {
        currentAccountPortIn.requirePermission(DEVICE_STATUS_UPDATE_ALL);

        Device existing = findExistingDevice(deviceId);
        ensureCanConfigureParkingLot(existing.getParkingLotId());

        if (existing.getStatus() == DeviceStatus.OFFLINE) {
            return existing;
        }

        devicePolicy.offline(existing);

        Device savedDevice = devicePortOut.save(existing);
        notifyDeviceAlert(savedDevice, NotificationType.DEVICE_OFFLINE, "Thiết bị offline", "Thiết bị " + savedDevice.getName() + " đang offline.");
        return savedDevice;
    }

    @Override
    @Transactional
    public Device markDeviceMaintenance(UUID deviceId) {
        currentAccountPortIn.requirePermission(DEVICE_STATUS_UPDATE_ALL);

        Device existing = findExistingDevice(deviceId);
        ensureCanConfigureParkingLot(existing.getParkingLotId());

        if (existing.getStatus() == DeviceStatus.MAINTENANCE) {
            return existing;
        }

        devicePolicy.maintenance(existing);

        Device savedDevice = devicePortOut.save(existing);
        notifyDeviceAlert(savedDevice, NotificationType.DEVICE_MAINTENANCE, "Thiết bị bảo trì", "Thiết bị " + savedDevice.getName() + " đã chuyển sang trạng thái bảo trì.");
        return savedDevice;
    }

    @Override
    @Transactional
    public void deleteDevice(UUID deviceId) {
        currentAccountPortIn.requirePermission(DEVICE_DELETE_ALL);

        Device existing = findExistingDevice(deviceId);
        ensureCanConfigureParkingLot(existing.getParkingLotId());

        if (existing.getStatus() == DeviceStatus.RETIRED) {
            return;
        }

        devicePolicy.retire(existing);
        devicePortOut.save(existing);
    }

    private Device findExistingDevice(UUID deviceId) {
        return devicePortOut.findById(deviceId)
                .orElseThrow(() ->
                        new NotFoundException("Device not found")
                );
    }

    private void ensureParkingLotAvailable(UUID parkingLotId) {
        ParkingLot parkingLot = parkingLotPortOut.findById(parkingLotId)
                .orElseThrow(() ->
                        new NotFoundException("Parking lot not found")
                );
        organizationAccessGuard.ensureCanConfigureParkingLot(parkingLot);

        if (parkingLot.getStatus() == ParkingLotStatus.CLOSED) {
            throw new ConflictException(
                    "Cannot use device for a closed parking lot"
            );
        }
    }

    private void ensureCanReadParkingLot(UUID parkingLotId) {
        organizationAccessGuard.ensureCanAccessParkingLot(findParkingLot(parkingLotId));
    }

    private void ensureCanConfigureParkingLot(UUID parkingLotId) {
        organizationAccessGuard.ensureCanConfigureParkingLot(findParkingLot(parkingLotId));
    }

    private ParkingLot findParkingLot(UUID parkingLotId) {
        return parkingLotPortOut.findById(parkingLotId)
                .orElseThrow(() -> new NotFoundException("Parking lot not found"));
    }

    private void ensureLaneBelongsToParkingLotIfPresent(Device device) {
        if (device.getLaneId() == null) {
            return;
        }

        boolean exists = devicePortOut.existsLaneInParkingLot(
                device.getLaneId(),
                device.getParkingLotId()
        );

        if (!exists) {
            throw new ConflictException(
                    "Lane does not belong to parking lot"
            );
        }
    }

    private void ensureLaneOperationalIfPresent(Device device) {
        if (device.getLaneId() == null) {
            return;
        }

        boolean exists = devicePortOut.existsNonClosedLaneById(
                device.getLaneId()
        );

        if (!exists) {
            throw new ConflictException(
                    "Cannot activate device for a closed lane"
            );
        }
    }

    private void ensureDeviceCodeNotExists(String deviceCode) {
        if (devicePortOut.existsByDeviceCode(deviceCode)) {
            throw new ConflictException("Device code already exists");
        }
    }

    private String normalizeKeyword(String keyword) {
        return keyword == null || keyword.isBlank()
                ? null
                : keyword.trim();
    }

    private void notifyDeviceAlert(
            Device device,
            NotificationType notificationType,
            String title,
            String message
    ) {
        if (notificationPortIn == null) {
            return;
        }
        notificationPortIn.sendBroadcastWebNotification(new BroadcastNotificationCommand(
                false,
                NotificationAudience.OPERATIONS,
                null,
                null,
                notificationType,
                title,
                message,
                null,
                "hardware",
                "devices",
                device.getDeviceId()
        ));
    }
}
