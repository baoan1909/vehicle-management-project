package com.ban.vehicle_management.application.parking.parkingsession.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.billing.invoice.port.out.InvoicePortOut;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.parking.customerreservation.port.out.CustomerReservationPortOut;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.parking.customerreservation.model.CustomerReservation;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.shared.enumeration.billing.InvoicePurpose;
import com.ban.vehicle_management.shared.enumeration.billing.InvoiceStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ParkingSessionChargeServiceTest {
    @Mock private PriceRulePortOut priceRules;
    @Mock private CustomerReservationPortOut reservations;
    @Mock private InvoicePortOut invoices;

    @InjectMocks private ParkingSessionChargeService service;
    private ZoneId originalZone;

    @BeforeEach
    void configureBusinessTimeZone() {
        originalZone = DateTimeUtils.getAppZone();
        DateTimeUtils.configureAppZone(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    @AfterEach
    void restoreBusinessTimeZone() {
        DateTimeUtils.configureAppZone(originalZone);
    }

    @Test
    void subtractsReservationAndSuccessfulSessionPrepaymentsOnce() {
        UUID sessionId = UUID.randomUUID();
        ParkingSession session = new ParkingSession();
        session.setParkingSessionId(sessionId);

        CustomerReservation reservation = new CustomerReservation();
        reservation.setParkingSessionId(sessionId);
        reservation.setPaidAt(Instant.parse("2026-11-20T01:00:00Z"));
        reservation.setPrepaidAmount(new BigDecimal("30000"));
        reservation.setDayPrice(new BigDecimal("30000"));
        reservation.setNightPrice(new BigDecimal("50000"));
        reservation.setDayStart(LocalTime.of(6, 0));
        reservation.setDayEnd(LocalTime.of(18, 0));

        when(reservations.findBySessionId(sessionId)).thenReturn(Optional.of(reservation));
        when(invoices.sumFinalAmountByParkingSessionIdAndPurposeAndStatus(
                sessionId, InvoicePurpose.PARKING_SESSION_PREPAYMENT, InvoiceStatus.PAID))
                .thenReturn(new BigDecimal("10000"));

        Instant projectedCheckOut = Instant.parse("2026-11-20T04:00:00Z");

        assertEquals(new BigDecimal("30000"), service.grossAmount(session, projectedCheckOut));
        assertEquals(new BigDecimal("40000"), service.successfulPrepaidAmount(session));
        assertEquals(BigDecimal.ZERO, service.amountDue(session, projectedCheckOut));
    }

    @Test
    void chargesWalkInNightRateOnTheLocalCheckoutDateWhenNoPrepaymentExists() {
        ParkingSession session = walkInSession();
        Instant checkout = Instant.parse("2026-11-20T18:00:00Z");
        LocalDate checkoutDate = LocalDate.of(2026, 11, 21);
        PriceRule day = priceRule("30000", LocalTime.of(6, 0), LocalTime.of(18, 0));
        PriceRule night = priceRule("50000", LocalTime.of(18, 0), LocalTime.of(6, 0));
        when(priceRules.findActiveVisitorRuleByTime(
                session.getParkingLotId(), session.getVehicleTypeId(), checkoutDate, LocalTime.NOON))
                .thenReturn(Optional.of(day));
        when(priceRules.findActiveVisitorRuleByTime(
                session.getParkingLotId(), session.getVehicleTypeId(), checkoutDate, LocalTime.MIDNIGHT))
                .thenReturn(Optional.of(night));

        assertEquals(new BigDecimal("50000"), service.amountDue(session, checkout));
    }

    @Test
    void rejectsWalkInCheckoutWhenNightRateIsMissing() {
        ParkingSession session = walkInSession();
        Instant checkout = Instant.parse("2026-11-20T18:00:00Z");
        when(priceRules.findActiveVisitorRuleByTime(
                session.getParkingLotId(), session.getVehicleTypeId(), LocalDate.of(2026, 11, 21), LocalTime.NOON))
                .thenReturn(Optional.of(priceRule("30000", LocalTime.of(6, 0), LocalTime.of(18, 0))));
        when(priceRules.findActiveVisitorRuleByTime(
                session.getParkingLotId(), session.getVehicleTypeId(), LocalDate.of(2026, 11, 21), LocalTime.MIDNIGHT))
                .thenReturn(Optional.empty());

        NotFoundException error = assertThrows(NotFoundException.class, () -> service.amountDue(session, checkout));

        assertEquals("Active night parking price rule not found", error.getMessage());
        verifyNoInteractions(invoices);
    }

    @Test
    void rejectsReservationPricingWithoutAPaymentTimestamp() {
        ParkingSession session = walkInSession();
        when(reservations.findBySessionId(session.getParkingSessionId()))
                .thenReturn(Optional.of(new CustomerReservation()));

        assertThrows(ConflictException.class, () -> service.amountDue(session, Instant.parse("2026-11-20T18:00:00Z")));
        verifyNoInteractions(priceRules, invoices);
    }

    private ParkingSession walkInSession() {
        ParkingSession session = new ParkingSession();
        session.setParkingSessionId(UUID.randomUUID());
        session.setParkingLotId(UUID.randomUUID());
        session.setVehicleTypeId(UUID.randomUUID());
        session.setCheckInTime(Instant.parse("2026-11-20T11:00:00Z"));
        return session;
    }

    private PriceRule priceRule(String amount, LocalTime start, LocalTime end) {
        PriceRule rule = new PriceRule();
        rule.setBasePrice(new BigDecimal(amount));
        rule.setTimeFrom(start);
        rule.setTimeTo(end);
        return rule;
    }
}
