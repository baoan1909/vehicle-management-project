package com.ban.vehicle_management.application.hardware.device.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.accesscontrol.card.port.out.CardPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.catalog.cardtype.port.out.CardTypePortOut;
import com.ban.vehicle_management.application.hardware.device.model.CardScanCommand;
import com.ban.vehicle_management.application.hardware.device.port.out.BarrierCommandStorePortOut;
import com.ban.vehicle_management.application.hardware.device.port.out.DevicePortOut;
import com.ban.vehicle_management.application.hardware.device.port.out.DeviceScanTokenPortOut;
import com.ban.vehicle_management.application.parking.lane.port.out.LanePortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.parking.realtime.model.ParkingRealtimeEvent;
import com.ban.vehicle_management.application.parking.realtime.port.out.ParkingRealtimePublisherPortOut;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.domain.catalog.cardtype.model.CardType;
import com.ban.vehicle_management.domain.hardware.device.model.Device;
import com.ban.vehicle_management.domain.parking.lane.model.Lane;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.CardStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceType;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.LocalDate;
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
    @Mock private CardPortOut cards;
    @Mock private CardTypePortOut cardTypes;
    @Mock private SubscriptionPortOut subscriptions;
    @Mock private ParkingSessionPortOut sessions;
    @Mock private ParkingRealtimePublisherPortOut publisher;
    @Mock private BarrierCommandStorePortOut barrierCommands;
    @InjectMocks private CardScanUseCaseImpl useCase;

    private final UUID lotId = UUID.randomUUID();
    private final UUID inLaneId = UUID.randomUUID();
    private final UUID outLaneId = UUID.randomUUID();
    private final UUID cardTypeId = UUID.randomUUID();
    private final String uid = UUID.randomUUID().toString();
    private Device device;
    private Card card;

    @BeforeEach
    void setUp() {
        device = new Device();
        device.setDeviceCode("RFID_TEST");
        device.setDeviceType(DeviceType.CARD_READER);
        device.setStatus(DeviceStatus.ACTIVE);
        device.setParkingLotId(lotId);
        device.setConfig(Map.of("checkInLaneId", inLaneId.toString(), "checkOutLaneId", outLaneId.toString()));
        card = new Card();
        card.setCardId(UUID.randomUUID());
        card.setCardTypeId(cardTypeId);
        card.setParkingLotId(lotId);
        card.setUid(uid);
        when(devices.findByDeviceCode("RFID_TEST")).thenReturn(Optional.of(device));
    }

    @Test
    void acceptedCheckInPublishesOnlyToConfiguredLane() {
        stubLane(inLaneId, LaneDirection.IN);
        card.setStatus(CardStatus.AVAILABLE);
        when(cards.findByUid(uid)).thenReturn(Optional.of(card));
        CardType cardType = new CardType();
        cardType.setCode("VISITOR");
        when(cardTypes.findById(cardTypeId)).thenReturn(Optional.of(cardType));

        var result = useCase.accept(new CardScanCommand("RFID_TEST", uid, LaneDirection.IN), "test-key");

        assertEquals(inLaneId, result.laneId());
        ArgumentCaptor<ParkingRealtimeEvent> event = ArgumentCaptor.forClass(ParkingRealtimeEvent.class);
        verify(publisher).publish(event.capture());
        assertEquals("RFID_CARD_SCANNED", event.getValue().eventType());
        assertEquals(inLaneId.toString(), event.getValue().summary().get("laneId"));
        assertEquals(uid, event.getValue().summary().get("cardUid"));
        verify(barrierCommands).rememberScan("RFID_TEST", uid, inLaneId, LaneDirection.IN);
    }

    @Test
    void acceptedCheckOutUsesOutLane() {
        stubLane(outLaneId, LaneDirection.OUT);
        card.setStatus(CardStatus.IN_USE);
        when(cards.findByUid(uid)).thenReturn(Optional.of(card));
        ParkingSession session = new ParkingSession();
        session.setParkingLotId(lotId);
        when(sessions.findOpenByCardId(card.getCardId())).thenReturn(Optional.of(session));

        var result = useCase.accept(new CardScanCommand("RFID_TEST", uid, LaneDirection.OUT), "test-key");

        assertEquals(outLaneId, result.laneId());
        verify(barrierCommands).rememberScan("RFID_TEST", uid, outLaneId, LaneDirection.OUT);
        verify(publisher).publish(any(ParkingRealtimeEvent.class));
    }

    @Test
    void cardFromAnotherLotIsRejectedBeforePublishing() {
        stubLane(inLaneId, LaneDirection.IN);
        card.setParkingLotId(UUID.randomUUID());
        when(cards.findByUid(uid)).thenReturn(Optional.of(card));

        assertThrows(ConflictException.class,
                () -> useCase.accept(new CardScanCommand("RFID_TEST", uid, LaneDirection.IN), "test-key"));
        verify(publisher, never()).publish(any());
        verify(barrierCommands, never()).rememberScan(any(), any(), any(), any());
    }

    @Test
    void registeredCardWithoutActiveSubscriptionIsRejected() {
        stubLane(inLaneId, LaneDirection.IN);
        card.setStatus(CardStatus.ASSIGNED);
        when(cards.findByUid(uid)).thenReturn(Optional.of(card));
        CardType cardType = new CardType();
        cardType.setCode("REGISTERED");
        when(cardTypes.findById(cardTypeId)).thenReturn(Optional.of(cardType));
        when(subscriptions.findActiveByCardId(org.mockito.ArgumentMatchers.eq(card.getCardId()),
                any(LocalDate.class))).thenReturn(Optional.empty());

        assertThrows(ConflictException.class,
                () -> useCase.accept(new CardScanCommand("RFID_TEST", uid, LaneDirection.IN), "test-key"));
        verify(publisher, never()).publish(any());
        verify(barrierCommands, never()).rememberScan(any(), any(), any(), any());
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
