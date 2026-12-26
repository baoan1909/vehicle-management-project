package com.ban.vehicle_management.application.hardware.device.usecase;

import com.ban.vehicle_management.application.hardware.device.model.CardScanCommand;
import com.ban.vehicle_management.application.hardware.device.model.CardScanResult;
import com.ban.vehicle_management.application.hardware.device.port.out.BarrierCommandStorePortOut;
import com.ban.vehicle_management.application.hardware.device.port.in.CardScanPortIn;
import com.ban.vehicle_management.application.hardware.device.port.out.DevicePortOut;
import com.ban.vehicle_management.application.hardware.device.port.out.DeviceScanTokenPortOut;
import com.ban.vehicle_management.application.parking.lane.port.out.LanePortOut;
import com.ban.vehicle_management.application.parking.parkingsession.service.ParkingCardValidationService;
import com.ban.vehicle_management.application.parking.realtime.model.ParkingRealtimeEvent;
import com.ban.vehicle_management.application.parking.realtime.port.out.ParkingRealtimePublisherPortOut;
import com.ban.vehicle_management.domain.hardware.device.model.Device;
import com.ban.vehicle_management.domain.parking.lane.model.Lane;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceType;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.TextValidationUtils;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CardScanUseCaseImpl implements CardScanPortIn {

    private final DevicePortOut devices;
    private final DeviceScanTokenPortOut tokenVerifier;
    private final LanePortOut lanes;
    private final ParkingCardValidationService cardValidationService;
    private final ParkingRealtimePublisherPortOut publisher;
    private final BarrierCommandStorePortOut barrierCommands;

    public CardScanUseCaseImpl(DevicePortOut devices, DeviceScanTokenPortOut tokenVerifier,
                               LanePortOut lanes, ParkingCardValidationService cardValidationService,
                               ParkingRealtimePublisherPortOut publisher,
                               BarrierCommandStorePortOut barrierCommands) {
        this.devices = devices;
        this.tokenVerifier = tokenVerifier;
        this.lanes = lanes;
        this.cardValidationService = cardValidationService;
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
        String cardUid = cardValidationService.normalizeCardUid(command.cardUid());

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
        CardScanResult result = new CardScanResult(device.getParkingLotId(), laneId, command.direction(), cardUid);
        try {
            cardValidationService.validateCard(device.getParkingLotId(), cardUid, command.direction());
        } catch (BadRequestException | NotFoundException | ConflictException exception) {
            publishScan(result, deviceCode, exception.getMessage());
            throw exception;
        }
        publishScan(result, deviceCode, null);
        barrierCommands.rememberScan(device.getDeviceCode(), cardUid, laneId, command.direction());
        return result;
    }

    private void publishScan(CardScanResult scan, String deviceCode, String errorMessage) {
        Map<String, String> summary = new HashMap<>();
        summary.put("laneId", scan.laneId().toString());
        summary.put("direction", scan.direction().name());
        summary.put("deviceCode", deviceCode);
        summary.put("cardUid", scan.cardUid());
        if (errorMessage != null) summary.put("errorMessage", errorMessage);
        // A rejected card is still a physical scan. Deliver its reason to the reader's restricted
        // lot channel while preserving the HTTP error returned to ESP and withholding barrier access.
        publisher.publish(new ParkingRealtimeEvent("RFID_CARD_SCANNED", scan.parkingLotId(), null,
                null, null, errorMessage == null ? "ACCEPTED" : "REJECTED", null, summary));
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
