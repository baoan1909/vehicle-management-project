package com.ban.vehicle_management.entrypoint.controller.parking;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ban.vehicle_management.application.parking.parkingsession.mapper.ParkingSessionApiMapper;
import com.ban.vehicle_management.application.parking.parkingsession.port.in.ParkingSessionPortIn;
import com.ban.vehicle_management.application.parking.checkinspacehold.mapper.CheckInSpaceHoldApiMapper;
import com.ban.vehicle_management.application.parking.checkinspacehold.port.in.CheckInSpaceHoldPortIn;
import com.ban.vehicle_management.application.parking.customerreservation.port.in.CustomerReservationPortIn;
import com.ban.vehicle_management.entrypoint.converter.ParkingSessionRequestConverter;
import com.ban.vehicle_management.shared.advice.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class ParkingRequestValidationTest {
    @Mock private ParkingSessionPortIn sessions;
    @Mock private ParkingSessionApiMapper sessionMapper;
    @Mock private CheckInSpaceHoldPortIn holds;
    @Mock private CheckInSpaceHoldApiMapper holdMapper;
    @Mock private CustomerReservationPortIn reservations;
    @InjectMocks private PublicCustomerReservationController publicReservations;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ParkingSessionController sessionController = new ParkingSessionController(
                sessions, sessionMapper, new ParkingSessionRequestConverter(new ObjectMapper()), holds, holdMapper);
        mvc = MockMvcBuilders.standaloneSetup(sessionController, publicReservations)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void missingGuestAccessHeaderShouldReturnBadRequestBeforeReadingReservation() throws Exception {
        mvc.perform(get("/api/public/parking/reservations/{id}", UUID.randomUUID()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.status").value(400));
        verifyNoInteractions(reservations);
    }

    @ParameterizedTest
    @CsvSource({"check-in,images", "check-in,request", "check-out,images", "check-out,request"})
    void missingMultipartPartsShouldReturnBadRequestWithoutChangingSession(String operation, String missing) throws Exception {
        var request = multipart("/api/parking/parking-sessions/" + operation);
        if (!missing.equals("request")) {
            request.file(new MockMultipartFile("request", "", "application/json", "{}".getBytes()));
        }
        if (!missing.equals("images")) {
            for (String part : new String[] {"licensePlateImage", "vehicleImage", "personImage"}) {
                request.file(new MockMultipartFile(part, "qa.png", "image/png", new byte[] {1, 2, 3}));
            }
        }
        mvc.perform(request).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.status").value(400));
        verifyNoInteractions(sessions, sessionMapper, holds);
    }

    @Test
    void malformedJsonPartShouldRemainBadRequest() throws Exception {
        var request = multipart("/api/parking/parking-sessions/check-in")
                .file(new MockMultipartFile("request", "", "application/json", "{".getBytes()));
        for (String part : new String[] {"licensePlateImage", "vehicleImage", "personImage"}) {
            request.file(new MockMultipartFile(part, "qa.png", "image/png", new byte[] {1}));
        }
        mvc.perform(request).andExpect(status().isBadRequest());
        verifyNoInteractions(sessions);
    }

    @Test
    void unsupportedMediaTypeShouldRemain415() throws Exception {
        mvc.perform(post("/api/parking/parking-sessions/check-in")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
        verifyNoInteractions(sessions);
    }
}
