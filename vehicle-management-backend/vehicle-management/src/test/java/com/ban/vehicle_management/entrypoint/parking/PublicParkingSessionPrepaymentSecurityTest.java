package com.ban.vehicle_management.entrypoint.parking;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.handler;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ban.vehicle_management.application.iam.account.port.in.AccountDeletionPortIn;
import com.ban.vehicle_management.application.iam.account.port.out.AccountDeletionPortOut;
import com.ban.vehicle_management.application.billing.payment.port.in.SepayPaymentPortIn;
import com.ban.vehicle_management.application.parking.parkingsessionprepayment.mapper.ParkingSessionPrepaymentApiMapper;
import com.ban.vehicle_management.application.parking.parkingsessionprepayment.model.ParkingSessionPrepaymentCheckout;
import com.ban.vehicle_management.application.parking.parkingsessionprepayment.model.ParkingSessionPrepaymentView;
import com.ban.vehicle_management.application.billing.payment.model.result.SepayPaymentResult;
import com.ban.vehicle_management.application.parking.parkingsessionprepayment.port.in.ParkingSessionPrepaymentPortIn;
import com.ban.vehicle_management.application.parking.parkingsessionprepayment.usecase.GuestParkingSessionPrepaymentCheckoutUseCase;
import com.ban.vehicle_management.entrypoint.controller.parking.PublicParkingSessionPrepaymentController;
import com.ban.vehicle_management.entrypoint.policy.EndpointOutcomePolicy;
import com.ban.vehicle_management.infrastructure.security.config.SecurityConfig;
import com.ban.vehicle_management.infrastructure.security.config.SecurityTimeProperties;
import com.ban.vehicle_management.infrastructure.security.filter.AccountDeletionLifecycleFilter;
import com.ban.vehicle_management.infrastructure.security.jwt.JwtAuthenticationConverter;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;
import org.mapstruct.factory.Mappers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost/jwks")
@ContextConfiguration(classes = {
        PublicParkingSessionPrepaymentController.class,
        EndpointOutcomePolicy.class,
        SecurityConfig.class,
        SecurityTimeProperties.class,
        AccountDeletionLifecycleFilter.class,
        PublicParkingSessionPrepaymentSecurityTest.WebSecurityTestConfiguration.class
})
class PublicParkingSessionPrepaymentSecurityTest {

    private static final String BASE_PATH = "/api/public/parking/prepayments";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ParkingSessionPrepaymentPortIn prepayments;
    @MockitoBean
    private GuestParkingSessionPrepaymentCheckoutUseCase checkout;
    @MockitoBean
    private ParkingSessionPrepaymentApiMapper mapper;
    @MockitoBean
    private SepayPaymentPortIn sepay;
    @MockitoBean
    private JwtAuthenticationConverter jwtAuthenticationConverter;
    @MockitoBean
    private AccountDeletionPortIn accountDeletion;
    @MockitoBean
    private AccountDeletionPortOut accountDeletionPersistence;
    @MockitoBean
    private ObjectMapper objectMapper;

    @ParameterizedTest
    @CsvSource({
            "'/lookup', lookup",
            "'', create",
            "'/00000000-0000-0000-0000-000000000001/status', status",
            "'/00000000-0000-0000-0000-000000000001/qr', downloadQr"
    })
    void shouldValidateGuestRequestsWithoutAuthentication(String pathSuffix, String methodName) throws Exception {
        mockMvc.perform(post(BASE_PATH + pathSuffix)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(handler().handlerType(PublicParkingSessionPrepaymentController.class))
                .andExpect(handler().methodName(methodName));
    }

    @Test
    void shouldReturnDownloadablePngDataAfterGuestCredentialsAreChecked() throws Exception {
        UUID id = UUID.randomUUID();
        when(sepay.downloadParkingSessionPrepaymentQr(id, "60A99999", "V018"))
                .thenReturn(new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47});

        mockMvc.perform(post(BASE_PATH + "/" + id + "/qr")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"licensePlate":"60A99999","cardNumber":"V018"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("iVBORw=="));
    }

    @Test
    void shouldRequireAuthenticationOutsideTheAllowedPrepaymentRoutes() throws Exception {
        mockMvc.perform(get(BASE_PATH + "/lookup"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(BASE_PATH + "/other"))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({"0, 200", "5000, 201"})
    void returnsCoveredQuoteOrCreatedPaymentWithTheCorrectHttpStatus(String amount, int httpStatus) throws Exception {
        BigDecimal due = new BigDecimal(amount);
        Instant now = Instant.now();
        UUID prepaymentId = due.signum() == 0 ? null : UUID.randomUUID();
        var quote = new ParkingSessionPrepaymentView(prepaymentId, null, UUID.randomUUID(),
                "60A99999", "V018", "Bãi xe kiểm thử", now, now.plusSeconds(1800),
                new BigDecimal("8000").add(due), new BigDecimal("8000"), due, null, null, null);
        var payment = due.signum() == 0 ? null : new SepayPaymentResult(UUID.randomUUID(), null,
                "CPR12345678", "https://example.test/qr", "VCB", "123", "TEST", now.plusSeconds(600));
        var result = new ParkingSessionPrepaymentCheckout(quote, payment);
        when(checkout.create("60A99999", "V018", 30, true)).thenReturn(result);
        when(mapper.toResponse(result)).thenReturn(
                Mappers.getMapper(ParkingSessionPrepaymentApiMapper.class).toResponse(result));

        var response = mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"licensePlate":"60A99999","cardNumber":"V018","estimatedMinutes":30,"policyAccepted":true}
                                """))
                .andExpect(status().is(httpStatus))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.prepayment.amount").value(due.intValue()))
                .andExpect(jsonPath("$.data.prepayment.paidBeforeAmount").value(8000))
                .andExpect(jsonPath("$.data.prepayment.projectedGrossAmount").value(8000 + due.intValue()));
        if (due.signum() == 0) {
            response.andExpect(jsonPath("$.message").value(
                            "Phí gửi xe dự kiến đã được thanh toán đầy đủ. Không cần thanh toán thêm."))
                    .andExpect(jsonPath("$.data.payment").doesNotExist())
                    .andExpect(jsonPath("$.data.prepayment.prepaymentId").doesNotExist());
        } else {
            response.andExpect(jsonPath("$.message").value("Parking prepayment awaiting bank transfer"))
                    .andExpect(jsonPath("$.data.payment.transactionRef").value("CPR12345678"));
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class WebSecurityTestConfiguration {
    }
}
