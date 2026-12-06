package com.ban.vehicle_management.application.operations.shiftassignment.port.in;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface WeeklyAutoAssignmentPortIn {

    Result assignWeek(UUID parkingLotId, LocalDate weekStartDate);

    record Shortage(UUID shiftId, LocalDate date, UUID gateId, int missing) {}

    record Result(int totalSlots, int filledSlots, int assignedNow,
                  int removedInactiveGateAssignments,
                  int availableCandidates, int requiredPerShift,
                  List<Shortage> shortages, List<String> warnings) {}
}
