package com.ban.vehicle_management.application.parking.parkingsession.usecase;

import com.ban.vehicle_management.application.parking.customerreservation.port.out.CustomerReservationPortOut;
import com.ban.vehicle_management.domain.parking.customerreservation.model.CustomerReservation;

import com.ban.vehicle_management.application.accesscontrol.card.port.out.CardPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.service.SubscriptionQrTokenService;
import com.ban.vehicle_management.application.billing.invoice.port.out.InvoicePortOut;
import com.ban.vehicle_management.application.hardware.device.port.in.BarrierCommandPortIn;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.parking.gate.port.out.GatePortOut;
import com.ban.vehicle_management.application.parking.availability.ParkingAvailabilityQuery;
import com.ban.vehicle_management.application.parking.lane.port.out.LanePortOut;
import com.ban.vehicle_management.application.parking.parkingevent.port.out.ParkingEventPortOut;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.application.parking.realtime.ParkingRealtimeAfterCommit;
import com.ban.vehicle_management.application.parking.realtime.model.ParkingRealtimeEvent;
import com.ban.vehicle_management.application.parking.realtime.port.out.ParkingRealtimePublisherPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.authorization.ParkingSessionAccessGuard;
import com.ban.vehicle_management.application.parking.parkingsession.mapper.ParkingCheckOutMapper;
import com.ban.vehicle_management.application.parking.parkingsession.model.command.CheckOutCommand;
import com.ban.vehicle_management.application.parking.parkingsession.model.result.CheckOutPreviewResult;
import com.ban.vehicle_management.application.parking.parkingsession.model.result.CheckOutResult;
import com.ban.vehicle_management.application.parking.parkingsession.port.in.ParkingCheckoutCompletionPortIn;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.service.ParkingSessionChargeService;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.application.storage.model.StoreFileCommand;
import com.ban.vehicle_management.application.storage.model.StoredFile;
import com.ban.vehicle_management.application.storage.port.out.FileAccessPort;
import com.ban.vehicle_management.application.storage.config.StorageAccessTimeProperties;
import com.ban.vehicle_management.application.storage.port.out.FileStoragePort;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.accesscontrol.subscription.policy.SubscriptionQrPolicy;
import com.ban.vehicle_management.domain.accesscontrol.card.policy.CardPolicy;
import com.ban.vehicle_management.domain.billing.invoice.model.Invoice;
import com.ban.vehicle_management.domain.common.licenseplate.LicensePlatePolicy;
import com.ban.vehicle_management.domain.common.licenseplate.LicensePlateResolution;
import com.ban.vehicle_management.domain.billing.invoice.policy.InvoicePolicy;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.parking.gate.model.Gate;
import com.ban.vehicle_management.domain.parking.lane.model.Lane;
import com.ban.vehicle_management.domain.parking.parkingevent.model.ParkingEvent;
import com.ban.vehicle_management.domain.parking.parkingevent.policy.ParkingEventPolicy;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.domain.parking.parkingspace.policy.ParkingSpacePolicy;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.domain.parking.parkingsession.policy.ParkingCheckOutPolicy;
import com.ban.vehicle_management.domain.parking.parkingsession.policy.ParkingCheckoutPricePolicy;
import com.ban.vehicle_management.domain.parking.parkingsession.policy.ParkingLicensePlatePolicy;
import com.ban.vehicle_management.domain.parking.parkingsession.policy.ParkingSessionPolicy;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.shared.enumeration.billing.InvoiceStatus;
import com.ban.vehicle_management.shared.enumeration.billing.InvoicePurpose;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingEventType;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSessionStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceStatus;
import com.ban.vehicle_management.shared.enumeration.storage.StorageBucket;
import com.ban.vehicle_management.shared.enumeration.storage.StorageFolder;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import com.ban.vehicle_management.shared.utils.TextValidationUtils;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import io.micrometer.core.instrument.Metrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ParkingCheckOutUseCaseImpl implements ParkingCheckoutCompletionPortIn {

    private static final Logger LOGGER = LoggerFactory.getLogger(ParkingCheckOutUseCaseImpl.class);
    private static final String PARKING_EVENT_RESOURCE_TYPE = "parking.parking_events";
    private static final String CUSTOMER_TYPE_VISITOR = "VISITOR";
    private static final String CUSTOMER_TYPE_SUBSCRIPTION = "SUBSCRIPTION";
    private static final String BARRIER_ACTION_OPEN = "OPEN";
    private static final String BARRIER_ACTION_WAIT_PAYMENT = "WAIT_PAYMENT";
    private static final LocalTime DAY_REFERENCE_TIME = LocalTime.NOON;
    private static final LocalTime NIGHT_REFERENCE_TIME = LocalTime.MIDNIGHT;
    private static final DateTimeFormatter INVOICE_NO_TIME_FORMATTER = DateTimeFormatter
            .ofPattern("yyyyMMddHHmmss");
    private static final int MAX_QR_PAYLOAD_LENGTH = 128;
    private static final List<InvoiceStatus> ACTIVE_INVOICE_STATUSES = List.of(
            InvoiceStatus.UNPAID,
            InvoiceStatus.PAID
    );

    private final ParkingSessionAccessGuard parkingSessionAccessGuard;
    private final CurrentAccountPortIn currentAccountPortIn;
    private final CardPortOut cardPortOut;
    private final SubscriptionPortOut subscriptionPortOut;
    private final SubscriptionQrTokenService subscriptionQrTokenService;
    private final LanePortOut lanePortOut;
    private final GatePortOut gatePortOut;
    private final ZonePortOut zonePortOut;
    private final ParkingLotPortOut parkingLotPortOut;
    private final ParkingSessionPortOut parkingSessionPortOut;
    private final ParkingEventPortOut parkingEventPortOut;
    private final PriceRulePortOut priceRulePortOut;
    private final InvoicePortOut invoicePortOut;
    private final ParkingCheckOutMapper parkingCheckOutMapper;
    private final FileStoragePort fileStoragePort;
    private final FileAccessPort fileAccessPort;
    private final ParkingSpacePortOut parkingSpacePortOut;
    private final ParkingSpaceAllocationPortOut allocationPortOut;
    private final ParkingRealtimePublisherPortOut parkingRealtimePublisher;
    private final ParkingAvailabilityQuery availabilityQuery;
    private final ParkingSpacePolicy parkingSpacePolicy = new ParkingSpacePolicy();
    private int parkingImageReadUrlExpirySeconds = 900;
    private final CardPolicy cardPolicy = new CardPolicy();
    private final SubscriptionQrPolicy subscriptionQrPolicy = new SubscriptionQrPolicy();
    private final ParkingCheckOutPolicy parkingCheckOutPolicy = new ParkingCheckOutPolicy();
    private final ParkingCheckoutPricePolicy parkingCheckoutPricePolicy = new ParkingCheckoutPricePolicy();
    private CustomerReservationPortOut reservationPortOut;
    private ParkingSessionChargeService parkingSessionChargeService;
    private BarrierCommandPortIn barrierCommands;

    @Autowired
    public void setBarrierCommands(BarrierCommandPortIn barrierCommands) {
        this.barrierCommands = barrierCommands;
    }

    @Autowired
    public void setReservationPortOut(CustomerReservationPortOut reservationPortOut) {
        this.reservationPortOut = reservationPortOut;
    }

    @Autowired
    public void setParkingSessionChargeService(ParkingSessionChargeService parkingSessionChargeService) {
        this.parkingSessionChargeService = parkingSessionChargeService;
    }
    private final ParkingLicensePlatePolicy licensePlatePolicy = new ParkingLicensePlatePolicy();
    private final ParkingSessionPolicy parkingSessionPolicy = new ParkingSessionPolicy();
    private final LicensePlatePolicy licensePlateSnapshotPolicy = new LicensePlatePolicy();
    private final ParkingEventPolicy parkingEventPolicy = new ParkingEventPolicy();
    private final InvoicePolicy invoicePolicy = new InvoicePolicy();

    public ParkingCheckOutUseCaseImpl(
            ParkingSessionAccessGuard parkingSessionAccessGuard,
            CurrentAccountPortIn currentAccountPortIn,
            CardPortOut cardPortOut,
            LanePortOut lanePortOut,
            GatePortOut gatePortOut,
            ZonePortOut zonePortOut,
            ParkingLotPortOut parkingLotPortOut,
            ParkingSessionPortOut parkingSessionPortOut,
            ParkingEventPortOut parkingEventPortOut,
            PriceRulePortOut priceRulePortOut,
            InvoicePortOut invoicePortOut,
            ParkingCheckOutMapper parkingCheckOutMapper,
            FileStoragePort fileStoragePort,
            FileAccessPort fileAccessPort
    ) {
        this(parkingSessionAccessGuard, currentAccountPortIn, cardPortOut, lanePortOut, gatePortOut,
                zonePortOut, parkingLotPortOut, parkingSessionPortOut, parkingEventPortOut,
                priceRulePortOut, invoicePortOut, parkingCheckOutMapper, fileStoragePort,
                fileAccessPort, null, null, null, null, null, null);
    }

    @Autowired
    public ParkingCheckOutUseCaseImpl(
            ParkingSessionAccessGuard parkingSessionAccessGuard,
            CurrentAccountPortIn currentAccountPortIn,
            CardPortOut cardPortOut,
            LanePortOut lanePortOut,
            GatePortOut gatePortOut,
            ZonePortOut zonePortOut,
            ParkingLotPortOut parkingLotPortOut,
            ParkingSessionPortOut parkingSessionPortOut,
            ParkingEventPortOut parkingEventPortOut,
            PriceRulePortOut priceRulePortOut,
            InvoicePortOut invoicePortOut,
            ParkingCheckOutMapper parkingCheckOutMapper,
            FileStoragePort fileStoragePort,
            FileAccessPort fileAccessPort,
            ParkingSpacePortOut parkingSpacePortOut,
            ParkingSpaceAllocationPortOut allocationPortOut,
            ParkingRealtimePublisherPortOut parkingRealtimePublisher,
            ParkingAvailabilityQuery availabilityQuery,
            SubscriptionPortOut subscriptionPortOut,
            SubscriptionQrTokenService subscriptionQrTokenService
    ) {
        this.parkingSessionAccessGuard = parkingSessionAccessGuard;
        this.currentAccountPortIn = currentAccountPortIn;
        this.cardPortOut = cardPortOut;
        this.subscriptionPortOut = subscriptionPortOut;
        this.subscriptionQrTokenService = subscriptionQrTokenService;
        this.lanePortOut = lanePortOut;
        this.gatePortOut = gatePortOut;
        this.zonePortOut = zonePortOut;
        this.parkingLotPortOut = parkingLotPortOut;
        this.parkingSessionPortOut = parkingSessionPortOut;
        this.parkingEventPortOut = parkingEventPortOut;
        this.priceRulePortOut = priceRulePortOut;
        this.invoicePortOut = invoicePortOut;
        this.parkingCheckOutMapper = parkingCheckOutMapper;
        this.fileStoragePort = fileStoragePort;
        this.fileAccessPort = fileAccessPort;
        this.parkingSpacePortOut = parkingSpacePortOut;
        this.allocationPortOut = allocationPortOut;
        this.parkingRealtimePublisher = parkingRealtimePublisher;
        this.availabilityQuery = availabilityQuery;
    }

    public ParkingCheckOutUseCaseImpl(
            ParkingSessionAccessGuard parkingSessionAccessGuard,
            CurrentAccountPortIn currentAccountPortIn,
            CardPortOut cardPortOut,
            LanePortOut lanePortOut,
            GatePortOut gatePortOut,
            ZonePortOut zonePortOut,
            ParkingLotPortOut parkingLotPortOut,
            ParkingSessionPortOut parkingSessionPortOut,
            ParkingEventPortOut parkingEventPortOut,
            PriceRulePortOut priceRulePortOut,
            InvoicePortOut invoicePortOut,
            ParkingCheckOutMapper parkingCheckOutMapper,
            FileStoragePort fileStoragePort,
            FileAccessPort fileAccessPort,
            ParkingSpacePortOut parkingSpacePortOut,
            ParkingSpaceAllocationPortOut allocationPortOut,
            ParkingRealtimePublisherPortOut parkingRealtimePublisher
    ) {
        this(parkingSessionAccessGuard, currentAccountPortIn, cardPortOut, lanePortOut, gatePortOut,
                zonePortOut, parkingLotPortOut, parkingSessionPortOut, parkingEventPortOut,
                priceRulePortOut, invoicePortOut, parkingCheckOutMapper, fileStoragePort,
                fileAccessPort, parkingSpacePortOut, allocationPortOut, parkingRealtimePublisher,
                null, null, null);
    }

    @Autowired
    void configureStorageAccessTime(StorageAccessTimeProperties properties) {
        this.parkingImageReadUrlExpirySeconds = properties.parkingImageReadUrlExpirySeconds();
    }

    @Transactional
    public CheckOutResult checkOut(CheckOutCommand command) {
        parkingSessionAccessGuard.ensureCanCheckOut();
        requireCommand(command);
        requireLicensePlateImage(command.licensePlateImage());
        requireVehicleImage(command.vehicleImage());
        requirePersonImage(command.personImage());

        Instant now = Instant.now();
        String qrPayload = TextValidationUtils.normalizeNullableText(
                command.subscriptionQrPayload(), "subscriptionQrPayload", MAX_QR_PAYLOAD_LENGTH);
        boolean qrCheckOut = qrPayload != null;
        if (qrCheckOut && command.cardUid() != null && !command.cardUid().isBlank()) {
            throw new BadRequestException("Chỉ được sử dụng QR hoặc thẻ vật lý cho một lần check-out");
        }
        String cardUid = qrCheckOut ? null
                : TextValidationUtils.normalizeRequiredText(command.cardUid(), "cardUid", 100);
        String licensePlate = licensePlatePolicy.normalizeRequired(command.licensePlate(), "licensePlate");
        String note = TextValidationUtils.normalizeNullableText(command.note(), "note", 0);

        Lane lane = findLane(command.laneId());
        parkingCheckOutPolicy.validateLaneForCheckOut(lane);
        Gate gate = findGate(lane.getGateId());
        Zone zone = findZone(gate.getZoneId());
        ParkingLot parkingLot = findParkingLot(zone.getParkingLotId());
        parkingCheckOutPolicy.validateOperationalTopology(lane, gate, zone, parkingLot);

        CheckOutAccessContext accessContext = qrCheckOut
                ? resolveQrCheckOutAccess(qrPayload, parkingLot, true)
                : resolveCardCheckOutAccess(cardUid);
        Card card = accessContext.card();
        ParkingSession parkingSession = accessContext.parkingSession();
        ensureSessionBelongsToParkingLot(parkingSession, parkingLot);
        if (!licensePlatePolicy.matches(parkingSession.getLicensePlateIn(), licensePlate)) {
            throw new ConflictException("Detected license plate does not match check-in license plate");
        }

        boolean subscriptionSession = isSubscriptionSession(parkingSession);
        boolean prepaidCovered = !subscriptionSession
                && calculateVisitorPrice(parkingSession, now).signum() == 0;
        if (!subscriptionSession && !prepaidCovered) {
            throw new ConflictException("Visitor checkout must be prepared and paid before completion");
        }
        BigDecimal totalPrice = subscriptionSession
                ? BigDecimal.ZERO
                : calculateVisitorGrossPrice(parkingSession, now);
        String customerType = subscriptionSession ? CUSTOMER_TYPE_SUBSCRIPTION : CUSTOMER_TYPE_VISITOR;
        String barrierAction = BARRIER_ACTION_OPEN;

        UUID actorAccountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        UUID parkingEventId = UUID.randomUUID();
        StoredFile storedLicensePlateImage = null;
        StoredFile storedVehicleImage = null;
        StoredFile storedPersonImage = null;

        try {
            parkingSessionPolicy.checkOut(parkingSession, now, licensePlate, totalPrice);
            ParkingSession savedParkingSession = parkingSessionPortOut.save(parkingSession);
            releaseSpaceForCheckOut(savedParkingSession);

            if (card != null) {
                if (subscriptionSession) {
                    cardPolicy.markAssignedFromInUse(card);
                } else {
                    cardPolicy.release(card);
                }
                cardPortOut.save(card);
            }

            storedLicensePlateImage = storeCheckOutLicensePlateImage(
                    command.licensePlateImage(),
                    parkingEventId,
                    savedParkingSession.getParkingSessionId(),
                    actorAccountId,
                    licensePlate,
                    ParkingEventType.CHECK_OUT
            );
            storedVehicleImage = storeCheckOutVehicleImage(
                    command.vehicleImage(),
                    parkingEventId,
                    savedParkingSession.getParkingSessionId(),
                    actorAccountId,
                    licensePlate,
                    ParkingEventType.CHECK_OUT
            );
            storedPersonImage = storeCheckOutPersonImage(
                    command.personImage(),
                    parkingEventId,
                    savedParkingSession.getParkingSessionId(),
                    actorAccountId,
                    licensePlate,
                    ParkingEventType.CHECK_OUT
            );

            ParkingEvent parkingEvent = parkingCheckOutMapper.toCheckOutEvent(
                    parkingEventId,
                    savedParkingSession.getParkingSessionId(),
                    lane.getLaneId(),
                    licensePlate,
                    storedLicensePlateImage.objectKey(),
                    storedVehicleImage.objectKey(),
                    storedPersonImage.objectKey(),
                    actorAccountId,
                    note,
                    now
            );
            parkingEventPolicy.initialize(parkingEvent);
            ParkingEvent savedParkingEvent = parkingEventPortOut.save(parkingEvent);
            publishAvailabilityChanged(savedParkingSession);
            resolveParkingEventImageUrls(savedParkingEvent);

            if (barrierCommands != null && card != null) {
                barrierCommands.scheduleAfterCommit(card.getUid(), lane.getLaneId(),
                        LaneDirection.OUT,
                        savedParkingEvent.getParkingEventId());
            }

            Invoice invoice = null;

            return new CheckOutResult(
                    savedParkingSession,
                    savedParkingEvent,
                    invoice,
                    customerType,
                    barrierAction
            );
        } catch (RuntimeException exception) {
            deleteStoredFileQuietly(storedLicensePlateImage);
            deleteStoredFileQuietly(storedVehicleImage);
            deleteStoredFileQuietly(storedPersonImage);
            throw exception;
        }
    }

    @Transactional
    public CheckOutResult prepareVisitorCheckOut(CheckOutCommand command) {
        parkingSessionAccessGuard.ensureCanCheckOut();
        requireCommand(command);
        requireLicensePlateImage(command.licensePlateImage());
        requireVehicleImage(command.vehicleImage());
        requirePersonImage(command.personImage());

        Instant now = Instant.now();
        String cardUid = TextValidationUtils.normalizeRequiredText(command.cardUid(), "cardUid", 100);
        String licensePlate = licensePlatePolicy.normalizeRequired(command.licensePlate(), "licensePlate");
        String note = TextValidationUtils.normalizeNullableText(command.note(), "note", 0);

        Lane lane = findLane(command.laneId());
        parkingCheckOutPolicy.validateLaneForCheckOut(lane);
        Gate gate = findGate(lane.getGateId());
        Zone zone = findZone(gate.getZoneId());
        ParkingLot parkingLot = findParkingLot(zone.getParkingLotId());
        parkingCheckOutPolicy.validateOperationalTopology(lane, gate, zone, parkingLot);

        Card card = cardPortOut.findByUidForUpdate(cardUid)
                .orElseThrow(() -> new NotFoundException("Card not found"));
        parkingCheckOutPolicy.validateCardCanExit(card);

        ParkingSession parkingSession = parkingSessionPortOut.findOpenByCardIdForUpdate(card.getCardId())
                .or(() -> parkingSessionPortOut.findOpenByCardId(card.getCardId()))
                .orElseThrow(() -> new ConflictException("Open parking session not found for card"));
        ensureSessionBelongsToParkingLot(parkingSession, parkingLot);
        if (!licensePlatePolicy.matches(parkingSession.getLicensePlateIn(), licensePlate)) {
            throw new ConflictException("Detected license plate does not match check-in license plate");
        }
        if (isSubscriptionSession(parkingSession)) {
            throw new ConflictException("Subscription checkout does not require payment preparation");
        }

        Invoice existingInvoice = invoicePortOut.findFirstByParkingSessionIdAndPurposeAndStatusIn(
                        parkingSession.getParkingSessionId(),
                        InvoicePurpose.PARKING_SESSION,
                        ACTIVE_INVOICE_STATUSES
                )
                .orElse(null);
        if (existingInvoice != null) {
            ParkingEvent pendingEvent = findPendingCheckOutEvent(parkingSession.getParkingSessionId());
            resolveParkingEventImageUrls(pendingEvent);
            return new CheckOutResult(
                    parkingSession,
                    pendingEvent,
                    existingInvoice,
                    CUSTOMER_TYPE_VISITOR,
                    BARRIER_ACTION_WAIT_PAYMENT
            );
        }

        BigDecimal totalPrice = calculateVisitorPrice(parkingSession, now);
        if (totalPrice.signum() == 0 && prepaidFor(parkingSession).signum() > 0) {
            return checkOut(command);
        }
        UUID actorAccountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        UUID parkingEventId = UUID.randomUUID();
        StoredFile storedLicensePlateImage = null;
        StoredFile storedVehicleImage = null;
        StoredFile storedPersonImage = null;

        try {
            storedLicensePlateImage = storeCheckOutLicensePlateImage(
                    command.licensePlateImage(),
                    parkingEventId,
                    parkingSession.getParkingSessionId(),
                    actorAccountId,
                    licensePlate,
                    ParkingEventType.CHECK_OUT_PENDING
            );
            storedVehicleImage = storeCheckOutVehicleImage(
                    command.vehicleImage(),
                    parkingEventId,
                    parkingSession.getParkingSessionId(),
                    actorAccountId,
                    licensePlate,
                    ParkingEventType.CHECK_OUT_PENDING
            );
            storedPersonImage = storeCheckOutPersonImage(
                    command.personImage(),
                    parkingEventId,
                    parkingSession.getParkingSessionId(),
                    actorAccountId,
                    licensePlate,
                    ParkingEventType.CHECK_OUT_PENDING
            );

            ParkingEvent pendingEvent = parkingCheckOutMapper.toCheckOutEvent(
                    parkingEventId,
                    parkingSession.getParkingSessionId(),
                    lane.getLaneId(),
                    licensePlate,
                    storedLicensePlateImage.objectKey(),
                    storedVehicleImage.objectKey(),
                    storedPersonImage.objectKey(),
                    actorAccountId,
                    note,
                    now
            );
            pendingEvent.setEventType(ParkingEventType.CHECK_OUT_PENDING);
            parkingEventPolicy.initialize(pendingEvent);
            ParkingEvent savedPendingEvent = parkingEventPortOut.save(pendingEvent);
            Invoice invoice = createParkingSessionInvoice(parkingSession, totalPrice, now);
            resolveParkingEventImageUrls(savedPendingEvent);

            return new CheckOutResult(
                    parkingSession,
                    savedPendingEvent,
                    invoice,
                    CUSTOMER_TYPE_VISITOR,
                    BARRIER_ACTION_WAIT_PAYMENT
            );
        } catch (RuntimeException exception) {
            deleteStoredFileQuietly(storedLicensePlateImage);
            deleteStoredFileQuietly(storedVehicleImage);
            deleteStoredFileQuietly(storedPersonImage);
            throw exception;
        }
    }

    private void releaseSpaceForCheckOut(ParkingSession session) {
        if (session.getParkingSpaceId() == null || parkingSpacePortOut == null) {
            return;
        }
        ParkingSpace space = parkingSpacePortOut.findByIdForUpdate(session.getParkingSpaceId())
                .or(() -> parkingSpacePortOut.findById(session.getParkingSpaceId())).orElse(null);
        if (space == null || space.getStatus() != ParkingSpaceStatus.OCCUPIED) {
            return;
        }
        boolean stillAllocated = false;
        if (allocationPortOut != null) {
            stillAllocated = !allocationPortOut.findActiveAllocationsForSpaceOnDate(
                    space.getParkingSpaceId(), DateTimeUtils.toAppLocalDate(Instant.now())).isEmpty();
        }
        ParkingSpaceStatus target = stillAllocated ? ParkingSpaceStatus.RESERVED : ParkingSpaceStatus.AVAILABLE;
        parkingSpacePolicy.setAutomaticStatus(space, target, null);
        parkingSpacePortOut.save(space);
        Metrics.counter("parking.space.checkout.released").increment();
        LOGGER.info("check-out released space session={} space={} status={}",
                session.getParkingSessionId(), space.getParkingSpaceId(), target);
        ParkingRealtimeAfterCommit.publishAfterCommit(parkingRealtimePublisher,
                new ParkingRealtimeEvent(
                        "PARKING_SPACE_STATUS_CHANGED",
                        session.getParkingLotId(),
                        null,
                        session.getZoneId(),
                        space.getParkingSpaceId(),
                        target.name(),
                        null,
                        Map.of("reason", "CHECK_OUT")));
    }

    @Transactional(readOnly = true)
    public CheckOutResult getCheckOutByInvoice(UUID invoiceId) {
        parkingSessionAccessGuard.ensureCanCheckOut();
        Invoice invoice = invoicePortOut.findById(invoiceId)
                .orElseThrow(() -> new NotFoundException("Invoice not found"));
        if (invoice.getParkingSessionId() == null) {
            throw new ConflictException("Invoice is not linked to a parking session");
        }

        ParkingSession parkingSession = parkingSessionPortOut.findById(invoice.getParkingSessionId())
                .orElseThrow(() -> new NotFoundException("Parking session not found"));
        findParkingLot(resolveSessionParkingLotId(parkingSession));
        ParkingEvent parkingEvent = findCheckOutEvent(parkingSession);
        resolveParkingEventImageUrls(parkingEvent);

        return new CheckOutResult(
                parkingSession,
                parkingEvent,
                invoice,
                CUSTOMER_TYPE_VISITOR,
                ParkingSessionStatus.CLOSED.equals(parkingSession.getStatus())
                        ? BARRIER_ACTION_OPEN
                        : BARRIER_ACTION_WAIT_PAYMENT
        );
    }

    @Override
    @Transactional
    public void completePaidCheckout(UUID invoiceId) {
        Invoice invoice = invoicePortOut.findById(invoiceId)
                .orElseThrow(() -> new NotFoundException("Invoice not found"));
        if (invoice.getPurpose() != InvoicePurpose.PARKING_SESSION
                || invoice.getParkingSessionId() == null) {
            return;
        }
        if (!InvoiceStatus.PAID.equals(invoice.getStatus())) {
            throw new ConflictException("Parking checkout invoice must be paid before completion");
        }

        ParkingSession parkingSession = parkingSessionPortOut.findByIdForUpdate(invoice.getParkingSessionId())
                .orElseThrow(() -> new NotFoundException("Parking session not found"));
        if (ParkingSessionStatus.CLOSED.equals(parkingSession.getStatus())) {
            return;
        }
        if (!ParkingSessionStatus.OPEN.equals(parkingSession.getStatus())) {
            throw new ConflictException("Parking session is not open for checkout");
        }

        ParkingEvent pendingEvent = findPendingCheckOutEvent(parkingSession.getParkingSessionId());
        Instant checkOutTime = invoice.getPaidAt() == null ? Instant.now() : invoice.getPaidAt();
        parkingSessionPolicy.checkOut(
                parkingSession,
                checkOutTime,
                pendingEvent.getLicensePlateDetected(),
                invoice.getFinalAmount().add(prepaidFor(parkingSession))
        );
        parkingSessionPortOut.save(parkingSession);
        releaseSpaceForCheckOut(parkingSession);
        publishAvailabilityChanged(parkingSession);

        Card card = cardPortOut.findByIdForUpdate(parkingSession.getCardId())
                .orElseThrow(() -> new NotFoundException("Card not found"));
        cardPolicy.release(card);
        cardPortOut.save(card);

        pendingEvent.setEventType(ParkingEventType.CHECK_OUT);
        pendingEvent.setEventTime(checkOutTime);
        parkingEventPolicy.validateState(pendingEvent);
        parkingEventPortOut.save(pendingEvent);
        if (barrierCommands != null) {
            barrierCommands.scheduleAfterCommit(card.getUid(), pendingEvent.getLaneId(),
                    LaneDirection.OUT,
                    pendingEvent.getParkingEventId());
        }
    }

    @Transactional(readOnly = true)
    public CheckOutPreviewResult previewCheckOutByCardUid(String rawCardUid) {
        parkingSessionAccessGuard.ensureCanCheckOut();
        String cardUid = TextValidationUtils.normalizeRequiredText(rawCardUid, "cardUid", 100);
        Card card = cardPortOut.findByUid(cardUid)
                .orElseThrow(() -> new NotFoundException("Card not found"));
        parkingCheckOutPolicy.validateCardCanExit(card);

        ParkingSession parkingSession = parkingSessionPortOut.findOpenByCardId(card.getCardId())
                .orElseThrow(() -> new ConflictException("Open parking session not found for card"));
        findParkingLot(resolveSessionParkingLotId(parkingSession));
        return buildCheckOutPreview(parkingSession);
    }

    @Transactional(readOnly = true)
    public CheckOutPreviewResult previewCheckOutBySubscriptionQr(
            String rawQrPayload,
            UUID parkingLotId
    ) {
        parkingSessionAccessGuard.ensureCanCheckOut();
        if (parkingLotId == null) {
            throw new BadRequestException("parkingLotId must not be null");
        }
        ParkingLot parkingLot = findParkingLot(parkingLotId);
        CheckOutAccessContext accessContext = resolveQrCheckOutAccess(
                rawQrPayload,
                parkingLot,
                false
        );
        return buildCheckOutPreview(accessContext.parkingSession());
    }

    private CheckOutPreviewResult buildCheckOutPreview(ParkingSession parkingSession) {
        ParkingEvent checkInEvent = parkingEventPortOut
                .findLatestBySessionIdAndEventType(parkingSession.getParkingSessionId(), ParkingEventType.CHECK_IN)
                .orElse(null);
        resolveCheckInEventImageUrls(checkInEvent);
        Instant now = Instant.now();
        boolean subscriptionSession = isSubscriptionSession(parkingSession);
        BigDecimal estimatedTotalPrice = BigDecimal.ZERO;
        String pricingMessage = null;
        if (!subscriptionSession) {
            try {
                estimatedTotalPrice = calculateVisitorPrice(parkingSession, now);
            } catch (NotFoundException exception) {
                estimatedTotalPrice = null;
                pricingMessage = exception.getMessage();
            }
        }
        String customerType = subscriptionSession ? CUSTOMER_TYPE_SUBSCRIPTION : CUSTOMER_TYPE_VISITOR;
        return new CheckOutPreviewResult(
                parkingSession,
                checkInEvent,
                estimatedTotalPrice,
                now,
                customerType,
                pricingMessage
        );
    }

    private CheckOutAccessContext resolveCardCheckOutAccess(String cardUid) {
        Card card = cardPortOut.findByUidForUpdate(cardUid)
                .orElseThrow(() -> new NotFoundException("Card not found"));
        parkingCheckOutPolicy.validateCardCanExit(card);
        ParkingSession parkingSession = parkingSessionPortOut.findOpenByCardIdForUpdate(card.getCardId())
                .or(() -> parkingSessionPortOut.findOpenByCardId(card.getCardId()))
                .orElseThrow(() -> new ConflictException("Open parking session not found for card"));
        return new CheckOutAccessContext(card, parkingSession);
    }

    private CheckOutAccessContext resolveQrCheckOutAccess(
            String rawQrPayload,
            ParkingLot parkingLot,
            boolean forUpdate
    ) {
        if (subscriptionPortOut == null || subscriptionQrTokenService == null) {
            throw new IllegalStateException("Subscription QR checkout dependencies are unavailable");
        }
        String qrPayload = TextValidationUtils.normalizeRequiredText(
                rawQrPayload,
                "subscriptionQrPayload",
                MAX_QR_PAYLOAD_LENGTH
        );
        String qrToken = subscriptionQrTokenService.extractToken(qrPayload)
                .orElseThrow(() -> new ConflictException("Mã QR vé đăng ký không hợp lệ"));
        Subscription candidate = subscriptionPortOut.findByQrAccessToken(qrToken)
                .orElseThrow(() -> new ConflictException(
                        "Mã QR vé đăng ký không hợp lệ, đã được làm mới hoặc thu hồi"));
        Subscription subscription = candidate;
        if (forUpdate) {
            subscription = subscriptionPortOut.findByIdForUpdate(candidate.getSubscriptionId())
                    .orElseThrow(() -> new NotFoundException("Subscription not found"));
            if (!qrToken.equals(subscription.getQrAccessToken())) {
                throw new ConflictException("Mã QR vé đăng ký đã được làm mới hoặc thu hồi");
            }
        }
        subscriptionQrPolicy.ensureUsableForCheckOut(
                subscription,
                parkingLot.getParkingLotId()
        );

        ParkingSession parkingSession = (forUpdate
                ? parkingSessionPortOut.findOpenBySubscriptionIdForUpdate(subscription.getSubscriptionId())
                : parkingSessionPortOut.findOpenBySubscriptionId(subscription.getSubscriptionId()))
                .orElseThrow(() -> new ConflictException(
                        "Không tìm thấy phiên gửi xe đang mở cho vé đăng ký"));
        ensureSessionBelongsToParkingLot(parkingSession, parkingLot);

        Card card = null;
        if (parkingSession.getCardId() != null) {
            card = (forUpdate
                    ? cardPortOut.findByIdForUpdate(parkingSession.getCardId())
                    : cardPortOut.findById(parkingSession.getCardId()))
                    .orElseThrow(() -> new NotFoundException("Subscription card not found"));
            parkingCheckOutPolicy.validateCardCanExit(card);
        }
        return new CheckOutAccessContext(card, parkingSession);
    }

    private void resolveCheckInEventImageUrls(ParkingEvent checkInEvent) {
        if (checkInEvent == null) {
            return;
        }
        checkInEvent.setLicensePlateImagePath(resolvePrivateReadUrl(checkInEvent.getLicensePlateImagePath()));
        checkInEvent.setVehicleImagePath(resolvePrivateReadUrl(checkInEvent.getVehicleImagePath()));
        checkInEvent.setPersonImagePath(resolvePrivateReadUrl(checkInEvent.getPersonImagePath()));
    }

    private void resolveParkingEventImageUrls(ParkingEvent parkingEvent) {
        if (parkingEvent == null) {
            return;
        }
        parkingEvent.setLicensePlateImagePath(resolvePrivateReadUrl(parkingEvent.getLicensePlateImagePath()));
        parkingEvent.setVehicleImagePath(resolvePrivateReadUrl(parkingEvent.getVehicleImagePath()));
        parkingEvent.setPersonImagePath(resolvePrivateReadUrl(parkingEvent.getPersonImagePath()));
    }

    private ParkingEvent findPendingCheckOutEvent(UUID parkingSessionId) {
        return parkingEventPortOut
                .findLatestBySessionIdAndEventType(parkingSessionId, ParkingEventType.CHECK_OUT_PENDING)
                .orElseThrow(() -> new ConflictException("Pending checkout evidence not found"));
    }

    private ParkingEvent findCheckOutEvent(ParkingSession parkingSession) {
        ParkingEventType eventType = ParkingSessionStatus.CLOSED.equals(parkingSession.getStatus())
                ? ParkingEventType.CHECK_OUT
                : ParkingEventType.CHECK_OUT_PENDING;
        return parkingEventPortOut
                .findLatestBySessionIdAndEventType(parkingSession.getParkingSessionId(), eventType)
                .orElseThrow(() -> new ConflictException("Checkout evidence not found"));
    }

    private String resolvePrivateReadUrl(String objectKey) {
        if (objectKey == null || objectKey.isBlank() || isBrowserReachableUrl(objectKey)) {
            return objectKey;
        }
        return fileAccessPort.createReadUrl(objectKey, parkingImageReadUrlExpirySeconds);
    }

    private boolean isBrowserReachableUrl(String value) {
        String normalized = value.toLowerCase();
        return normalized.startsWith("http://") || normalized.startsWith("https://") || normalized.startsWith("/");
    }

    private BigDecimal calculateVisitorPrice(ParkingSession parkingSession, Instant checkOutTime) {
        if (parkingSessionChargeService != null) {
            return parkingSessionChargeService.amountDue(parkingSession, checkOutTime);
        }
        CustomerReservation reservation = reservationFor(parkingSession);
        if (reservation != null) {
            if (reservation.getPaidAt() == null) {
                throw new ConflictException("Reservation payment time is missing");
            }
            BigDecimal gross = parkingCheckoutPricePolicy.calculateVisitorPrice(
                    LocalDateTime.ofInstant(reservation.getPaidAt(), DateTimeUtils.VIETNAM_ZONE),
                    LocalDateTime.ofInstant(checkOutTime, DateTimeUtils.VIETNAM_ZONE),
                    reservation.getDayPrice(), reservation.getNightPrice(),
                    reservation.getDayStart(), reservation.getDayEnd());
            return gross.subtract(reservation.getPrepaidAmount()).max(BigDecimal.ZERO);
        }
        LocalDate effectiveDate = DateTimeUtils.toVietnamLocalDate(checkOutTime);
        PriceRule dayRule = priceRulePortOut.findActiveVisitorRuleByTime(
                        parkingSession.getParkingLotId(),
                        parkingSession.getVehicleTypeId(),
                        effectiveDate,
                        DAY_REFERENCE_TIME
                )
                .orElseThrow(() -> new NotFoundException("Active day parking price rule not found"));
        PriceRule nightRule = priceRulePortOut.findActiveVisitorRuleByTime(
                        parkingSession.getParkingLotId(),
                        parkingSession.getVehicleTypeId(),
                        effectiveDate,
                        NIGHT_REFERENCE_TIME
                )
                .orElseThrow(() -> new NotFoundException("Active night parking price rule not found"));

        LocalDateTime checkInLocalTime = LocalDateTime.ofInstant(
                parkingSession.getCheckInTime(),
                DateTimeUtils.VIETNAM_ZONE
        );
        LocalDateTime checkOutLocalTime = LocalDateTime.ofInstant(checkOutTime, DateTimeUtils.VIETNAM_ZONE);

        return parkingCheckoutPricePolicy.calculateVisitorPrice(
                checkInLocalTime,
                checkOutLocalTime,
                dayRule.getBasePrice(),
                nightRule.getBasePrice(),
                dayRule.getTimeFrom(),
                dayRule.getTimeTo()
        );
    }

    private BigDecimal calculateVisitorGrossPrice(ParkingSession parkingSession, Instant checkOutTime) {
        if (parkingSessionChargeService != null) {
            return parkingSessionChargeService.grossAmount(parkingSession, checkOutTime);
        }
        return calculateVisitorPrice(parkingSession, checkOutTime).add(prepaidFor(parkingSession));
    }

    private CustomerReservation reservationFor(ParkingSession session) {
        return reservationPortOut == null ? null
                : reservationPortOut.findBySessionId(session.getParkingSessionId()).orElse(null);
    }

    private BigDecimal prepaidFor(ParkingSession session) {
        if (parkingSessionChargeService != null) {
            return parkingSessionChargeService.successfulPrepaidAmount(session);
        }
        CustomerReservation reservation = reservationFor(session);
        return reservation == null ? BigDecimal.ZERO : reservation.getPrepaidAmount();
    }

    private Invoice createParkingSessionInvoice(ParkingSession parkingSession, BigDecimal totalPrice, Instant issuedAt) {
        if (totalPrice.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        if (invoicePortOut.existsByParkingSessionIdAndPurposeAndStatusIn(
                parkingSession.getParkingSessionId(),
                InvoicePurpose.PARKING_SESSION,
                ACTIVE_INVOICE_STATUSES
        )) {
            throw new ConflictException("Active invoice already exists for parking session");
        }

        Invoice invoice = new Invoice();
        invoice.setInvoiceId(UUID.randomUUID());
        invoice.setCustomerId(parkingSession.getCustomerId());
        invoice.setParkingSessionId(parkingSession.getParkingSessionId());
        invoice.setPurpose(InvoicePurpose.PARKING_SESSION);
        invoice.setParkingLotId(parkingSession.getParkingLotId());
        invoice.setAmount(totalPrice);
        invoice.setDiscountAmount(BigDecimal.ZERO);
        snapshotLicensePlate(invoice, parkingSession.getLicensePlateOut() == null
                ? parkingSession.getLicensePlateIn()
                : parkingSession.getLicensePlateOut());

        invoicePolicy.initializeNewInvoice(invoice, generateInvoiceNo(invoice.getInvoiceId(), issuedAt), issuedAt);
        return invoicePortOut.save(invoice);
    }

    private void snapshotLicensePlate(Invoice invoice, String licensePlate) {
        LicensePlateResolution resolution = licensePlateSnapshotPolicy.resolve(licensePlate, null);
        invoice.setLicensePlateNormalizedSnapshot(resolution.normalized());
        invoice.setLicensePlateDisplaySnapshot(resolution.display());
        invoice.setLicensePlateFormatSnapshot(resolution.format().name());
        invoice.setLicensePlateFormatVersion(LicensePlatePolicy.FORMAT_VERSION);
    }

    private StoredFile storeCheckOutLicensePlateImage(
            MultipartFile licensePlateImage,
            UUID parkingEventId,
            UUID parkingSessionId,
            UUID actorAccountId,
            String licensePlate,
            ParkingEventType eventType
    ) {
        if (licensePlateImage == null || licensePlateImage.isEmpty()) {
            throw new BadRequestException("licensePlateImage must not be empty");
        }
        return fileStoragePort.store(new StoreFileCommand(
                licensePlateImage,
                StorageBucket.PRIVATE,
                StorageFolder.PARKING_EVENT,
                PARKING_EVENT_RESOURCE_TYPE,
                parkingEventId,
                actorAccountId,
                Map.of(
                        "event_type", eventType.name(),
                        "image_type", "LICENSE_PLATE",
                        "license_plate", licensePlate,
                        "parking_session_id", parkingSessionId.toString()
                )
        ));
    }

    private StoredFile storeCheckOutPersonImage(
            MultipartFile personImage,
            UUID parkingEventId,
            UUID parkingSessionId,
            UUID actorAccountId,
            String licensePlate,
            ParkingEventType eventType
    ) {
        if (personImage == null || personImage.isEmpty()) {
            throw new BadRequestException("personImage must not be empty");
        }
        return fileStoragePort.store(new StoreFileCommand(
                personImage,
                StorageBucket.PRIVATE,
                StorageFolder.PARKING_EVENT,
                PARKING_EVENT_RESOURCE_TYPE,
                parkingEventId,
                actorAccountId,
                Map.of(
                        "event_type", eventType.name(),
                        "image_type", "PERSON",
                        "license_plate", licensePlate,
                        "parking_session_id", parkingSessionId.toString()
                )
        ));
    }

    private StoredFile storeCheckOutVehicleImage(
            MultipartFile vehicleImage,
            UUID parkingEventId,
            UUID parkingSessionId,
            UUID actorAccountId,
            String licensePlate,
            ParkingEventType eventType
    ) {
        if (vehicleImage == null || vehicleImage.isEmpty()) {
            throw new BadRequestException("vehicleImage must not be empty");
        }
        return fileStoragePort.store(new StoreFileCommand(
                vehicleImage,
                StorageBucket.PRIVATE,
                StorageFolder.PARKING_EVENT,
                PARKING_EVENT_RESOURCE_TYPE,
                parkingEventId,
                actorAccountId,
                Map.of(
                        "event_type", eventType.name(),
                        "image_type", "VEHICLE",
                        "license_plate", licensePlate,
                        "parking_session_id", parkingSessionId.toString()
                )
        ));
    }

    private void deleteStoredFileQuietly(StoredFile storedFile) {
        if (storedFile == null || storedFile.objectKey() == null || storedFile.objectKey().isBlank()) {
            return;
        }
        try {
            fileStoragePort.delete(storedFile.objectKey());
        } catch (RuntimeException exception) {
            LOGGER.warn("Failed to delete parking check-out image after transaction failure", exception);
        }
    }

    private Lane findLane(UUID laneId) {
        requireField(laneId, "laneId");
        return lanePortOut.findById(laneId)
                .orElseThrow(() -> new NotFoundException("Lane not found"));
    }

    private Gate findGate(UUID gateId) {
        if (gateId == null) {
            throw new ConflictException("Lane is not linked to a gate");
        }
        return gatePortOut.findById(gateId)
                .orElseThrow(() -> new NotFoundException("Gate not found"));
    }

    private Zone findZone(UUID zoneId) {
        if (zoneId == null) {
            throw new ConflictException("Gate is not linked to a zone");
        }
        return zonePortOut.findById(zoneId)
                .orElseThrow(() -> new NotFoundException("Zone not found"));
    }

    private ParkingLot findParkingLot(UUID parkingLotId) {
        if (parkingLotId == null) {
            throw new ConflictException("Zone is not linked to a parking lot");
        }
        ParkingLot parkingLot = parkingLotPortOut.findById(parkingLotId)
                .orElseThrow(() -> new NotFoundException("Parking lot not found"));
        parkingSessionAccessGuard.ensureCanOperateParkingLot(parkingLot);
        return parkingLot;
    }

    private void ensureSessionBelongsToParkingLot(ParkingSession session, ParkingLot exitParkingLot) {
        UUID sessionParkingLotId = resolveSessionParkingLotId(session);
        if (!exitParkingLot.getParkingLotId().equals(sessionParkingLotId)) {
            throw new ConflictException("Parking session belongs to another parking lot");
        }
        if (session.getParkingLotId() == null) {
            session.setParkingLotId(sessionParkingLotId);
        }
    }

    private UUID resolveSessionParkingLotId(ParkingSession session) {
        if (session.getParkingLotId() != null) {
            return session.getParkingLotId();
        }
        // Only pre-migration sessions may lack an ownership key. Do not infer
        // ownership from a card that might have been reassigned.
        return findZone(session.getZoneId()).getParkingLotId();
    }

    private String generateInvoiceNo(UUID invoiceId, Instant now) {
        String suffix = invoiceId.toString()
                .replace("-", "")
                .substring(0, 8)
                .toUpperCase();
        return "INV-" + now.atZone(DateTimeUtils.getAppZone()).format(INVOICE_NO_TIME_FORMATTER) + "-" + suffix;
    }

    private boolean isSubscriptionSession(ParkingSession parkingSession) {
        return parkingSession.getSubscriptionId() != null
                || parkingSession.getCustomerId() != null || parkingSession.getCustomerVehicleId() != null;
    }

    private void publishAvailabilityChanged(ParkingSession session) {
        if (availabilityQuery == null || parkingRealtimePublisher == null || session.getZoneId() == null) {
            return;
        }
        Zone zone = zonePortOut.findById(session.getZoneId()).orElse(null);
        if (zone == null) {
            return;
        }
        var value = availabilityQuery.get(zone, DateTimeUtils.toVietnamLocalDate(Instant.now()));
        ParkingRealtimeAfterCommit.publishAfterCommit(parkingRealtimePublisher,
                new ParkingRealtimeEvent("PARKING_AVAILABILITY_CHANGED", zone.getParkingLotId(),
                        zone.getParkingLevelId(), zone.getZoneId(), null, null,
                        zone.getLayoutVersion(), Map.of(
                                "physicalAvailable", String.valueOf(value.physicalAvailable()),
                                "visitorAvailable", String.valueOf(value.visitorAvailable()),
                                "occupiedRegistered", String.valueOf(value.occupiedRegistered()),
                                "occupiedVisitor", String.valueOf(value.occupiedVisitor()),
                                "subscriptionReserved", String.valueOf(value.subscriptionReserved()),
                                "effectiveCapacity", String.valueOf(value.effectiveCapacity()))));
    }

    private void requireCommand(CheckOutCommand command) {
        requireField(command, "checkOutCommand");
    }

    private void requireLicensePlateImage(MultipartFile licensePlateImage) {
        if (licensePlateImage == null || licensePlateImage.isEmpty()) {
            throw new BadRequestException("licensePlateImage must not be empty");
        }
    }

    private void requirePersonImage(MultipartFile personImage) {
        if (personImage == null || personImage.isEmpty()) {
            throw new BadRequestException("personImage must not be empty");
        }
    }

    private void requireVehicleImage(MultipartFile vehicleImage) {
        if (vehicleImage == null || vehicleImage.isEmpty()) {
            throw new BadRequestException("vehicleImage must not be empty");
        }
    }

    private void requireField(Object value, String fieldName) {
        if (value == null) {
            throw new BadRequestException(fieldName + " must not be null");
        }
    }

    private record CheckOutAccessContext(Card card, ParkingSession parkingSession) {
    }
}
