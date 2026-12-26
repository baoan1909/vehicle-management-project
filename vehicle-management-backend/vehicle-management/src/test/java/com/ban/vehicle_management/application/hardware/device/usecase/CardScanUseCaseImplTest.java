package com.ban.vehicle_management.application.hardware.device.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import com.ban.vehicle_management.application.parking.parkingsession.service.ParkingCardValidationService;

import com.ban.vehicle_management.application.hardware.device.model.CardScanCommand;
import com.ban.vehicle_management.application.hardware.device.port.out.BarrierCommandStorePortOut;
import com.ban.vehicle_management.application.hardware.device.port.out.DevicePortOut;
import com.ban.vehicle_management.application.hardware.device.port.out.DeviceScanTokenPortOut;
import com.ban.vehicle_management.application.parking.lane.port.out.LanePortOut;
import com.ban.vehicle_management.application.parking.realtime.model.ParkingRealtimeEvent;
import com.ban.vehicle_management.application.parking.realtime.port.out.ParkingRealtimePublisherPortOut;
import com.ban.vehicle_management.domain.hardware.device.model.Device;
import com.ban.vehicle_management.domain.parking.lane.model.Lane;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceType;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CardScanUseCaseImplTest {

    @Mock private DevicePortOut devices;
    @Mock private DeviceScanTokenPortOut tokenVerifier;
    @Mock private LanePortOut lanes;
    @Mock private ParkingCardValidationService cardValidationService;
    @Mock private ParkingRealtimePublisherPortOut publisher;
    @Mock private BarrierCommandStorePortOut barrierCommands;
    @InjectMocks private CardScanUseCaseImpl useCase;

    private final UUID lotId = UUID.randomUUID();
    private final UUID inLaneId = UUID.randomUUID();
    private final UUID outLaneId = UUID.randomUUID();
    private final String uid = UUID.randomUUID().toString();
    private Device device;

    @BeforeEach
    void setUp() {
        device = new Device();
        device.setDeviceCode("RFID_TEST");
        device.setDeviceType(DeviceType.CARD_READER);
        device.setStatus(DeviceStatus.ACTIVE);
        device.setParkingLotId(lotId);
        device.setConfig(Map.of("checkInLaneId", inLaneId.toString(), "checkOutLaneId", outLaneId.toString()));
        when(cardValidationService.normalizeCardUid(uid)).thenReturn(uid);
        when(devices.findByDeviceCode("RFID_TEST")).thenReturn(Optional.of(device));
    }

    @Test
    void acceptedCheckInPublishesOnlyToConfiguredLane() {
        stubLane(inLaneId, LaneDirection.IN);
        var result = useCase.accept(new CardScanCommand("RFID_TEST", uid, LaneDirection.IN), "test-key");

        assertEquals(inLaneId, result.laneId());
        ArgumentCaptor<ParkingRealtimeEvent> event = ArgumentCaptor.forClass(ParkingRealtimeEvent.class);
        verify(publisher).publish(event.capture());
        assertEquals("RFID_CARD_SCANNED", event.getValue().eventType());
        assertEquals("ACCEPTED", event.getValue().status());
        assertEquals(inLaneId.toString(), event.getValue().summary().get("laneId"));
        assertEquals(uid, event.getValue().summary().get("cardUid"));
        verify(barrierCommands).rememberScan("RFID_TEST", uid, inLaneId, LaneDirection.IN);
    }

    @Test
    void acceptedCheckOutUsesOutLane() {
        stubLane(outLaneId, LaneDirection.OUT);
        var result = useCase.accept(new CardScanCommand("RFID_TEST", uid, LaneDirection.OUT), "test-key");

        assertEquals(outLaneId, result.laneId());
        verify(barrierCommands).rememberScan("RFID_TEST", uid, outLaneId, LaneDirection.OUT);
        verify(publisher).publish(any(ParkingRealtimeEvent.class));
    }

    @Test
    void rejectedCardStillReachesWebForValidationButNeverAuthorizesBarrier() {
        stubLane(inLaneId, LaneDirection.IN);
        doThrow(new ConflictException("Thẻ không thuộc bãi xe đang chọn."))
                .when(cardValidationService).validateCard(lotId, uid, LaneDirection.IN);
        assertThrows(ConflictException.class,
                () -> useCase.accept(new CardScanCommand("RFID_TEST", uid, LaneDirection.IN), "test-key"));
        ArgumentCaptor<ParkingRealtimeEvent> event = ArgumentCaptor.forClass(ParkingRealtimeEvent.class);
        verify(publisher).publish(event.capture());
        assertEquals("REJECTED", event.getValue().status());
        assertEquals(lotId, event.getValue().parkingLotId());
        assertEquals(uid, event.getValue().summary().get("cardUid"));
        assertEquals("Thẻ không thuộc bãi xe đang chọn.", event.getValue().summary().get("errorMessage"));
        verify(barrierCommands, never()).rememberScan(any(), any(), any(), any());
    }

    @Test
    void repeatedPhysicalScanOfSameCardGetsNewEventAndRevalidates() {
        stubLane(inLaneId, LaneDirection.IN);
        var command = new CardScanCommand("RFID_TEST", uid, LaneDirection.IN);
        useCase.accept(command, "test-key");
        useCase.accept(command, "test-key");
        verify(cardValidationService, times(2)).validateCard(lotId, uid, LaneDirection.IN);
        ArgumentCaptor<ParkingRealtimeEvent> events = ArgumentCaptor.forClass(ParkingRealtimeEvent.class);
        verify(publisher, times(2)).publish(events.capture());
        assertNotEquals(events.getAllValues().get(0).eventId(), events.getAllValues().get(1).eventId());
    }

    @Test
    void invalidReaderLaneDoesNotForwardAnyScan() {
        stubLane(inLaneId, LaneDirection.IN);
        when(devices.existsLaneInParkingLot(inLaneId, lotId)).thenReturn(false);
        assertThrows(ConflictException.class,
                () -> useCase.accept(new CardScanCommand("RFID_TEST", uid, LaneDirection.IN), "test-key"));
        verify(publisher, never()).publish(any());
        verify(cardValidationService, never()).validateCard(any(), any(), any());
    }

    private void stubLane(UUID laneId, LaneDirection direction) {
        Lane lane = new Lane();
        lane.setLaneId(laneId);
        lane.setDirection(direction);
        lane.setStatus(LaneStatus.ACTIVE);
        when(lanes.findById(laneId)).thenReturn(Optional.of(lane));
        when(devices.existsLaneInParkingLot(laneId, lotId)).thenReturn(true);
    }
}
