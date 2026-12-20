package com.ban.vehicle_management.application.parking.parkingsession.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.accesscontrol.card.port.out.CardPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.service.SubscriptionQrTokenService;
import com.ban.vehicle_management.application.billing.invoice.port.out.InvoicePortOut;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.hardware.device.port.in.BarrierCommandPortIn;
import com.ban.vehicle_management.application.parking.gate.port.out.GatePortOut;
import com.ban.vehicle_management.application.parking.lane.port.out.LanePortOut;
import com.ban.vehicle_management.application.parking.parkingevent.port.out.ParkingEventPortOut;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.authorization.ParkingSessionAccessGuard;
import com.ban.vehicle_management.application.parking.parkingsession.mapper.ParkingCheckOutMapper;
import com.ban.vehicle_management.application.parking.parkingsession.model.command.CheckOutCommand;
import com.ban.vehicle_management.application.parking.parkingsession.model.result.CheckOutPreviewResult;
import com.ban.vehicle_management.application.parking.parkingsession.model.result.CheckOutResult;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.service.ParkingSessionChargeService;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.application.storage.model.StoreFileCommand;
import com.ban.vehicle_management.application.storage.model.StoredFile;
import com.ban.vehicle_management.application.storage.port.out.FileAccessPort;
import com.ban.vehicle_management.application.storage.port.out.FileStoragePort;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.billing.invoice.model.Invoice;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.parking.gate.model.Gate;
import com.ban.vehicle_management.domain.parking.lane.model.Lane;
import com.ban.vehicle_management.domain.parking.parkingevent.model.ParkingEvent;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.CardStatus;
import com.ban.vehicle_management.shared.enumeration.billing.InvoiceStatus;
import com.ban.vehicle_management.shared.enumeration.billing.InvoicePurpose;
import com.ban.vehicle_management.shared.enumeration.parking.GateStatus;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingEventType;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSessionStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class ParkingCheckOutUseCaseImplTest {

    @Mock
    private ParkingSessionAccessGuard parkingSessionAccessGuard;

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;

    @Mock
    private CardPortOut cardPortOut;

    @Mock
    private SubscriptionPortOut subscriptionPortOut;

    @Mock
    private LanePortOut lanePortOut;

    @Mock
    private GatePortOut gatePortOut;

    @Mock
    private ZonePortOut zonePortOut;

    @Mock
    private ParkingLotPortOut parkingLotPortOut;

    @Mock
    private ParkingSessionPortOut parkingSessionPortOut;

    @Mock
    private ParkingEventPortOut parkingEventPortOut;

    @Mock
    private PriceRulePortOut priceRulePortOut;

    @Mock
    private InvoicePortOut invoicePortOut;

    @Mock
    private FileStoragePort fileStoragePort;

    @Mock
    private FileAccessPort fileAccessPort;

    @Mock
    private BarrierCommandPortIn barrierCommands;

    @Mock
    private ParkingSessionChargeService parkingSessionChargeService;

    private ParkingCheckOutUseCaseImpl parkingCheckOutUseCase;

    @BeforeEach
    void setUp() {
        parkingCheckOutUseCase = new ParkingCheckOutUseCaseImpl(
                parkingSessionAccessGuard,
                currentAccountPortIn,
                cardPortOut,
                lanePortOut,
                gatePortOut,
                zonePortOut,
                parkingLotPortOut,
                parkingSessionPortOut,
                parkingEventPortOut,
                priceRulePortOut,
                invoicePortOut,
                Mappers.getMapper(ParkingCheckOutMapper.class),
                fileStoragePort,
                fileAccessPort,
                null,
                null,
                null,
                null,
                subscriptionPortOut,
                new SubscriptionQrTokenService()
        );
        parkingCheckOutUseCase.setBarrierCommands(barrierCommands);
    }

    @Test
    void shouldClosePaidVisitorCheckoutOnlyOnceAndIncludeThePrepaymentInTotalPrice() {
        TestData data = validTestData();
        Instant paidAt = Instant.parse("2026-11-20T06:00:00Z");
        ParkingSession session = visitorOpenSession(data, paidAt.minusSeconds(3600));
        Invoice invoice = checkoutInvoice(data, InvoiceStatus.PAID);
        invoice.setPaidAt(paidAt);
        Card card = card(data.cardId(), data.vehicleTypeId(), CardStatus.IN_USE);
        ParkingEvent pending = pendingCheckoutEvent(data);
        parkingCheckOutUseCase.setParkingSessionChargeService(parkingSessionChargeService);
        when(invoicePortOut.findById(invoice.getInvoiceId())).thenReturn(Optional.of(invoice));
        when(parkingSessionPortOut.findByIdForUpdate(data.parkingSessionId())).thenReturn(Optional.of(session));
        when(parkingEventPortOut.findLatestBySessionIdAndEventType(data.parkingSessionId(), ParkingEventType.CHECK_OUT_PENDING))
                .thenReturn(Optional.of(pending));
        when(cardPortOut.findByIdForUpdate(data.cardId())).thenReturn(Optional.of(card));
        when(parkingSessionChargeService.successfulPrepaidAmount(session)).thenReturn(new BigDecimal("10000"));

        parkingCheckOutUseCase.completePaidCheckout(invoice.getInvoiceId());
        parkingCheckOutUseCase.completePaidCheckout(invoice.getInvoiceId());

        assertEquals(ParkingSessionStatus.CLOSED, session.getStatus());
        assertEquals(new BigDecimal("30000"), session.getTotalPrice());
        assertEquals(CardStatus.AVAILABLE, card.getStatus());
        assertEquals(ParkingEventType.CHECK_OUT, pending.getEventType());
        assertEquals(paidAt, pending.getEventTime());
        verify(parkingSessionPortOut).save(session);
        verify(cardPortOut).save(card);
        verify(parkingEventPortOut).save(pending);
        verify(barrierCommands).scheduleAfterCommit(card.getUid(), data.laneId(), LaneDirection.OUT,
                pending.getParkingEventId());
    }

    @Test
    void shouldReuseExistingVisitorCheckoutInvoiceWithoutStoringTheEvidenceAgain() {
        TestData data = validTestData();
        ParkingSession session = visitorOpenSession(data, Instant.now().minusSeconds(3600));
        Card card = card(data.cardId(), data.vehicleTypeId(), CardStatus.IN_USE);
        Invoice invoice = checkoutInvoice(data, InvoiceStatus.UNPAID);
        ParkingEvent pending = pendingCheckoutEvent(data);
        mockOperationalTopology(data);
        when(cardPortOut.findByUidForUpdate(card.getUid())).thenReturn(Optional.of(card));
        when(parkingSessionPortOut.findOpenByCardIdForUpdate(card.getCardId())).thenReturn(Optional.of(session));
        when(invoicePortOut.findFirstByParkingSessionIdAndPurposeAndStatusIn(
                eq(data.parkingSessionId()), eq(InvoicePurpose.PARKING_SESSION), anyCollection()))
                .thenReturn(Optional.of(invoice));
        when(parkingEventPortOut.findLatestBySessionIdAndEventType(data.parkingSessionId(), ParkingEventType.CHECK_OUT_PENDING))
                .thenReturn(Optional.of(pending));

        CheckOutResult result = parkingCheckOutUseCase.prepareVisitorCheckOut(command(data.laneId(), "51A-12345"));

        assertEquals(invoice.getInvoiceId(), result.invoice().getInvoiceId());
        assertEquals(pending.getParkingEventId(), result.parkingEvent().getParkingEventId());
        assertEquals("WAIT_PAYMENT", result.barrierAction());
        verify(invoicePortOut, never()).save(any());
        verify(fileStoragePort, never()).store(any());
    }

    @Test
    void shouldRejectUnpaidCheckoutWithoutChangingTheSession() {
        Invoice invoice = checkoutInvoice(validTestData(), InvoiceStatus.UNPAID);
        when(invoicePortOut.findById(invoice.getInvoiceId())).thenReturn(Optional.of(invoice));

        assertThrows(ConflictException.class, () -> parkingCheckOutUseCase.completePaidCheckout(invoice.getInvoiceId()));

        verify(parkingSessionPortOut, never()).findByIdForUpdate(any());
        verify(barrierCommands, never()).scheduleAfterCommit(any(), any(), any(), any());
    }

    @Test
    void shouldReturnPendingCheckoutWithEvidenceAndWaitForPayment() {
        TestData data = validTestData();
        ParkingSession session = visitorOpenSession(data, Instant.parse("2026-11-20T06:00:00Z"));
        Invoice invoice = checkoutInvoice(data, InvoiceStatus.UNPAID);
        ParkingEvent pending = pendingCheckoutEvent(data);
        pending.setLicensePlateImagePath("parking/plate.jpg");
        when(invoicePortOut.findById(invoice.getInvoiceId())).thenReturn(Optional.of(invoice));
        when(parkingSessionPortOut.findById(data.parkingSessionId())).thenReturn(Optional.of(session));
        when(parkingLotPortOut.findById(data.parkingLotId()))
                .thenReturn(Optional.of(parkingLot(data.parkingLotId(), ParkingLotStatus.ACTIVE)));
        when(parkingEventPortOut.findLatestBySessionIdAndEventType(data.parkingSessionId(), ParkingEventType.CHECK_OUT_PENDING))
                .thenReturn(Optional.of(pending));
        when(fileAccessPort.createReadUrl("parking/plate.jpg", 900)).thenReturn("https://files.test/plate");

        CheckOutResult result = parkingCheckOutUseCase.getCheckOutByInvoice(invoice.getInvoiceId());

        assertEquals("WAIT_PAYMENT", result.barrierAction());
        assertEquals("https://files.test/plate", result.parkingEvent().getLicensePlateImagePath());
        assertEquals(InvoiceStatus.UNPAID, result.invoice().getStatus());
        verify(parkingSessionPortOut, never()).save(any());
    }

    @Test
    void shouldPreviewVisitorCheckoutWithAnEstimateAndCheckInEvidence() {
        TestData data = validTestData();
        ParkingSession session = visitorOpenSession(data, Instant.now().minusSeconds(3600));
        ParkingEvent arrival = new ParkingEvent();
        arrival.setVehicleImagePath("parking/arrival.jpg");
        when(cardPortOut.findByUid("UID-001"))
                .thenReturn(Optional.of(card(data.cardId(), data.vehicleTypeId(), CardStatus.IN_USE)));
        when(parkingSessionPortOut.findOpenByCardId(data.cardId())).thenReturn(Optional.of(session));
        when(parkingLotPortOut.findById(data.parkingLotId()))
                .thenReturn(Optional.of(parkingLot(data.parkingLotId(), ParkingLotStatus.ACTIVE)));
        when(parkingEventPortOut.findLatestBySessionIdAndEventType(data.parkingSessionId(), ParkingEventType.CHECK_IN))
                .thenReturn(Optional.of(arrival));
        when(fileAccessPort.createReadUrl("parking/arrival.jpg", 900)).thenReturn("https://files.test/arrival");
        parkingCheckOutUseCase.setParkingSessionChargeService(parkingSessionChargeService);
        when(parkingSessionChargeService.amountDue(eq(session), any(Instant.class))).thenReturn(new BigDecimal("20000"));

        CheckOutPreviewResult preview = parkingCheckOutUseCase.previewCheckOutByCardUid("UID-001");

        assertEquals(new BigDecimal("20000"), preview.estimatedTotalPrice());
        assertEquals("https://files.test/arrival", preview.checkInEvent().getVehicleImagePath());
        assertEquals("VISITOR", preview.customerType());
        verify(invoicePortOut, never()).save(any());
    }

    @Test
    void shouldNotCloseSessionWhenPrepaymentInvoiceIsPaid() {
        UUID invoiceId = UUID.randomUUID();
        Invoice invoice = new Invoice();
        invoice.setInvoiceId(invoiceId);
        invoice.setParkingSessionId(UUID.randomUUID());
        invoice.setPurpose(InvoicePurpose.PARKING_SESSION_PREPAYMENT);
        invoice.setStatus(InvoiceStatus.PAID);
        when(invoicePortOut.findById(invoiceId)).thenReturn(Optional.of(invoice));

        parkingCheckOutUseCase.completePaidCheckout(invoiceId);

        verify(parkingSessionPortOut, never()).findByIdForUpdate(any());
    }

    @Test
    void shouldPrepareVisitorCheckoutWithoutClosingSession() {
        TestData data = validTestData();
        Card card = card(data.cardId(), data.vehicleTypeId(), CardStatus.IN_USE);
        ParkingSession openSession = visitorOpenSession(data, Instant.now().minusSeconds(2 * 60 * 60));
        StoredFile storedLicensePlateFile = storedFile();
        StoredFile storedVehicleFile = storedVehicleFile();
        StoredFile storedPersonFile = storedPersonFile();

        mockOperationalTopology(data);
        when(cardPortOut.findByUidForUpdate("UID-001")).thenReturn(Optional.of(card));
        when(parkingSessionPortOut.findOpenByCardId(data.cardId())).thenReturn(Optional.of(openSession));
        when(priceRulePortOut.findActiveVisitorRuleByTime(
                eq(data.parkingLotId()), eq(data.vehicleTypeId()), any(LocalDate.class), eq(LocalTime.NOON)))
                .thenReturn(Optional.of(priceRule(data.vehicleTypeId(), new BigDecimal("5000"), LocalTime.of(6, 0), LocalTime.of(19, 59, 59))));
        when(priceRulePortOut.findActiveVisitorRuleByTime(
                eq(data.parkingLotId()), eq(data.vehicleTypeId()), any(LocalDate.class), eq(LocalTime.MIDNIGHT)))
                .thenReturn(Optional.of(priceRule(data.vehicleTypeId(), new BigDecimal("10000"), LocalTime.of(20, 0), LocalTime.of(5, 59, 59))));
        when(fileStoragePort.store(any(StoreFileCommand.class))).thenReturn(storedLicensePlateFile, storedVehicleFile, storedPersonFile);
        when(parkingEventPortOut.save(any(ParkingEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(invoicePortOut.findFirstByParkingSessionIdAndPurposeAndStatusIn(
                eq(data.parkingSessionId()), eq(InvoicePurpose.PARKING_SESSION), anyCollection()))
                .thenReturn(Optional.empty());
        when(invoicePortOut.existsByParkingSessionIdAndPurposeAndStatusIn(
                eq(data.parkingSessionId()), eq(InvoicePurpose.PARKING_SESSION), anyCollection()))
                .thenReturn(false);
        when(invoicePortOut.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(data.actorAccountId());
        when(fileAccessPort.createReadUrl(storedLicensePlateFile.objectKey(), 900))
                .thenReturn("https://files.test/license-plate");
        when(fileAccessPort.createReadUrl(storedVehicleFile.objectKey(), 900))
                .thenReturn("https://files.test/vehicle");
        when(fileAccessPort.createReadUrl(storedPersonFile.objectKey(), 900))
                .thenReturn("https://files.test/person");

        CheckOutResult result = parkingCheckOutUseCase.prepareVisitorCheckOut(
                command(data.laneId(), "51A-12345")
        );

        verify(parkingSessionAccessGuard).ensureCanCheckOut();
        assertEquals(ParkingSessionStatus.OPEN, result.parkingSession().getStatus());
        assertNull(result.parkingSession().getLicensePlateOut());
        assertNull(result.parkingSession().getTotalPrice());
        assertEquals(CardStatus.IN_USE, card.getStatus());
        assertEquals("VISITOR", result.customerType());
        assertEquals("WAIT_PAYMENT", result.barrierAction());
        assertNotNull(result.invoice());
        assertEquals(InvoiceStatus.UNPAID, result.invoice().getStatus());
        assertEquals(data.parkingSessionId(), result.invoice().getParkingSessionId());
        assertEquals(new BigDecimal("5000"), result.invoice().getAmount());
        assertEquals(ParkingEventType.CHECK_OUT_PENDING, result.parkingEvent().getEventType());
        verify(barrierCommands, never()).scheduleAfterCommit(any(), any(), any(), any());
        assertEquals("https://files.test/license-plate", result.parkingEvent().getLicensePlateImagePath());
        assertEquals("https://files.test/vehicle", result.parkingEvent().getVehicleImagePath());
        assertEquals("https://files.test/person", result.parkingEvent().getPersonImagePath());
        verify(parkingSessionPortOut, never()).save(any(ParkingSession.class));
        verify(cardPortOut, never()).save(any(Card.class));
        verify(fileStoragePort, times(3)).store(any(StoreFileCommand.class));
    }

    @Test
    void shouldRejectCheckoutWithoutVehicleImageBeforeChangingSession() {
        TestData data = validTestData();
        CheckOutCommand command = new CheckOutCommand(
                data.laneId(), "UID-001", "51A-12345", licensePlateImage(), null,
                personImage(), null, null
        );

        assertThrows(BadRequestException.class, () -> parkingCheckOutUseCase.checkOut(command));

        verify(parkingSessionPortOut, never()).save(any(ParkingSession.class));
        verify(fileStoragePort, never()).store(any(StoreFileCommand.class));
    }

    @Test
    void shouldRejectPrepareCheckoutWithoutVehicleImageBeforeChangingSession() {
        TestData data = validTestData();
        CheckOutCommand command = new CheckOutCommand(
                data.laneId(), "UID-001", "51A-12345", licensePlateImage(), null,
                personImage(), null, null
        );

        assertThrows(BadRequestException.class, () -> parkingCheckOutUseCase.prepareVisitorCheckOut(command));

        verify(invoicePortOut, never()).save(any(Invoice.class));
        verify(fileStoragePort, never()).store(any(StoreFileCommand.class));
    }

    @Test
    void shouldCheckOutSubscriptionSessionWithoutInvoice() {
        TestData data = validTestData();
        Card card = card(data.cardId(), data.vehicleTypeId(), CardStatus.IN_USE);
        ParkingSession openSession = subscriptionOpenSession(data);

        mockOperationalTopology(data);
        when(cardPortOut.findByUidForUpdate("UID-001")).thenReturn(Optional.of(card));
        when(parkingSessionPortOut.findOpenByCardId(data.cardId())).thenReturn(Optional.of(openSession));
        when(parkingSessionPortOut.save(any(ParkingSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(cardPortOut.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(fileStoragePort.store(any(StoreFileCommand.class)))
                .thenReturn(storedFile(), storedVehicleFile(), storedPersonFile());
        when(parkingEventPortOut.save(any(ParkingEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(data.actorAccountId());

        CheckOutResult result = parkingCheckOutUseCase.checkOut(command(data.laneId(), "51A-12345"));

        assertEquals(ParkingSessionStatus.CLOSED, result.parkingSession().getStatus());
        assertEquals(data.parkingLotId(), result.parkingSession().getParkingLotId());
        assertEquals(BigDecimal.ZERO, result.parkingSession().getTotalPrice());
        assertEquals(CardStatus.ASSIGNED, card.getStatus());
        assertEquals("SUBSCRIPTION", result.customerType());
        assertEquals("OPEN", result.barrierAction());
        verify(barrierCommands).scheduleAfterCommit(eq(card.getUid()), eq(data.laneId()),
                eq(LaneDirection.OUT), eq(result.parkingEvent().getParkingEventId()));
        assertNull(result.invoice());
        verify(priceRulePortOut, never()).findActiveVisitorRuleByTime(any(), any(), any(), any());
        verify(invoicePortOut, never()).save(any(Invoice.class));
    }

    @Test
    void shouldDeleteAllStoredEvidenceWhenCheckoutEventPersistenceFails() {
        TestData data = validTestData();
        Card card = card(data.cardId(), data.vehicleTypeId(), CardStatus.IN_USE);
        ParkingSession openSession = subscriptionOpenSession(data);
        StoredFile storedLicensePlateFile = storedFile();
        StoredFile storedVehicleFile = storedVehicleFile();
        StoredFile storedPersonFile = storedPersonFile();

        mockOperationalTopology(data);
        when(cardPortOut.findByUidForUpdate("UID-001")).thenReturn(Optional.of(card));
        when(parkingSessionPortOut.findOpenByCardId(data.cardId())).thenReturn(Optional.of(openSession));
        when(parkingSessionPortOut.save(any(ParkingSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(cardPortOut.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(fileStoragePort.store(any(StoreFileCommand.class)))
                .thenReturn(storedLicensePlateFile, storedVehicleFile, storedPersonFile);
        when(parkingEventPortOut.save(any(ParkingEvent.class)))
                .thenThrow(new IllegalStateException("database write failed"));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(data.actorAccountId());

        assertThrows(
                IllegalStateException.class,
                () -> parkingCheckOutUseCase.checkOut(command(data.laneId(), "51A-12345"))
        );

        verify(fileStoragePort).delete(storedLicensePlateFile.objectKey());
        verify(fileStoragePort).delete(storedVehicleFile.objectKey());
        verify(fileStoragePort).delete(storedPersonFile.objectKey());
    }

    @Test
    void shouldRejectCheckOutThroughAnotherParkingLot() {
        TestData data = validTestData();
        Card card = card(data.cardId(), data.vehicleTypeId(), CardStatus.IN_USE);
        ParkingSession openSession = subscriptionOpenSession(data);
        openSession.setParkingLotId(UUID.randomUUID());

        mockOperationalTopology(data);
        when(cardPortOut.findByUidForUpdate("UID-001")).thenReturn(Optional.of(card));
        when(parkingSessionPortOut.findOpenByCardId(data.cardId())).thenReturn(Optional.of(openSession));

        assertThrows(ConflictException.class,
                () -> parkingCheckOutUseCase.checkOut(command(data.laneId(), "51A-12345")));
        verify(parkingSessionPortOut, never()).save(any(ParkingSession.class));
    }

    @Test
    void shouldRejectWhenLicensePlateDoesNotMatchOpenSession() {
        TestData data = validTestData();
        Card card = card(data.cardId(), data.vehicleTypeId(), CardStatus.IN_USE);
        ParkingSession openSession = visitorOpenSession(data, Instant.now().minusSeconds(60 * 60));

        mockOperationalTopology(data);
        when(cardPortOut.findByUidForUpdate("UID-001")).thenReturn(Optional.of(card));
        when(parkingSessionPortOut.findOpenByCardId(data.cardId())).thenReturn(Optional.of(openSession));

        assertThrows(
                ConflictException.class,
                () -> parkingCheckOutUseCase.prepareVisitorCheckOut(command(data.laneId(), "51A-99999"))
        );

        verify(parkingSessionPortOut, never()).save(any(ParkingSession.class));
        verify(cardPortOut, never()).save(any(Card.class));
        verify(fileStoragePort, never()).store(any(StoreFileCommand.class));
        verify(invoicePortOut, never()).save(any(Invoice.class));
    }

    @Test
    void shouldCheckOutQrOnlySubscriptionWithCurrentQr() {
        TestData data = validTestData();
        String qrToken = new SubscriptionQrTokenService().generateToken();
        String qrPayload = SubscriptionQrTokenService.PAYLOAD_PREFIX + qrToken;
        Subscription subscription = subscription(data, qrToken);
        ParkingSession openSession = subscriptionOpenSession(data);
        openSession.setCardId(null);
        openSession.setSubscriptionId(subscription.getSubscriptionId());

        mockOperationalTopology(data);
        when(subscriptionPortOut.findByQrAccessToken(qrToken)).thenReturn(Optional.of(subscription));
        when(subscriptionPortOut.findByIdForUpdate(subscription.getSubscriptionId()))
                .thenReturn(Optional.of(subscription));
        when(parkingSessionPortOut.findOpenBySubscriptionIdForUpdate(subscription.getSubscriptionId()))
                .thenReturn(Optional.of(openSession));
        when(parkingSessionPortOut.save(any(ParkingSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(fileStoragePort.store(any(StoreFileCommand.class)))
                .thenReturn(storedFile(), storedPersonFile());
        when(parkingEventPortOut.save(any(ParkingEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(data.actorAccountId());

        CheckOutResult result = parkingCheckOutUseCase.checkOut(qrCommand(
                data.laneId(),
                "51A-12345",
                qrPayload
        ));

        assertEquals(ParkingSessionStatus.CLOSED, result.parkingSession().getStatus());
        assertEquals("SUBSCRIPTION", result.customerType());
        assertEquals("OPEN", result.barrierAction());
        assertNull(result.invoice());
        verify(cardPortOut, never()).findByUidForUpdate(any());
        verify(cardPortOut, never()).save(any(Card.class));
    }

    @Test
    void shouldReturnLinkedPhysicalCardToAssignedAfterQrCheckOut() {
        TestData data = validTestData();
        String qrToken = new SubscriptionQrTokenService().generateToken();
        String qrPayload = SubscriptionQrTokenService.PAYLOAD_PREFIX + qrToken;
        Subscription subscription = subscription(data, qrToken);
        Card card = card(data.cardId(), data.vehicleTypeId(), CardStatus.IN_USE);
        ParkingSession openSession = subscriptionOpenSession(data);
        openSession.setSubscriptionId(subscription.getSubscriptionId());

        mockOperationalTopology(data);
        when(subscriptionPortOut.findByQrAccessToken(qrToken)).thenReturn(Optional.of(subscription));
        when(subscriptionPortOut.findByIdForUpdate(subscription.getSubscriptionId()))
                .thenReturn(Optional.of(subscription));
        when(parkingSessionPortOut.findOpenBySubscriptionIdForUpdate(subscription.getSubscriptionId()))
                .thenReturn(Optional.of(openSession));
        when(cardPortOut.findByIdForUpdate(data.cardId())).thenReturn(Optional.of(card));
        when(parkingSessionPortOut.save(any(ParkingSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(cardPortOut.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(fileStoragePort.store(any(StoreFileCommand.class)))
                .thenReturn(storedFile(), storedPersonFile());
        when(parkingEventPortOut.save(any(ParkingEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(data.actorAccountId());

        parkingCheckOutUseCase.checkOut(qrCommand(data.laneId(), "51A-12345", qrPayload));

        assertEquals(CardStatus.ASSIGNED, card.getStatus());
        verify(cardPortOut).save(card);
    }

    @Test
    void shouldRejectQrThatWasRefreshed() {
        TestData data = validTestData();
        String oldQrToken = new SubscriptionQrTokenService().generateToken();
        String oldQrPayload = SubscriptionQrTokenService.PAYLOAD_PREFIX + oldQrToken;
        mockOperationalTopology(data);
        when(subscriptionPortOut.findByQrAccessToken(oldQrToken)).thenReturn(Optional.empty());

        assertThrows(
                ConflictException.class,
                () -> parkingCheckOutUseCase.checkOut(qrCommand(
                        data.laneId(),
                        "51A-12345",
                        oldQrPayload
                ))
        );

        verify(parkingSessionPortOut, never()).save(any(ParkingSession.class));
        verify(fileStoragePort, never()).store(any(StoreFileCommand.class));
    }

    private CheckOutCommand command(UUID laneId, String licensePlate) {
        return new CheckOutCommand(
                laneId,
                " UID-001 ",
                licensePlate,
                licensePlateImage(),
                vehicleImage(),
                personImage(),
                " checkout ",
                null
        );
    }

    private CheckOutCommand qrCommand(UUID laneId, String licensePlate, String qrPayload) {
        return new CheckOutCommand(
                laneId,
                null,
                licensePlate,
                licensePlateImage(),
                vehicleImage(),
                personImage(),
                " checkout qr ",
                qrPayload
        );
    }

    private Subscription subscription(TestData data, String qrToken) {
        Subscription subscription = new Subscription();
        subscription.setSubscriptionId(UUID.randomUUID());
        subscription.setParkingLotId(data.parkingLotId());
        subscription.setCustomerId(data.customerId());
        subscription.setCustomerVehicleId(data.customerVehicleId());
        subscription.setQrAccessToken(qrToken);
        subscription.setAccessBlocked(false);
        return subscription;
    }

    private void mockOperationalTopology(TestData data) {
        when(lanePortOut.findById(data.laneId()))
                .thenReturn(Optional.of(lane(data.laneId(), data.gateId(), LaneDirection.OUT, LaneStatus.ACTIVE)));
        when(gatePortOut.findById(data.gateId()))
                .thenReturn(Optional.of(gate(data.gateId(), data.zoneId(), GateStatus.ACTIVE)));
        when(zonePortOut.findById(data.zoneId()))
                .thenReturn(Optional.of(zone(data.zoneId(), data.parkingLotId(), data.vehicleTypeId(), ZoneStatus.ACTIVE)));
        when(parkingLotPortOut.findById(data.parkingLotId()))
                .thenReturn(Optional.of(parkingLot(data.parkingLotId(), ParkingLotStatus.ACTIVE)));
    }

    private ParkingSession visitorOpenSession(TestData data, Instant checkInTime) {
        ParkingSession parkingSession = baseOpenSession(data, checkInTime);
        parkingSession.setCustomerId(null);
        parkingSession.setCustomerVehicleId(null);
        return parkingSession;
    }

    private Invoice checkoutInvoice(TestData data, InvoiceStatus status) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceId(UUID.randomUUID());
        invoice.setParkingSessionId(data.parkingSessionId());
        invoice.setPurpose(InvoicePurpose.PARKING_SESSION);
        invoice.setStatus(status);
        invoice.setFinalAmount(new BigDecimal("20000"));
        return invoice;
    }

    private ParkingEvent pendingCheckoutEvent(TestData data) {
        ParkingEvent event = new ParkingEvent();
        event.setParkingEventId(UUID.randomUUID());
        event.setParkingSessionId(data.parkingSessionId());
        event.setLaneId(data.laneId());
        event.setEventType(ParkingEventType.CHECK_OUT_PENDING);
        event.setLicensePlateDetected("51A-12345");
        return event;
    }

    private ParkingSession subscriptionOpenSession(TestData data) {
        ParkingSession parkingSession = baseOpenSession(data, Instant.now().minusSeconds(6 * 60 * 60));
        parkingSession.setCustomerId(data.customerId());
        parkingSession.setCustomerVehicleId(data.customerVehicleId());
        return parkingSession;
    }

    private ParkingSession baseOpenSession(TestData data, Instant checkInTime) {
        ParkingSession parkingSession = new ParkingSession();
        parkingSession.setParkingSessionId(data.parkingSessionId());
        parkingSession.setCardId(data.cardId());
        parkingSession.setVehicleTypeId(data.vehicleTypeId());
        parkingSession.setParkingLotId(data.parkingLotId());
        parkingSession.setZoneId(data.zoneId());
        parkingSession.setLicensePlateIn("51A-12345");
        parkingSession.setCheckInTime(checkInTime);
        parkingSession.setStatus(ParkingSessionStatus.OPEN);
        return parkingSession;
    }

    private Card card(UUID cardId, UUID vehicleTypeId, CardStatus status) {
        Card card = new Card();
        card.setCardId(cardId);
        card.setCardNumber("C001");
        card.setUid("UID-001");
        card.setCardTypeId(UUID.randomUUID());
        card.setStatus(status);
        return card;
    }

    private PriceRule priceRule(UUID vehicleTypeId, BigDecimal basePrice, LocalTime timeFrom, LocalTime timeTo) {
        PriceRule priceRule = new PriceRule();
        priceRule.setPriceRuleId(UUID.randomUUID());
        priceRule.setPricePlanId(UUID.randomUUID());
        priceRule.setVehicleTypeId(vehicleTypeId);
        priceRule.setTicketTypeId(UUID.randomUUID());
        priceRule.setRuleName("Parking price");
        priceRule.setBasePrice(basePrice);
        priceRule.setTimeFrom(timeFrom);
        priceRule.setTimeTo(timeTo);
        priceRule.setIsActive(Boolean.TRUE);
        return priceRule;
    }

    private Lane lane(UUID laneId, UUID gateId, LaneDirection direction, LaneStatus status) {
        Lane lane = new Lane();
        lane.setLaneId(laneId);
        lane.setGateId(gateId);
        lane.setDirection(direction);
        lane.setStatus(status);
        return lane;
    }

    private Gate gate(UUID gateId, UUID zoneId, GateStatus status) {
        Gate gate = new Gate();
        gate.setGateId(gateId);
        gate.setZoneId(zoneId);
        gate.setStatus(status);
        return gate;
    }

    private Zone zone(UUID zoneId, UUID parkingLotId, UUID vehicleTypeId, ZoneStatus status) {
        Zone zone = new Zone();
        zone.setZoneId(zoneId);
        zone.setParkingLotId(parkingLotId);
        zone.setVehicleTypeId(vehicleTypeId);
        zone.setCapacity(100);
        zone.setStatus(status);
        return zone;
    }

    private ParkingLot parkingLot(UUID parkingLotId, ParkingLotStatus status) {
        ParkingLot parkingLot = new ParkingLot();
        parkingLot.setParkingLotId(parkingLotId);
        parkingLot.setStatus(status);
        return parkingLot;
    }

    private MockMultipartFile licensePlateImage() {
        return new MockMultipartFile(
                "licensePlateImage",
                "plate.jpg",
                "image/jpeg",
                new byte[] {1, 2, 3}
        );
    }

    private MockMultipartFile personImage() {
        return new MockMultipartFile(
                "personImage",
                "person.jpg",
                "image/jpeg",
                new byte[] {4, 5, 6}
        );
    }

    private MockMultipartFile vehicleImage() {
        return new MockMultipartFile(
                "vehicleImage",
                "vehicle.jpg",
                "image/jpeg",
                new byte[] {5, 6}
        );
    }

    private StoredFile storedFile() {
        return new StoredFile(
                "pe/2026/06/29/event/pv-checkout-plate.jpg",
                "plate.jpg",
                "image/jpeg",
                3,
                "checksum"
        );
    }

    private StoredFile storedPersonFile() {
        return new StoredFile(
                "pe/2026/06/29/event/pv-checkout-person.jpg",
                "person.jpg",
                "image/jpeg",
                3,
                "checksum-person"
        );
    }

    private StoredFile storedVehicleFile() {
        return new StoredFile(
                "pe/2026/06/26/event/pv-generated-vehicle.jpg",
                "vehicle.jpg",
                "image/jpeg",
                3,
                "checksum-vehicle"
        );
    }

    private TestData validTestData() {
        return new TestData(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID()
        );
    }

    private record TestData(
            UUID cardId,
            UUID vehicleTypeId,
            UUID laneId,
            UUID gateId,
            UUID zoneId,
            UUID parkingLotId,
            UUID parkingSessionId,
            UUID customerId,
            UUID customerVehicleId
    ) {
        UUID actorAccountId() {
            return UUID.randomUUID();
        }
    }
}
