package com.ban.vehicle_management.application.hardware.device.usecase;

import com.ban.vehicle_management.application.accesscontrol.card.port.out.CardPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.catalog.cardtype.port.out.CardTypePortOut;
import com.ban.vehicle_management.application.hardware.device.model.CardScanCommand;
import com.ban.vehicle_management.application.hardware.device.model.CardScanResult;
import com.ban.vehicle_management.application.hardware.device.port.out.BarrierCommandStorePortOut;
import com.ban.vehicle_management.application.hardware.device.port.in.CardScanPortIn;
import com.ban.vehicle_management.application.hardware.device.port.out.DevicePortOut;
import com.ban.vehicle_management.application.hardware.device.port.out.DeviceScanTokenPortOut;
import com.ban.vehicle_management.application.parking.lane.port.out.LanePortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.parking.realtime.model.ParkingRealtimeEvent;
import com.ban.vehicle_management.application.parking.realtime.port.out.ParkingRealtimePublisherPortOut;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.hardware.device.model.Device;
import com.ban.vehicle_management.domain.parking.lane.model.Lane;
import com.ban.vehicle_management.domain.parking.parkingsession.policy.ParkingCheckInPolicy;
import com.ban.vehicle_management.domain.parking.parkingsession.policy.ParkingCheckOutPolicy;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceType;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.TextValidationUtils;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CardScanUseCaseImpl implements CardScanPortIn {

    private final DevicePortOut devices;
    private final DeviceScanTokenPortOut tokenVerifier;
    private final LanePortOut lanes;
    private final CardPortOut cards;
    private final CardTypePortOut cardTypes;
    private final SubscriptionPortOut subscriptions;
    private final ParkingSessionPortOut sessions;
    private final ParkingRealtimePublisherPortOut publisher;
    private final BarrierCommandStorePortOut barrierCommands;
    private final ParkingCheckInPolicy checkInPolicy = new ParkingCheckInPolicy();
    private final ParkingCheckOutPolicy checkOutPolicy = new ParkingCheckOutPolicy();

    public CardScanUseCaseImpl(DevicePortOut devices, DeviceScanTokenPortOut tokenVerifier,
                               LanePortOut lanes, CardPortOut cards,
                               CardTypePortOut cardTypes, SubscriptionPortOut subscriptions,
                               ParkingSessionPortOut sessions, ParkingRealtimePublisherPortOut publisher,
                               BarrierCommandStorePortOut barrierCommands) {
        this.devices = devices;
        this.tokenVerifier = tokenVerifier;
        this.lanes = lanes;
        this.cards = cards;
        this.cardTypes = cardTypes;
        this.subscriptions = subscriptions;
        this.sessions = sessions;
        this.publisher = publisher;
        this.barrierCommands = barrierCommands;
    }

    @Override
    @Transactional(readOnly = true)
    public CardScanResult accept(CardScanCommand command, String deviceToken) {
        tokenVerifier.verify(deviceToken);
        if (command == null || (command.direction() != LaneDirection.IN && command.direction() != LaneDirection.OUT)) {
            throw new BadRequestException("direction must be IN or OUT");
        }
        String deviceCode = TextValidationUtils.normalizeRequiredText(command.deviceCode(), "deviceCode", 50);
        String suppliedCardUid = TextValidationUtils.normalizeRequiredText(command.cardUid(), "cardUid", 100);
        String cardUid;
        try {
            cardUid = UUID.fromString(suppliedCardUid).toString();
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("cardUid must be the UUID stored in card blocks 4-6");
        }
        if (suppliedCardUid.length() != 36 || !cardUid.equalsIgnoreCase(suppliedCardUid)) {
            throw new BadRequestException("cardUid must be a 36-character UUID");
        }

        Device device = devices.findByDeviceCode(deviceCode)
                .orElseThrow(() -> new NotFoundException("Card reader not found"));
        if (device.getDeviceType() != DeviceType.CARD_READER || device.getStatus() != DeviceStatus.ACTIVE) {
            throw new ConflictException("Card reader is not active");
        }
        UUID laneId = configuredLane(device, command.direction());
        Lane lane = lanes.findById(laneId)
                .orElseThrow(() -> new NotFoundException("Configured lane not found"));
        if (!devices.existsLaneInParkingLot(laneId, device.getParkingLotId())
                || lane.getStatus() != LaneStatus.ACTIVE
                || lane.getDirection() != command.direction()) {
            throw new ConflictException("Configured lane is unavailable for this direction");
        }
        Card card = cards.findByUid(cardUid)
                .orElseThrow(() -> new NotFoundException("Card not found"));
        if (!device.getParkingLotId().equals(card.getParkingLotId())) {
            throw new ConflictException("Card is not assigned to this parking lot");
        }
        if (command.direction() == LaneDirection.IN) {
            var cardType = cardTypes.findById(card.getCardTypeId())
                    .orElseThrow(() -> new NotFoundException("Card type not found"));
            checkInPolicy.validateCardCanEnter(card, cardType);
            if (checkInPolicy.isSubscriptionCard(cardType)) {
                var subscription = subscriptions.findActiveByCardId(card.getCardId(),
                        DateTimeUtils.toVietnamLocalDate(Instant.now()))
                        .orElseThrow(() -> new ConflictException("Active subscription not found for card"));
                if (Boolean.TRUE.equals(subscription.getAccessBlocked())) {
                    throw new ConflictException("Subscription access is blocked");
                }
            }
        } else {
            checkOutPolicy.validateCardCanExit(card);
            var session = sessions.findOpenByCardId(card.getCardId())
                    .orElseThrow(() -> new ConflictException("Open parking session not found for card"));
            if (session.getParkingLotId() != null
                    && !device.getParkingLotId().equals(session.getParkingLotId())) {
                throw new ConflictException("Open parking session belongs to another parking lot");
            }
        }

        CardScanResult result = new CardScanResult(device.getParkingLotId(), laneId, command.direction(), cardUid);
        publisher.publish(new ParkingRealtimeEvent("RFID_CARD_SCANNED", result.parkingLotId(), null,
                null, null, null, null, Map.of(
                        "laneId", laneId.toString(),
                        "direction", command.direction().name(),
                        "deviceCode", deviceCode,
                        "cardUid", cardUid)));
        barrierCommands.rememberScan(device.getDeviceCode(), cardUid, laneId, command.direction());
        return result;
    }

    private UUID configuredLane(Device device, LaneDirection direction) {
        String key = direction == LaneDirection.IN ? "checkInLaneId" : "checkOutLaneId";
        Object value = device.getConfig() == null ? null : device.getConfig().get(key);
        if (!(value instanceof String text)) {
            throw new ConflictException("Card reader config must contain " + key);
        }
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException exception) {
            throw new ConflictException("Card reader config has invalid " + key);
        }
    }
}
