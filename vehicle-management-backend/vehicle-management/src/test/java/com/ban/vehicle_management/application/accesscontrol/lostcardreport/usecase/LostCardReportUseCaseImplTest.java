package com.ban.vehicle_management.application.accesscontrol.lostcardreport.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.accesscontrol.card.port.out.CardPortOut;
import com.ban.vehicle_management.application.accesscontrol.lostcardreport.authorization.LostCardReportAccessGuard;
import com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardPreviewResult;
import com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardReportWorkflowResult;
import com.ban.vehicle_management.application.accesscontrol.lostcardreport.port.out.LostCardReportPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.billing.invoice.port.out.InvoicePortOut;
import com.ban.vehicle_management.application.billing.payment.port.out.PaymentPortOut;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.parkingevent.port.out.ParkingEventPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.people.customervehicle.port.out.CustomerVehiclePortOut;
import com.ban.vehicle_management.application.storage.port.out.FileAccessPort;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.accesscontrol.lostcardreport.model.LostCardReport;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.billing.invoice.model.Invoice;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.domain.parking.parkingevent.model.ParkingEvent;
import com.ban.vehicle_management.domain.people.customervehicle.model.CustomerVehicle;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.CardStatus;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.LostCardReportContext;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.LostCardReportStatus;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus;
import com.ban.vehicle_management.shared.enumeration.billing.InvoiceStatus;
import com.ban.vehicle_management.shared.enumeration.billing.PaymentStatus;
import com.ban.vehicle_management.shared.enumeration.catalog.PriceRuleUnit;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSessionStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingEventType;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.application.parking.realtime.port.out.ParkingRealtimePublisherPortOut;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.domain.parking.parkingspaceallocation.model.ParkingSpaceAllocation;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceStatusSource;
import com.ban.vehicle_management.shared.enumeration.parking.ManualOccupancyType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.security.access.AccessDeniedException;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LostCardReportUseCaseImplTest {

    private static final UUID REPORT_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID PARKING_SESSION_ID = UUID.fromString("10000000-0000-0000-0000-000000000002");
    private static final UUID CARD_ID = UUID.fromString("10000000-0000-0000-0000-000000000003");
    private static final UUID NEW_CARD_ID = UUID.fromString("10000000-0000-0000-0000-000000000004");
    private static final UUID CUSTOMER_ID = UUID.fromString("10000000-0000-0000-0000-000000000005");
    private static final UUID CUSTOMER_VEHICLE_ID = UUID.fromString("10000000-0000-0000-0000-000000000006");
    private static final UUID VEHICLE_TYPE_ID = UUID.fromString("40000000-0000-0000-0000-000000000002");
    private static final UUID SUBSCRIPTION_ID = UUID.fromString("10000000-0000-0000-0000-000000000007");
    private static final UUID PRICE_RULE_ID = UUID.fromString("10000000-0000-0000-0000-000000000008");
    private static final UUID INVOICE_ID = UUID.fromString("10000000-0000-0000-0000-000000000009");
    private static final UUID ACCOUNT_ID = UUID.fromString("10000000-0000-0000-0000-000000000010");
    private static final UUID CARD_TYPE_ID = UUID.fromString("10000000-0000-0000-0000-000000000011");
    private static final UUID PARKING_LOT_ID = UUID.fromString("10000000-0000-0000-0000-000000000012");

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;

    @Mock
    private LostCardReportAccessGuard lostCardReportAccessGuard;

    @Mock
    private LostCardReportPortOut lostCardReportPortOut;

    @Mock
    private ParkingSessionPortOut parkingSessionPortOut;

    @Mock
    private ParkingEventPortOut parkingEventPortOut;

    @Mock
    private SubscriptionPortOut subscriptionPortOut;

    @Mock
    private CardPortOut cardPortOut;

    @Mock
    private PriceRulePortOut priceRulePortOut;

    @Mock
    private InvoicePortOut invoicePortOut;

    @Mock
    private PaymentPortOut paymentPortOut;

    @Mock
    private CustomerVehiclePortOut customerVehiclePortOut;

    @Mock
    private FileAccessPort fileAccessPort;

    @Mock
    private OrganizationAccessGuard organizationAccessGuard;

    @Mock
    private ParkingLotPortOut parkingLotPortOut;

    @Mock private ParkingSpacePortOut parkingSpacePortOut;
    @Mock private ParkingSpaceAllocationPortOut allocationPortOut;
    @Mock private ParkingRealtimePublisherPortOut parkingRealtimePublisher;

    @InjectMocks
    private LostCardReportUseCaseImpl lostCardReportUseCase;

    @BeforeEach
    void usePlatformScopeForExistingWorkflowTests() {
        lenient().when(organizationAccessGuard.resolveAccessibleParkingLotIds(parkingLotPortOut)).thenReturn(null);
    }

    @Test
    void shouldPreviewVisitorLostCardInParking() {
        ParkingSession session = visitorOpenSession();
        ParkingEvent checkInEvent = new ParkingEvent();
        checkInEvent.setParkingSessionId(PARKING_SESSION_ID);
        checkInEvent.setEventType(ParkingEventType.CHECK_IN);
        checkInEvent.setLicensePlateImagePath("parking/check-in/plate.jpg");
        checkInEvent.setPersonImagePath("parking/check-in/person.jpg");
        stubVisitorPriceRules();

        when(parkingSessionPortOut.findOpenByLicensePlateIn("60K82301")).thenReturn(List.of(session));
        when(cardPortOut.findById(CARD_ID)).thenReturn(Optional.of(card(CardStatus.IN_USE)));
        when(parkingEventPortOut.findLatestBySessionIdAndEventType(PARKING_SESSION_ID, ParkingEventType.CHECK_IN))
                .thenReturn(Optional.of(checkInEvent));
        when(fileAccessPort.createReadUrl("parking/check-in/plate.jpg", 15 * 60))
                .thenReturn("https://minio.test/plate.jpg");
        when(fileAccessPort.createReadUrl("parking/check-in/person.jpg", 15 * 60))
                .thenReturn("https://minio.test/person.jpg");

        LostCardPreviewResult result = lostCardReportUseCase.previewByLicensePlate(" 60K8-2301 ", PARKING_LOT_ID);

        assertEquals(LostCardReportContext.VISITOR_IN_PARKING, result.context());
        assertEquals(PARKING_LOT_ID, result.parkingLotId());
        assertEquals(session, result.parkingSession());
        assertEquals(CARD_ID, result.cardId());
        assertEquals(new BigDecimal("50000"), result.lostCardFee());
        assertEquals(result.ticketPrice().add(result.lostCardFee()), result.totalAmount());
        assertEquals("https://minio.test/plate.jpg", result.checkInLicensePlateImagePath());
        assertEquals("https://minio.test/person.jpg", result.checkInPersonImagePath());
        verify(lostCardReportAccessGuard).ensureCanRead();
    }

    @Test
    void shouldPreviewOnlyTheSelectedParkingLotWhenPlateIsOpenInTwoLots() {
        ParkingSession selected = visitorOpenSession();
        ParkingSession other = visitorOpenSession();
        other.setParkingLotId(UUID.randomUUID());
        stubVisitorPriceRules();
        when(parkingSessionPortOut.findOpenByLicensePlateIn("60K82301"))
                .thenReturn(List.of(other, selected));
        when(cardPortOut.findById(CARD_ID)).thenReturn(Optional.of(card(CardStatus.IN_USE)));

        LostCardPreviewResult result = lostCardReportUseCase.previewByLicensePlate("60K8-2301", PARKING_LOT_ID);

        assertEquals(PARKING_LOT_ID, result.parkingLotId());
        assertEquals(selected, result.parkingSession());
    }

    @Test
    void shouldRejectPreviewOutsideTheAccountsParkingLotScope() {
        when(organizationAccessGuard.resolveAccessibleParkingLotIds(parkingLotPortOut))
                .thenReturn(java.util.Set.of(UUID.randomUUID()));

        assertThrows(AccessDeniedException.class,
                () -> lostCardReportUseCase.previewByLicensePlate("60K8-2301", PARKING_LOT_ID));
        verifyNoInteractions(parkingSessionPortOut);
    }

    @Test
    void shouldCreateVisitorLostCardReportAndInvoice() {
        ParkingSession session = visitorOpenSession();
        Card card = card(CardStatus.IN_USE);
        LostCardReport request = createVisitorReportRequest();
        stubVisitorPriceRules();

        when(parkingSessionPortOut.findById(PARKING_SESSION_ID)).thenReturn(Optional.of(session));
        when(cardPortOut.findById(CARD_ID)).thenReturn(Optional.of(card));
        when(lostCardReportPortOut.existsOpenByCardId(CARD_ID)).thenReturn(false);
        when(lostCardReportPortOut.existsOpenByParkingSessionId(PARKING_SESSION_ID)).thenReturn(false);
        when(parkingSessionPortOut.save(any(ParkingSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(cardPortOut.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(lostCardReportPortOut.save(any(LostCardReport.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(invoicePortOut.existsByLostCardReportIdAndStatusIn(any(UUID.class), anyList())).thenReturn(false);
        when(invoicePortOut.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LostCardReportWorkflowResult result = lostCardReportUseCase.createReport(request);

        assertNotNull(result.lostCardReport().getLostCardReportId());
        assertEquals(LostCardReportContext.VISITOR_IN_PARKING, result.lostCardReport().getContext());
        assertEquals(PARKING_LOT_ID, result.lostCardReport().getParkingLotId());
        assertEquals(LostCardReportStatus.OPEN, result.lostCardReport().getStatus());
        assertEquals(ParkingSessionStatus.LOST_CARD, result.parkingSession().getStatus());
        assertEquals(CardStatus.LOST, card.getStatus());
        assertEquals(InvoiceStatus.UNPAID, result.invoice().getStatus());
        assertEquals(result.lostCardReport().getLostCardReportId(), result.invoice().getLostCardReportId());
        verify(lostCardReportAccessGuard).ensureCanCreate();
    }

    @Test
    void shouldRejectCreateWhenOpenReportAlreadyExistsForParkingSession() {
        ParkingSession session = visitorOpenSession();
        Card card = card(CardStatus.IN_USE);
        LostCardReport request = createVisitorReportRequest();

        when(parkingSessionPortOut.findById(PARKING_SESSION_ID)).thenReturn(Optional.of(session));
        when(cardPortOut.findById(CARD_ID)).thenReturn(Optional.of(card));
        when(lostCardReportPortOut.existsOpenByCardId(CARD_ID)).thenReturn(false);
        when(lostCardReportPortOut.existsOpenByParkingSessionId(PARKING_SESSION_ID)).thenReturn(true);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> lostCardReportUseCase.createReport(request)
        );

        assertEquals("Open lost card report already exists for parking session", exception.getMessage());
        verify(parkingSessionPortOut, never()).save(any(ParkingSession.class));
        verify(cardPortOut, never()).save(any(Card.class));
        verify(lostCardReportPortOut, never()).save(any(LostCardReport.class));
    }

    @Test
    void shouldRejectLossTimeBeforeParkingCheckIn() {
        ParkingSession session = visitorOpenSession();
        LostCardReport request = createVisitorReportRequest();
        request.setTimeOfLost(session.getCheckInTime().minusSeconds(1));

        when(parkingSessionPortOut.findById(PARKING_SESSION_ID)).thenReturn(Optional.of(session));

        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> lostCardReportUseCase.createReport(request)
        );

        assertEquals("Thời gian mất thẻ không được trước thời gian check-in.", exception.getMessage());
        verify(parkingSessionPortOut, never()).save(any(ParkingSession.class));
        verify(lostCardReportPortOut, never()).save(any(LostCardReport.class));
    }

    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false", "true,true"})
    void shouldResolveInParkingReportAndReleaseSpace(boolean registered, boolean reserved) {
        LostCardReport report = openVisitorReport();
        ParkingSession session = visitorLostCardSession();
        Invoice invoice = paidLostCardInvoice();
        if (registered) {
            report.setContext(LostCardReportContext.REGISTERED_IN_PARKING);
            report.setSubscriptionId(SUBSCRIPTION_ID);
            Subscription subscription = activeSubscription();
            Card replacement = card(CardStatus.AVAILABLE);
            replacement.setCardId(NEW_CARD_ID);
            when(subscriptionPortOut.findById(SUBSCRIPTION_ID)).thenReturn(Optional.of(subscription));
            when(cardPortOut.findById(NEW_CARD_ID)).thenReturn(Optional.of(replacement));
            when(cardPortOut.findById(CARD_ID)).thenReturn(Optional.of(card(CardStatus.LOST)));
            when(subscriptionPortOut.save(subscription)).thenReturn(subscription);
        }
        UUID spaceId = UUID.randomUUID();
        session.setParkingSpaceId(spaceId);
        session.setZoneId(UUID.randomUUID());
        ParkingSpace space = new ParkingSpace();
        space.setParkingSpaceId(spaceId);
        space.setCode("A-01");
        space.setLifecycleStatus("ACTIVE");
        space.setVersion(0L);
        space.setZoneId(session.getZoneId());
        space.setStatus(ParkingSpaceStatus.OCCUPIED);
        space.setManualOccupancyType(ManualOccupancyType.VISITOR);
        when(parkingSpacePortOut.findByIdForUpdate(spaceId)).thenReturn(Optional.of(space));
        when(allocationPortOut.findActiveAllocationsForSpaceOnDate(eq(spaceId), any(LocalDate.class)))
                .thenReturn(reserved ? List.of(new ParkingSpaceAllocation()) : List.of());

        when(lostCardReportPortOut.findById(REPORT_ID)).thenReturn(Optional.of(report));
        when(invoicePortOut.findAll(
                isNull(),
                isNull(),
                isNull(),
                eq(REPORT_ID),
                isNull(),
                isNull(),
                isNull(),
                isNull()
        )).thenReturn(List.of(invoice));
        when(parkingSessionPortOut.findByIdForUpdate(PARKING_SESSION_ID)).thenReturn(Optional.of(session));
        when(parkingSessionPortOut.save(any(ParkingSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(ACCOUNT_ID);
        when(lostCardReportPortOut.save(any(LostCardReport.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LostCardReportWorkflowResult result = lostCardReportUseCase.resolveReport(REPORT_ID, registered ? NEW_CARD_ID : null);

        assertEquals(LostCardReportStatus.RESOLVED, result.lostCardReport().getStatus());
        assertEquals(ACCOUNT_ID, result.lostCardReport().getResolvedBy());
        assertEquals(ParkingSessionStatus.CLOSED, result.parkingSession().getStatus());
        assertEquals("OPEN", result.barrierAction());
        assertEquals(reserved ? ParkingSpaceStatus.RESERVED : ParkingSpaceStatus.AVAILABLE, space.getStatus());
        assertEquals(ParkingSpaceStatusSource.AUTOMATIC, space.getStatusSource());
        assertEquals(null, space.getManualOccupancyType());
        verify(parkingSpacePortOut).save(space);
        verify(parkingRealtimePublisher).publish(org.mockito.ArgumentMatchers.argThat(event ->
                "PARKING_SPACE_STATUS_CHANGED".equals(event.eventType())
                        && spaceId.equals(event.parkingSpaceId())
                        && "LOST_CARD_RESOLVED".equals(event.summary().get("reason"))));
        verify(lostCardReportAccessGuard).ensureCanUpdate();
    }

    @Test
    void shouldCancelVisitorLostCardReportAndRestoreSessionAndCard() {
        LostCardReport report = openVisitorReport();
        ParkingSession session = visitorLostCardSession();
        Card oldCard = card(CardStatus.LOST);
        Invoice invoice = unpaidLostCardInvoice();

        when(lostCardReportPortOut.findById(REPORT_ID)).thenReturn(Optional.of(report));
        when(invoicePortOut.findAll(
                nullable(UUID.class),
                nullable(UUID.class),
                nullable(UUID.class),
                eq(REPORT_ID),
                nullable(InvoiceStatus.class),
                nullable(Instant.class),
                nullable(Instant.class),
                nullable(String.class)
        )).thenReturn(List.of(invoice));
        when(paymentPortOut.existsByInvoiceIdAndStatus(INVOICE_ID, PaymentStatus.SUCCESS)).thenReturn(false);
        when(invoicePortOut.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(parkingSessionPortOut.findById(PARKING_SESSION_ID)).thenReturn(Optional.of(session));
        when(cardPortOut.findById(CARD_ID)).thenReturn(Optional.of(oldCard));
        when(cardPortOut.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(parkingSessionPortOut.save(any(ParkingSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(ACCOUNT_ID);
        when(lostCardReportPortOut.save(any(LostCardReport.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LostCardReportWorkflowResult result = lostCardReportUseCase.cancelReport(REPORT_ID, "Khach tim lai duoc the");

        assertEquals(LostCardReportStatus.CANCELLED, result.lostCardReport().getStatus());
        assertEquals(InvoiceStatus.CANCELLED, result.invoice().getStatus());
        assertEquals(ParkingSessionStatus.OPEN, result.parkingSession().getStatus());
        assertEquals(CardStatus.IN_USE, oldCard.getStatus());
        verify(lostCardReportAccessGuard).ensureCanUpdate();
    }

    @Test
    void finalizedReportsCannotRepeatBillingOrParkingEffects() {
        for (LostCardReportStatus finalStatus : List.of(LostCardReportStatus.CANCELLED, LostCardReportStatus.RESOLVED)) {
            LostCardReport report = openVisitorReport();
            report.setStatus(finalStatus);
            when(lostCardReportPortOut.findById(REPORT_ID)).thenReturn(Optional.of(report));

            assertThrows(ConflictException.class, () -> lostCardReportUseCase.resolveReport(REPORT_ID, null));
            assertThrows(ConflictException.class, () -> lostCardReportUseCase.cancelReport(REPORT_ID, "Repeated decision"));
            assertEquals(finalStatus, report.getStatus());
        }

        verify(lostCardReportPortOut, never()).save(any(LostCardReport.class));
        verifyNoInteractions(invoicePortOut, paymentPortOut, cardPortOut, parkingSessionPortOut);
    }

    @Test
    void shouldResolveRegisteredOutsideReportWithNewCard() {
        LostCardReport report = openRegisteredOutsideReport();
        Subscription subscription = activeSubscription();
        Card oldCard = card(CardStatus.LOST);
        Card newCard = card(CardStatus.AVAILABLE);
        newCard.setCardId(NEW_CARD_ID);
        Invoice invoice = paidLostCardInvoice();

        when(lostCardReportPortOut.findById(REPORT_ID)).thenReturn(Optional.of(report));
        when(invoicePortOut.findAll(
                nullable(UUID.class),
                nullable(UUID.class),
                nullable(UUID.class),
                eq(REPORT_ID),
                nullable(InvoiceStatus.class),
                nullable(Instant.class),
                nullable(Instant.class),
                nullable(String.class)
        )).thenReturn(List.of(invoice));
        when(subscriptionPortOut.findById(SUBSCRIPTION_ID)).thenReturn(Optional.of(subscription));
        when(cardPortOut.findById(CARD_ID)).thenReturn(Optional.of(oldCard));
        when(cardPortOut.findById(NEW_CARD_ID)).thenReturn(Optional.of(newCard));
        when(cardPortOut.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(ACCOUNT_ID);
        when(lostCardReportPortOut.save(any(LostCardReport.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LostCardReportWorkflowResult result = lostCardReportUseCase.resolveReport(REPORT_ID, NEW_CARD_ID);

        assertEquals(LostCardReportStatus.RESOLVED, result.lostCardReport().getStatus());
        assertEquals(CardStatus.ASSIGNED, newCard.getStatus());
        assertEquals(NEW_CARD_ID, result.subscription().getCardId());
        assertEquals("NONE", result.barrierAction());
        verifyNoInteractions(parkingSpacePortOut, allocationPortOut, parkingRealtimePublisher);
    }

    @Test
    void shouldReturnOnlyAvailableCardsWithSameCardTypeForRegisteredReport() {
        LostCardReport report = openRegisteredOutsideReport();
        Card oldCard = card(CardStatus.LOST);
        Card replacementCard = card(CardStatus.AVAILABLE);
        replacementCard.setCardId(NEW_CARD_ID);
        replacementCard.setCardNumber("R002");

        when(lostCardReportPortOut.findById(REPORT_ID)).thenReturn(Optional.of(report));
        when(cardPortOut.findById(CARD_ID)).thenReturn(Optional.of(oldCard));
        when(cardPortOut.findAll(CardStatus.AVAILABLE, CARD_TYPE_ID, null, null))
                .thenReturn(List.of(replacementCard));

        var result = lostCardReportUseCase.getAvailableReplacementCards(REPORT_ID);

        assertEquals(1, result.size());
        assertEquals(NEW_CARD_ID, result.getFirst().cardId());
        assertEquals("R002", result.getFirst().cardNumber());
        assertEquals(CARD_TYPE_ID, result.getFirst().cardTypeId());
        verify(lostCardReportAccessGuard).ensureCanUpdate();
    }

    private void stubVisitorPriceRules() {
        PriceRule dayRule = priceRule(new BigDecimal("4000"), new BigDecimal("50000"), LocalTime.of(6, 0), LocalTime.of(19, 59, 59));
        PriceRule nightRule = priceRule(new BigDecimal("8000"), new BigDecimal("50000"), LocalTime.of(20, 0), LocalTime.of(5, 59, 59));

        when(priceRulePortOut.findActiveVisitorRuleByTime(
                eq(PARKING_LOT_ID),
                eq(VEHICLE_TYPE_ID),
                any(LocalDate.class),
                any(LocalTime.class)
        )).thenAnswer(invocation -> {
            LocalTime localTime = invocation.getArgument(3);
            return LocalTime.MIDNIGHT.equals(localTime) ? Optional.of(nightRule) : Optional.of(dayRule);
        });
    }

    private ParkingSession visitorOpenSession() {
        ParkingSession session = baseSession();
        session.setStatus(ParkingSessionStatus.OPEN);
        return session;
    }

    private ParkingSession visitorLostCardSession() {
        ParkingSession session = baseSession();
        session.setStatus(ParkingSessionStatus.LOST_CARD);
        session.setCheckOutTime(Instant.parse("2026-06-29T05:00:00Z"));
        session.setTotalPrice(new BigDecimal("4000"));
        return session;
    }

    private ParkingSession baseSession() {
        ParkingSession session = new ParkingSession();
        session.setParkingSessionId(PARKING_SESSION_ID);
        session.setCardId(CARD_ID);
        session.setParkingLotId(PARKING_LOT_ID);
        session.setVehicleTypeId(VEHICLE_TYPE_ID);
        session.setLicensePlateIn("60K8-2301");
        session.setCheckInTime(Instant.now().minusSeconds(1800));
        return session;
    }

    private LostCardReport createVisitorReportRequest() {
        LostCardReport report = new LostCardReport();
        report.setParkingSessionId(PARKING_SESSION_ID);
        report.setTimeOfLost(Instant.now().minusSeconds(600));
        report.setReporterName("Nguyen Van A");
        report.setReporterPhone("0901234567");
        report.setIdentifyCard("080112345678");
        report.setNote("Khach bao mat the");
        return report;
    }

    private LostCardReport openVisitorReport() {
        LostCardReport report = baseReport();
        report.setParkingSessionId(PARKING_SESSION_ID);
        report.setContext(LostCardReportContext.VISITOR_IN_PARKING);
        return report;
    }

    private LostCardReport openRegisteredOutsideReport() {
        LostCardReport report = baseReport();
        report.setSubscriptionId(SUBSCRIPTION_ID);
        report.setCustomerId(CUSTOMER_ID);
        report.setContext(LostCardReportContext.REGISTERED_OUTSIDE);
        report.setTicketPrice(BigDecimal.ZERO);
        return report;
    }

    private LostCardReport baseReport() {
        LostCardReport report = new LostCardReport();
        report.setLostCardReportId(REPORT_ID);
        report.setCardId(CARD_ID);
        report.setParkingLotId(PARKING_LOT_ID);
        report.setNotificationTime(Instant.now().minusSeconds(300));
        report.setTimeOfLost(Instant.now().minusSeconds(600));
        report.setTicketPrice(new BigDecimal("4000"));
        report.setLostCardFee(new BigDecimal("50000"));
        report.setReporterName("Nguyen Van A");
        report.setReporterPhone("0901234567");
        report.setIdentifyCard("080112345678");
        report.setStatus(LostCardReportStatus.OPEN);
        return report;
    }

    private Card card(CardStatus status) {
        Card card = new Card();
        card.setCardId(CARD_ID);
        card.setCardNumber("V001");
        card.setUid("RFID-001");
        card.setCardTypeId(CARD_TYPE_ID);
        card.setParkingLotId(PARKING_LOT_ID);
        card.setStatus(status);
        return card;
    }

    private PriceRule priceRule(BigDecimal basePrice, BigDecimal lostCardFee, LocalTime timeFrom, LocalTime timeTo) {
        PriceRule priceRule = new PriceRule();
        priceRule.setPriceRuleId(PRICE_RULE_ID);
        priceRule.setVehicleTypeId(VEHICLE_TYPE_ID);
        priceRule.setBasePrice(basePrice);
        priceRule.setLostCardFee(lostCardFee);
        priceRule.setTimeFrom(timeFrom);
        priceRule.setTimeTo(timeTo);
        priceRule.setUnit(PriceRuleUnit.TURN);
        priceRule.setIsActive(true);
        return priceRule;
    }

    private Invoice unpaidLostCardInvoice() {
        Invoice invoice = new Invoice();
        invoice.setInvoiceId(INVOICE_ID);
        invoice.setInvoiceNo("INV-20260629120000-TEST0001");
        invoice.setLostCardReportId(REPORT_ID);
        invoice.setAmount(new BigDecimal("54000"));
        invoice.setDiscountAmount(BigDecimal.ZERO);
        invoice.setFinalAmount(new BigDecimal("54000"));
        invoice.setStatus(InvoiceStatus.UNPAID);
        invoice.setIssuedAt(Instant.now().minusSeconds(120));
        return invoice;
    }

    private Invoice paidLostCardInvoice() {
        Invoice invoice = unpaidLostCardInvoice();
        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaidAt(Instant.now().minusSeconds(60));
        return invoice;
    }

    private Subscription activeSubscription() {
        Subscription subscription = new Subscription();
        subscription.setSubscriptionId(SUBSCRIPTION_ID);
        subscription.setCustomerId(CUSTOMER_ID);
        subscription.setCustomerVehicleId(CUSTOMER_VEHICLE_ID);
        subscription.setCardId(CARD_ID);
        subscription.setPriceRuleId(PRICE_RULE_ID);
        subscription.setEffectiveFrom(LocalDate.now().minusDays(1));
        subscription.setEffectiveTo(LocalDate.now().plusDays(30));
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        return subscription;
    }

    private CustomerVehicle customerVehicle() {
        CustomerVehicle customerVehicle = new CustomerVehicle();
        customerVehicle.setCustomerVehicleId(CUSTOMER_VEHICLE_ID);
        customerVehicle.setCustomerId(CUSTOMER_ID);
        customerVehicle.setVehicleTypeId(VEHICLE_TYPE_ID);
        customerVehicle.setLicensePlate("60K8-2301");
        return customerVehicle;
    }
}
