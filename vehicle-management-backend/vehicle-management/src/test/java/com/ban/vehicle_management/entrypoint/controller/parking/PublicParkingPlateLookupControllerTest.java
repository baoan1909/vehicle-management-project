package com.ban.vehicle_management.entrypoint.controller.parking;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ban.vehicle_management.application.parking.customerreservation.mapper.CustomerReservationApiMapper;
import com.ban.vehicle_management.application.parking.customerreservation.model.ParkingPlateLookupResult;
import com.ban.vehicle_management.application.parking.customerreservation.port.in.ParkingPlateLookupPortIn;
import com.ban.vehicle_management.entrypoint.dto.parking.customerreservation.response.ParkingPlateLookupResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class PublicParkingPlateLookupControllerTest {
    private static final String PATH = "/api/public/parking/reservations/lookup";
    @Mock private ParkingPlateLookupPortIn plateLookup;
    @Mock private CustomerReservationApiMapper mapper;
    @InjectMocks private PublicCustomerReservationController controller;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void rejectsMissingParkingLot() throws Exception {
        mvc.perform(get(PATH).param("licensePlate", "60A99999")).andExpect(status().isBadRequest());
        verifyNoInteractions(plateLookup);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not-a-uuid"})
    void rejectsInvalidParkingLot(String parkingLotId) throws Exception {
        mvc.perform(get(PATH).param("parkingLotId", parkingLotId).param("licensePlate", "60A99999"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(plateLookup);
    }

    @Test
    void passesSelectedLotAndPlateToLookupAndPreventsCaching() throws Exception {
        UUID lotId = UUID.randomUUID();
        var result = new ParkingPlateLookupResult(List.of(), List.of());
        when(plateLookup.lookup(lotId, "60A99999")).thenReturn(result);
        when(mapper.toResponse(result)).thenReturn(new ParkingPlateLookupResponse(List.of(), List.of()));

        mvc.perform(get(PATH).param("parkingLotId", lotId.toString()).param("licensePlate", "60A99999"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.data.sessions").isEmpty())
                .andExpect(jsonPath("$.data.reservations").isEmpty());
        verify(plateLookup).lookup(lotId, "60A99999");
    }
}
