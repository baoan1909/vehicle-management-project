package com.ban.vehicle_management.application.parking.customerreservation.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionQrImagePortOut;
import com.ban.vehicle_management.application.billing.invoice.port.out.InvoicePortOut;
import com.ban.vehicle_management.application.billing.payment.authorization.PaymentAccessGuard;
import com.ban.vehicle_management.application.billing.payment.model.command.SepayWebhookCommand;
import com.ban.vehicle_management.application.billing.payment.model.result.SepayWebhookData;
import com.ban.vehicle_management.application.billing.payment.port.in.PaymentCompletionPortIn;
import com.ban.vehicle_management.application.billing.payment.port.out.PaymentPortOut;
import com.ban.vehicle_management.application.billing.payment.port.out.SepayGatewayPortOut;
import com.ban.vehicle_management.application.billing.payment.port.out.SepayQuotaPortOut;
import com.ban.vehicle_management.application.billing.payment.usecase.SepayPaymentUseCaseImpl;
import com.ban.vehicle_management.application.catalog.availability.port.out.ParkingLotCatalogAvailabilityPortOut;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.parking.availability.ParkingAvailabilityQuery;
import com.ban.vehicle_management.application.parking.customerreservation.port.out.CustomerReservationPortOut;
import com.ban.vehicle_management.application.parking.customerreservation.service.ReservationQrService;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.parkinglevel.port.out.ParkingLevelPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.in.ParkingCheckoutCompletionPortIn;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.application.people.customer.authorization.CustomerIdentityResolver;
import com.ban.vehicle_management.domain.billing.invoice.model.Invoice;
import com.ban.vehicle_management.domain.billing.payment.model.Payment;
import com.ban.vehicle_management.domain.billing.payment.policy.PaymentPolicy;
import com.ban.vehicle_management.domain.parking.customerreservation.model.CustomerReservation;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.domain.parking.parkinglevel.model.ParkingLevel;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.shared.enumeration.parking.CustomerReservationStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import com.ban.vehicle_management.shared.enumeration.billing.InvoicePurpose;
import com.ban.vehicle_management.shared.enumeration.billing.InvoiceStatus;
import com.ban.vehicle_management.shared.enumeration.billing.PaymentStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CustomerReservationUseCaseImplTest {
    private CustomerReservationPortOut reservations;
    private SubscriptionQrImagePortOut qrImages;
    private ParkingLotPortOut lots;
    private ZonePortOut zones;
    private ParkingLevelPortOut levels;
    private ParkingSpacePortOut spaces;
    private ParkingSessionPortOut sessions;
    private ParkingLotCatalogAvailabilityPortOut catalogAvailability;
    private InvoicePortOut invoices;
    private CustomerReservationUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        reservations = mock(CustomerReservationPortOut.class);
        qrImages = mock(SubscriptionQrImagePortOut.class);
        lots = mock(ParkingLotPortOut.class);
        zones = mock(ZonePortOut.class);
        levels = mock(ParkingLevelPortOut.class);
        spaces = mock(ParkingSpacePortOut.class);
        sessions = mock(ParkingSessionPortOut.class);
        catalogAvailability = mock(ParkingLotCatalogAvailabilityPortOut.class);
        invoices = mock(InvoicePortOut.class);
        useCase = new CustomerReservationUseCaseImpl(reservations,
                mock(CustomerIdentityResolver.class), mock(CurrentAccountPortIn.class),
                lots, zones, levels,
                spaces, mock(ParkingSpaceAllocationPortOut.class),
                sessions, mock(ParkingAvailabilityQuery.class),
                catalogAvailability, mock(PriceRulePortOut.class),
                invoices, new ReservationQrService(),
                qrImages);
    }

    @Test
    void paidReservationGetsOneHourFromConfirmedPayment() {
        CustomerReservation reservation = pending();
        Instant paidAt = Instant.now();
        reservation.setPaymentHoldExpiresAt(paidAt.plusSeconds(300));
        when(reservations.findByInvoiceIdForUpdate(reservation.getInvoiceId()))
                .thenReturn(Optional.of(reservation));

        useCase.onPaymentConfirmed(reservation.getInvoiceId(), paidAt);

        assertEquals(CustomerReservationStatus.HELD, reservation.getStatus());
        assertEquals(paidAt.plusSeconds(3600), reservation.getCheckInDeadline());
        verify(reservations).save(reservation);
    }

    @Test
    void latePaymentWhileReservationStillAwaitsPaymentRequiresManualReview() {
        CustomerReservation reservation = pending();
        Instant paidAt = Instant.now().minusSeconds(1);
        reservation.setPaymentHoldExpiresAt(paidAt.minusSeconds(1));
        when(reservations.findByInvoiceIdForUpdate(reservation.getInvoiceId()))
                .thenReturn(Optional.of(reservation));

        useCase.onPaymentConfirmed(reservation.getInvoiceId(), paidAt);

        assertEquals(CustomerReservationStatus.PAYMENT_REVIEW, reservation.getStatus());
        assertEquals(paidAt, reservation.getPaidAt());
        assertNull(reservation.getCheckInDeadline());
        verify(reservations).save(reservation);
    }

    @Test
    void latePaymentAfterSchedulerExpirationNeedsManualReview() {
        CustomerReservation reservation = pending();
        reservation.setStatus(CustomerReservationStatus.EXPIRED);
        Instant paidAt = Instant.now();
        when(reservations.findByInvoiceIdForUpdate(reservation.getInvoiceId()))
                .thenReturn(Optional.of(reservation));

        useCase.onPaymentConfirmed(reservation.getInvoiceId(), paidAt);

        assertEquals(CustomerReservationStatus.PAYMENT_REVIEW, reservation.getStatus());
        assertEquals(paidAt, reservation.getPaidAt());
        assertNull(reservation.getCheckInDeadline());
        verify(reservations).save(reservation);
    }

    @Test
    void expirySendsAnAlreadyPaidPendingReservationToReviewWithoutRestoringTheHold() {
        CustomerReservation reservation = pending();
        reservation.setPaymentHoldExpiresAt(Instant.now().minusSeconds(60));
        Instant paidAt = Instant.now().minusSeconds(120);
        Invoice invoice = new Invoice();
        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaidAt(paidAt);
        when(reservations.findExpired(any(Instant.class))).thenReturn(List.of(reservation));
        when(reservations.findByIdForUpdate(reservation.getReservationId())).thenReturn(Optional.of(reservation));
        when(invoices.findById(reservation.getInvoiceId())).thenReturn(Optional.of(invoice));

        assertEquals(1, useCase.expireDue());

        assertEquals(CustomerReservationStatus.PAYMENT_REVIEW, reservation.getStatus());
        assertEquals(paidAt, reservation.getPaidAt());
        assertNull(reservation.getCheckInDeadline());
        verify(reservations).save(reservation);
    }

    @Test
    void expiredPaidReservationCannotCheckInByPlate() {
        CustomerReservation reservation = pending();
        reservation.setStatus(CustomerReservationStatus.HELD);
        reservation.setParkingLotId(UUID.randomUUID());
        reservation.setZoneId(UUID.randomUUID());
        reservation.setVehicleTypeId(UUID.randomUUID());
        reservation.setLicensePlate("59A12345");
        reservation.setCheckInDeadline(Instant.now().minusSeconds(1));
        Instant now = Instant.now();
        when(reservations.findHeldByPlateForUpdate(reservation.getParkingLotId(),
                reservation.getLicensePlate(), now)).thenReturn(java.util.List.of(reservation));

        assertThrows(ConflictException.class, () -> useCase.resolveForCheckIn(
                reservation.getParkingLotId(), reservation.getZoneId(),
                reservation.getVehicleTypeId(), reservation.getLicensePlate(), null, now));
    }

    @Test
    void guestCanPayOnlyWithReservationSecret() {
        CustomerReservation reservation = pending();
        reservation.setQrToken(new ReservationQrService().generateToken());
        when(reservations.findById(reservation.getReservationId()))
                .thenReturn(Optional.of(reservation));

        assertEquals(reservation.getInvoiceId(), useCase.authorizeGuestPayment(
                reservation.getReservationId(), reservation.getQrToken()));
        assertThrows(NotFoundException.class, () -> useCase.authorizeGuestPayment(
                reservation.getReservationId(), new ReservationQrService().generateToken()));
    }

    @Test
    void guestCannotCreatePaymentAfterTemporaryHoldExpires() {
        CustomerReservation reservation = pending();
        reservation.setQrToken(new ReservationQrService().generateToken());
        reservation.setPaymentHoldExpiresAt(Instant.now().minusSeconds(1));
        when(reservations.findById(reservation.getReservationId()))
                .thenReturn(Optional.of(reservation));

        assertThrows(ConflictException.class, () -> useCase.authorizeGuestPayment(
                reservation.getReservationId(), reservation.getQrToken()));
    }

    @Test
    void guestReservationDetailIncludesLotLevelZoneAndSpace() {
        CustomerReservation reservation = pending();
        reservation.setQrToken(new ReservationQrService().generateToken());
        reservation.setParkingLotId(UUID.randomUUID());
        reservation.setZoneId(UUID.randomUUID());
        reservation.setParkingSpaceId(UUID.randomUUID());
        ParkingLot lot = new ParkingLot();
        lot.setName("Bãi xe Nông Lâm");
        Zone zone = new Zone();
        zone.setName("Khu A");
        zone.setParkingLevelId(UUID.randomUUID());
        ParkingLevel level = new ParkingLevel();
        level.setName("Tầng 1");
        ParkingSpace space = new ParkingSpace();
        space.setCode("A-06");
        when(reservations.findById(reservation.getReservationId())).thenReturn(Optional.of(reservation));
        when(lots.findById(reservation.getParkingLotId())).thenReturn(Optional.of(lot));
        when(zones.findById(reservation.getZoneId())).thenReturn(Optional.of(zone));
        when(levels.findById(zone.getParkingLevelId())).thenReturn(Optional.of(level));
        when(spaces.findById(reservation.getParkingSpaceId())).thenReturn(Optional.of(space));

        var result = useCase.getGuest(reservation.getReservationId(), reservation.getQrToken());

        assertEquals("Bãi xe Nông Lâm", result.parkingLotName());
        assertEquals("Tầng 1", result.parkingLevelName());
        assertEquals("Khu A", result.zoneName());
        assertEquals("A-06", result.parkingSpaceCode());
    }

    @Test
    void cannotReserveAtLotWhileSamePlateHasOpenSessionThere() {
        UUID lotId = UUID.randomUUID();
        UUID zoneId = UUID.randomUUID();
        UUID vehicleTypeId = UUID.randomUUID();
        ParkingLot lot = new ParkingLot();
        lot.setStatus(ParkingLotStatus.ACTIVE);
        Zone zone = new Zone();
        zone.setParkingLotId(lotId);
        zone.setStatus(ZoneStatus.ACTIVE);
        zone.setVehicleTypeId(vehicleTypeId);
        ParkingSession session = new ParkingSession();
        session.setParkingLotId(lotId);
        when(lots.findById(lotId)).thenReturn(Optional.of(lot));
        when(catalogAvailability.isVehicleTypeEnabled(lotId, vehicleTypeId)).thenReturn(true);
        when(zones.findByIdForUpdate(zoneId)).thenReturn(Optional.of(zone));
        when(sessions.findOpenByLicensePlateIn("60A99999")).thenReturn(java.util.List.of(session));

        ConflictException error = assertThrows(ConflictException.class, () -> useCase.createGuest(
                lotId, zoneId, null, vehicleTypeId, "60A-999.99", true));

        assertEquals("This license plate already has an open parking session in the parking lot",
                error.getMessage());
        verify(sessions).findOpenByLicensePlateIn("60A99999");
        verify(reservations, never()).save(any());
    }

    @Test
    void paidGuestReservationIssuesQrForCheckIn() {
        CustomerReservation reservation = pending();
        reservation.setQrToken(new ReservationQrService().generateToken());
        reservation.setParkingLotId(UUID.randomUUID());
        reservation.setZoneId(UUID.randomUUID());
        reservation.setParkingSpaceId(UUID.randomUUID());
        reservation.setVehicleTypeId(UUID.randomUUID());
        reservation.setLicensePlate("60H545645");
        reservation.setStatus(CustomerReservationStatus.HELD);
        reservation.setPaidAt(Instant.now());
        reservation.setCheckInDeadline(Instant.now().plusSeconds(3600));
        when(reservations.findById(reservation.getReservationId()))
                .thenReturn(Optional.of(reservation));
        when(qrImages.encodePngDataUrl(anyString())).thenReturn("data:image/png;base64,test");

        var result = useCase.getGuest(reservation.getReservationId(), reservation.getQrToken());

        assertNotNull(result.qrPayload());
        assertEquals("data:image/png;base64,test", result.qrCodeDataUrl());
        assertEquals(reservation.getQrToken(), result.accessToken());
        when(reservations.findByQrTokenForUpdate(reservation.getQrToken()))
                .thenReturn(Optional.of(reservation));
        assertEquals(reservation, useCase.resolveForCheckIn(reservation.getParkingLotId(),
                reservation.getZoneId(), reservation.getVehicleTypeId(),
                reservation.getLicensePlate(), result.qrPayload(), Instant.now()));
    }

    @Test
    void accountReservationQrCannotAuthorizeGuestCancellation() {
        CustomerReservation reservation = pending();
        reservation.setCustomerId(UUID.randomUUID());
        reservation.setQrToken(new ReservationQrService().generateToken());
        when(reservations.findByIdForUpdate(reservation.getReservationId()))
                .thenReturn(Optional.of(reservation));

        assertThrows(NotFoundException.class, () -> useCase.cancelGuest(
                reservation.getReservationId(), reservation.getQrToken()));
    }

    @Test
    void paidReservationFromSimulatedSepayCanBeUsedForCheckIn() {
        verifySimulatedSepayReservation(false);
    }

    @Test
    void lateSimulatedSepayPaymentLeavesReservationInReview() {
        verifySimulatedSepayReservation(true);
    }

    private void verifySimulatedSepayReservation(boolean late) {
        CustomerReservation reservation = pending();
        Instant paidAt = Instant.now().minusSeconds(1);
        reservation.setPaymentHoldExpiresAt(paidAt.plusSeconds(late ? -60 : 300));
        reservation.setParkingLotId(UUID.randomUUID());
        reservation.setZoneId(UUID.randomUUID());
        reservation.setVehicleTypeId(UUID.randomUUID());
        reservation.setLicensePlate("59A123456");
        when(reservations.findByInvoiceIdForUpdate(reservation.getInvoiceId())).thenReturn(Optional.of(reservation));

        PaymentPortOut payments = mock(PaymentPortOut.class);
        InvoicePortOut invoices = mock(InvoicePortOut.class);
        SepayGatewayPortOut provider = mock(SepayGatewayPortOut.class);
        when(provider.transactionPrefix()).thenReturn("QA");
        PaymentCompletionPortIn settled = mock(PaymentCompletionPortIn.class);
        var sepay = new SepayPaymentUseCaseImpl(payments, invoices, provider, mock(SepayQuotaPortOut.class),
                useCase, useCase, settled, mock(PaymentAccessGuard.class),
                mock(ParkingCheckoutCompletionPortIn.class), BigDecimal.valueOf(10_000));

        Invoice invoice = new Invoice();
        invoice.setInvoiceId(reservation.getInvoiceId());
        invoice.setInvoiceNo("QA-RES-001");
        invoice.setPurpose(InvoicePurpose.RESERVATION_PREPAYMENT);
        invoice.setStatus(InvoiceStatus.UNPAID);
        invoice.setAmount(BigDecimal.valueOf(8_000));
        invoice.setDiscountAmount(BigDecimal.ZERO);
        invoice.setFinalAmount(invoice.getAmount());
        invoice.setIssuedAt(paidAt.minusSeconds(600));
        Payment payment = new Payment();
        payment.setPaymentId(UUID.randomUUID());
        new PaymentPolicy().initializePendingSepayPayment(payment, invoice.getInvoiceId(), invoice.getFinalAmount(),
                "QATEST1", paidAt.minusSeconds(600), paidAt.plusSeconds(540));
        var notification = new SepayWebhookCommand(new byte[]{1}, "mock-provider", "1");
        when(provider.verifyWebhook(notification)).thenReturn(new SepayWebhookData(true,
                payment.getTransactionRef(), payment.getAmount(), "QA-001", "Test Bank", "001", "in", paidAt));
        when(payments.findInvoiceIdByTransactionRef(payment.getTransactionRef())).thenReturn(Optional.of(invoice.getInvoiceId()));
        when(payments.findByTransactionRefForUpdate(payment.getTransactionRef())).thenReturn(Optional.of(payment));
        when(invoices.findByIdForUpdate(invoice.getInvoiceId())).thenReturn(Optional.of(invoice));
        when(payments.save(payment)).thenReturn(payment);

        sepay.processWebhook(notification);
        sepay.processWebhook(notification);

        assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
        assertEquals(InvoiceStatus.PAID, invoice.getStatus());
        assertEquals(paidAt, reservation.getPaidAt());
        verify(settled).completePaymentTruth(payment.getPaymentId());
        when(reservations.findHeldByPlateForUpdate(reservation.getParkingLotId(), reservation.getLicensePlate(), paidAt))
                .thenReturn(List.of(reservation));
        if (late) {
            assertEquals(CustomerReservationStatus.PAYMENT_REVIEW, reservation.getStatus());
            assertNull(reservation.getCheckInDeadline());
            assertThrows(ConflictException.class, () -> useCase.resolveForCheckIn(reservation.getParkingLotId(),
                    reservation.getZoneId(), reservation.getVehicleTypeId(), reservation.getLicensePlate(), null, paidAt));
            assertNull(reservation.getParkingSessionId());
            return;
        }

        assertEquals(CustomerReservationStatus.HELD, reservation.getStatus());
        assertEquals(paidAt.plusSeconds(3600), reservation.getCheckInDeadline());
        assertThrows(ConflictException.class, () -> useCase.resolveForCheckIn(reservation.getParkingLotId(),
                UUID.randomUUID(), reservation.getVehicleTypeId(), reservation.getLicensePlate(), null, paidAt));
        assertThrows(ConflictException.class, () -> useCase.resolveForCheckIn(reservation.getParkingLotId(),
                reservation.getZoneId(), UUID.randomUUID(), reservation.getLicensePlate(), null, paidAt));
        assertNull(useCase.resolveForCheckIn(UUID.randomUUID(), reservation.getZoneId(),
                reservation.getVehicleTypeId(), reservation.getLicensePlate(), null, paidAt));
        assertNull(useCase.resolveForCheckIn(reservation.getParkingLotId(), reservation.getZoneId(),
                reservation.getVehicleTypeId(), "59A123457", null, paidAt));
        assertNull(reservation.getParkingSessionId());
        var matched = useCase.resolveForCheckIn(reservation.getParkingLotId(), reservation.getZoneId(),
                reservation.getVehicleTypeId(), reservation.getLicensePlate(), null, paidAt);
        when(reservations.findByIdForUpdate(reservation.getReservationId())).thenReturn(Optional.of(reservation));
        UUID sessionId = UUID.randomUUID();
        useCase.markCheckedIn(matched, sessionId, paidAt);

        assertEquals(CustomerReservationStatus.CHECKED_IN, reservation.getStatus());
        assertEquals(sessionId, reservation.getParkingSessionId());
        assertEquals(paidAt, reservation.getCheckedInAt());
    }

    private CustomerReservation pending() {
        CustomerReservation reservation = new CustomerReservation();
        reservation.setReservationId(UUID.randomUUID());
        reservation.setInvoiceId(UUID.randomUUID());
        reservation.setStatus(CustomerReservationStatus.PENDING_PAYMENT);
        reservation.setPaymentHoldExpiresAt(Instant.now().plusSeconds(300));
        return reservation;
    }
}
