package com.ban.vehicle_management.entrypoint.controller.operations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.operations.shift.mapper.ShiftApiMapper;
import com.ban.vehicle_management.application.operations.shift.port.in.ShiftPortIn;
import com.ban.vehicle_management.application.operations.shiftassignment.port.in.WeeklyAutoAssignmentPortIn;
import com.ban.vehicle_management.entrypoint.dto.operations.shift.request.GenerateWorkScheduleRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ShiftControllerTest {

    @Test
    void autoAssignRouteUsesWeeklyPlanner() {
        ShiftPortIn shiftUseCase = mock(ShiftPortIn.class);
        WeeklyAutoAssignmentPortIn planner = mock(WeeklyAutoAssignmentPortIn.class);
        ShiftController controller = new ShiftController(shiftUseCase, mock(ShiftApiMapper.class), planner);
        UUID lotId = UUID.randomUUID();
        LocalDate monday = LocalDate.of(2026, 12, 7);
        var request = new GenerateWorkScheduleRequest(lotId, monday);
        var result = new WeeklyAutoAssignmentPortIn.Result(2, 1, 1, 0, 1, 2, List.of(), List.of());
        when(planner.assignWeek(lotId, monday)).thenReturn(result);

        var response = controller.autoAssignWeek(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(planner).assignWeek(lotId, monday);
    }

    @Test
    void legacyGenerateWeekRouteUsesFlexibleDraftGeneration() {
        ShiftPortIn useCase = mock(ShiftPortIn.class);
        ShiftApiMapper mapper = mock(ShiftApiMapper.class);
        ShiftController controller = new ShiftController(useCase, mapper, mock(WeeklyAutoAssignmentPortIn.class));
        UUID lotId = UUID.randomUUID();
        LocalDate monday = LocalDate.of(2026, 12, 7);
        when(useCase.generateDraftWeek(lotId, monday)).thenReturn(List.of());

        var response = controller.generateWeek(new GenerateWorkScheduleRequest(lotId, monday));

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        verify(useCase).generateDraftWeek(lotId, monday);
        verify(useCase, never()).generateWeek(lotId, monday);
    }
}
