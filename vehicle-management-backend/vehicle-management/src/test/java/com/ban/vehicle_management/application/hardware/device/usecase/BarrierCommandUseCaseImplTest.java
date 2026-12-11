package com.ban.vehicle_management.application.hardware.device.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.hardware.device.model.BarrierCommand;
import com.ban.vehicle_management.application.hardware.device.port.out.BarrierCommandStorePortOut;
import com.ban.vehicle_management.application.hardware.device.port.out.DevicePortOut;
import com.ban.vehicle_management.application.hardware.device.port.out.DeviceScanTokenPortOut;
import com.ban.vehicle_management.domain.hardware.device.model.Device;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceType;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class BarrierCommandUseCaseImplTest {
    @Mock private BarrierCommandStorePortOut store;
    @Mock private DevicePortOut devices;
    @Mock private DeviceScanTokenPortOut tokenVerifier;

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void commandIsIssuedOnlyAfterSuccessfulCommitAndMatchingScan() {
        var useCase = new BarrierCommandUseCaseImpl(store, devices, tokenVerifier);
        UUID laneId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        String cardUid = UUID.randomUUID().toString();
        when(store.consumeScan(cardUid, laneId, LaneDirection.IN)).thenReturn(Optional.of("RFID_A"));
        TransactionSynchronizationManager.initSynchronization();

        useCase.scheduleAfterCommit(cardUid, laneId, LaneDirection.IN, eventId);
        verify(store, never()).enqueue("RFID_A", eventId);
        TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());

        verify(store).enqueue("RFID_A", eventId);
    }

    @Test
    void rolledBackOperationDoesNotIssueCommand() {
        var useCase = new BarrierCommandUseCaseImpl(store, devices, tokenVerifier);
        TransactionSynchronizationManager.initSynchronization();
        useCase.scheduleAfterCommit(UUID.randomUUID().toString(), UUID.randomUUID(),
                LaneDirection.OUT, UUID.randomUUID());

        TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCompletion(1));

        verify(store, never()).consumeScan(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void activeReaderCanFetchAndAcknowledgeItsOwnCommand() {
        var useCase = new BarrierCommandUseCaseImpl(store, devices, tokenVerifier);
        Device device = new Device();
        device.setDeviceCode("RFID_A");
        device.setDeviceType(DeviceType.CARD_READER);
        device.setStatus(DeviceStatus.ACTIVE);
        UUID commandId = UUID.randomUUID();
        when(devices.findByDeviceCode("RFID_A")).thenReturn(Optional.of(device));
        when(store.pending("RFID_A")).thenReturn(Optional.of(new BarrierCommand(commandId, "OPEN")));

        var command = useCase.pending("RFID_A", "device-key");
        useCase.acknowledge("RFID_A", commandId, "device-key");

        assertTrue(command.isPresent());
        assertEquals(commandId, command.orElseThrow().commandId());
        verify(tokenVerifier, org.mockito.Mockito.times(2)).verify("device-key");
        verify(store).acknowledge("RFID_A", commandId);
    }
}
