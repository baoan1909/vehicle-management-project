package com.ban.vehicle_management.application.parking.parkingsessionprepayment.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.billing.payment.model.result.SepayPaymentResult;
import com.ban.vehicle_management.application.billing.payment.port.in.SepayPaymentPortIn;
import com.ban.vehicle_management.application.parking.parkingsessionprepayment.mapper.ParkingSessionPrepaymentTransferMapper;
import com.ban.vehicle_management.application.parking.parkingsessionprepayment.model.ParkingSessionPrepaymentView;
import com.ban.vehicle_management.application.parking.parkingsessionprepayment.port.in.ParkingSessionPrepaymentPortIn;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GuestParkingSessionPrepaymentCheckoutUseCaseTest {
    @Mock private ParkingSessionPrepaymentPortIn prepayments;
    @Mock private SepayPaymentPortIn sepay;
    private GuestParkingSessionPrepaymentCheckoutUseCase checkout;

    @BeforeEach
    void setUp() {
        checkout = new GuestParkingSessionPrepaymentCheckoutUseCase(prepayments, sepay,
                Mappers.getMapper(ParkingSessionPrepaymentTransferMapper.class));
    }

    @Test
    void doesNotContactSepayWhenTheFeeIsCovered() {
        var quote = quote(BigDecimal.ZERO, null);
        when(prepayments.create("59V254411", "V018", 30, true)).thenReturn(quote);

        var result = checkout.create("59V254411", "V018", 30, true);

        assertEquals(quote, result.prepayment());
        assertNull(result.payment());
        verifyNoInteractions(sepay);
    }

    @Test
    void createsSepayPaymentOnlyForTheAdditionalAmount() {
        UUID prepaymentId = UUID.randomUUID();
        var quote = quote(new BigDecimal("5000"), prepaymentId);
        var payment = new SepayPaymentResult(UUID.randomUUID(), quote.invoiceId(), "CPR12345678",
                "https://example.test/qr", "VCB", "123", "TEST", Instant.now().plusSeconds(600));
        when(prepayments.create("59V254411", "V018", 30, true)).thenReturn(quote);
        when(sepay.createParkingSessionPrepaymentPayment(prepaymentId, "59V254411", "V018"))
                .thenReturn(payment);

        var result = checkout.create("59V254411", "V018", 30, true);

        assertEquals(quote, result.prepayment());
        assertEquals(payment, result.payment());
    }

    private ParkingSessionPrepaymentView quote(BigDecimal amount, UUID prepaymentId) {
        return new ParkingSessionPrepaymentView(prepaymentId, null, UUID.randomUUID(),
                "59V254411", "V018", "Bãi xe kiểm thử", Instant.now(), Instant.now().plusSeconds(1800),
                new BigDecimal("8000").add(amount), new BigDecimal("8000"), amount,
                null, null, null);
    }
}
