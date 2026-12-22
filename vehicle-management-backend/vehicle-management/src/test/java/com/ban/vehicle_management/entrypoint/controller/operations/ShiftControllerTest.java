package com.ban.vehicle_management.entrypoint.controller.operations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.operations.shift.mapper.ShiftApiMapper;
import com.ban.vehicle_management.application.operations.shift.port.in.ShiftPortIn;
import com.ban.vehicle_management.entrypoint.dto.operations.shift.request.GenerateWorkScheduleRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ShiftControllerTest {

    @Test
    void legacyGenerateWeekRouteUsesFlexibleDraftGeneration() {
        ShiftPortIn useCase = mock(ShiftPortIn.class);
        ShiftApiMapper mapper = mock(ShiftApiMapper.class);
        ShiftController controller = new ShiftController(useCase, mapper);
        UUID lotId = UUID.randomUUID();
        LocalDate monday = LocalDate.of(2026, 12, 7);
        when(useCase.generateDraftWeek(lotId, monday)).thenReturn(List.of());

        var response = controller.generateWeek(new GenerateWorkScheduleRequest(lotId, monday));

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        verify(useCase).generateDraftWeek(lotId, monday);
        verify(useCase, never()).generateWeek(lotId, monday);
    }
}
