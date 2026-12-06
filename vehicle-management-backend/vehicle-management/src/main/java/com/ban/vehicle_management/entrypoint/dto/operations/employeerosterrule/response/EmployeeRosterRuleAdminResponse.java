package com.ban.vehicle_management.entrypoint.dto.operations.employeerosterrule.response;

import com.ban.vehicle_management.shared.enumeration.operations.AssignmentMode;
import com.ban.vehicle_management.shared.enumeration.operations.RosterRuleStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftType;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class EmployeeRosterRuleAdminResponse {

    private UUID rosterRuleId;
    private UUID parkingLotId;
    private UUID employeeId;
    private ShiftType preferredShiftType;
    private UUID preferredGateId;
    private DayOfWeek weeklyDayOff;
    private Integer maxMinutesPerWeek;
    private Integer maxMinutesPer24Hours;
    private AssignmentMode assignmentMode;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private RosterRuleStatus status;
    private java.time.Instant createdAt;
    private UUID createdBy;
    private java.time.Instant updatedAt;
    private UUID updatedBy;
}
