package com.ban.vehicle_management.application.hardware.device.usecase;

import com.ban.vehicle_management.application.hardware.device.model.BarrierCommand;
import com.ban.vehicle_management.application.hardware.device.port.in.BarrierCommandPortIn;
import com.ban.vehicle_management.application.hardware.device.port.out.BarrierCommandStorePortOut;
import com.ban.vehicle_management.application.hardware.device.port.out.DevicePortOut;
import com.ban.vehicle_management.application.hardware.device.port.out.DeviceScanTokenPortOut;
import com.ban.vehicle_management.domain.hardware.device.model.Device;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceType;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.TextValidationUtils;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class BarrierCommandUseCaseImpl implements BarrierCommandPortIn {
    private static final Logger LOGGER = LoggerFactory.getLogger(BarrierCommandUseCaseImpl.class);
    private final BarrierCommandStorePortOut store;
    private final DevicePortOut devices;
    private final DeviceScanTokenPortOut tokenVerifier;

    public BarrierCommandUseCaseImpl(BarrierCommandStorePortOut store, DevicePortOut devices,
                                     DeviceScanTokenPortOut tokenVerifier) {
        this.store = store;
        this.devices = devices;
        this.tokenVerifier = tokenVerifier;
    }

    @Override
    public void scheduleAfterCommit(String cardUid, UUID laneId, LaneDirection direction, UUID eventId) {
        if (cardUid == null || laneId == null || eventId == null) return;
        Runnable issue = () -> {
            try {
                store.consumeScan(cardUid, laneId, direction)
                        .ifPresent(deviceCode -> store.enqueue(deviceCode, eventId));
            } catch (RuntimeException exception) {
                LOGGER.error("Could not issue barrier command for parking event {}", eventId, exception);
            }
        };
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            issue.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                issue.run();
            }
        });
    }

    @Override
    public Optional<BarrierCommand> pending(String rawDeviceCode, String deviceToken) {
        return store.pending(verifiedDeviceCode(rawDeviceCode, deviceToken));
    }

    @Override
    public void acknowledge(String rawDeviceCode, UUID commandId, String deviceToken) {
        store.acknowledge(verifiedDeviceCode(rawDeviceCode, deviceToken), commandId);
    }

    private String verifiedDeviceCode(String rawDeviceCode, String deviceToken) {
        tokenVerifier.verify(deviceToken);
        String deviceCode = TextValidationUtils.normalizeRequiredText(rawDeviceCode, "deviceCode", 50);
        Device device = devices.findByDeviceCode(deviceCode)
                .orElseThrow(() -> new NotFoundException("Card reader not found"));
        if (device.getDeviceType() != DeviceType.CARD_READER || device.getStatus() != DeviceStatus.ACTIVE) {
            throw new ConflictException("Card reader is not active");
        }
        return device.getDeviceCode();
    }
}
