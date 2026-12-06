package com.ban.vehicle_management.application.operations.shiftassignment.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.operations.employeerosterrule.port.out.EmployeeRosterRulePortOut;
import com.ban.vehicle_management.application.operations.shift.port.out.ShiftPortOut;
import com.ban.vehicle_management.application.operations.shiftassignment.port.out.ShiftAssignmentPortOut;
import com.ban.vehicle_management.application.parking.gate.port.out.GatePortOut;
import com.ban.vehicle_management.application.parking.lane.port.out.LanePortOut;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.application.people.employee.authorization.EmployeeOrganizationAccessGuard;
import com.ban.vehicle_management.application.people.employee.port.out.EmployeePortOut;
import com.ban.vehicle_management.domain.operations.employeerosterrule.model.EmployeeRosterRule;
import com.ban.vehicle_management.domain.operations.shift.model.Shift;
import com.ban.vehicle_management.domain.operations.shiftassignment.model.ShiftAssignment;
import com.ban.vehicle_management.domain.parking.gate.model.Gate;
import com.ban.vehicle_management.domain.parking.lane.model.Lane;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.people.employee.model.Employee;
import com.ban.vehicle_management.shared.enumeration.operations.RosterRuleStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftAssignmentStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import com.ban.vehicle_management.shared.enumeration.parking.GateStatus;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
import com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WeeklyAutoAssignmentUseCaseImplTest {

    @Mock CurrentAccountPortIn currentAccountPortIn;
    @Mock OrganizationAccessGuard organizationAccessGuard;
    @Mock ParkingLotPortOut parkingLotPortOut;
    @Mock ShiftPortOut shiftPortOut;
    @Mock ShiftAssignmentPortOut assignmentPortOut;
    @Mock EmployeeRosterRulePortOut rosterRulePortOut;
    @Mock EmployeePortOut employeePortOut;
    @Mock EmployeeOrganizationAccessGuard employeeAccessGuard;
    @Mock ZonePortOut zonePortOut;
    @Mock GatePortOut gatePortOut;
    @Mock LanePortOut lanePortOut;

    @InjectMocks WeeklyAutoAssignmentUseCaseImpl useCase;

    @Test
    void fillsScarceDayFirstAndDoesNotDuplicateOnRerun() {
        UUID lotId = UUID.randomUUID();
        UUID gateId = UUID.randomUUID();
        UUID zoneId = UUID.randomUUID();
        UUID mondayOnly = UUID.randomUUID();
        UUID flexible = UUID.randomUUID();
        LocalDate monday = LocalDate.now().plusWeeks(2)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Shift first = shift(monday, lotId);
        Shift second = shift(monday.plusDays(1), lotId);
        ParkingLot lot = new ParkingLot();
        lot.setParkingLotId(lotId);
        lot.setStatus(ParkingLotStatus.ACTIVE);
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(lot));
        when(shiftPortOut.findByParkingLotAndDateRangeForUpdate(lotId, monday, monday.plusDays(6)))
                .thenReturn(List.of(first, second));
        Zone zone = new Zone();
        zone.setZoneId(zoneId);
        Gate gate = new Gate();
        gate.setGateId(gateId);
        when(zonePortOut.findAll(eq(lotId), isNull(), eq(ZoneStatus.ACTIVE), isNull())).thenReturn(List.of(zone));
        when(gatePortOut.findAll(eq(zoneId), eq(GateStatus.ACTIVE), isNull())).thenReturn(List.of(gate));
        when(lanePortOut.findAll(eq(gateId), isNull(), eq(LaneStatus.ACTIVE), isNull()))
                .thenReturn(List.of(new Lane(), new Lane()));
        when(rosterRulePortOut.findActiveByParkingLotId(lotId))
                .thenReturn(List.of(rule(lotId, mondayOnly, monday, DayOfWeek.TUESDAY),
                        rule(lotId, flexible, monday, DayOfWeek.SUNDAY)));
        Employee employee = new Employee();
        employee.setStatus(EmployeeStatus.ACTIVE);
        when(employeePortOut.findById(any(UUID.class))).thenReturn(Optional.of(employee));
        when(employeePortOut.hasAccountRole(any(UUID.class), eq("EMPLOYEE"))).thenReturn(true);
        when(employeePortOut.findEmployeeIdsLinkedToParkingLot(lotId))
                .thenReturn(Set.of(mondayOnly, flexible));
        when(employeeAccessGuard.requireAssignmentCovering(any(), eq(lotId), any(), any()))
                .thenReturn(UUID.randomUUID());

        var firstResult = useCase.assignWeek(lotId, monday);
        assertEquals(2, firstResult.totalSlots());
        assertEquals(2, firstResult.filledSlots());
        assertEquals(2, firstResult.assignedNow());
        ArgumentCaptor<List<ShiftAssignment>> captor = ArgumentCaptor.forClass(List.class);
        org.mockito.Mockito.verify(assignmentPortOut).saveAll(captor.capture());
        List<ShiftAssignment> saved = captor.getValue();
        assertTrue(saved.stream().anyMatch(item -> item.getShiftId().equals(first.getShiftId())
                && item.getEmployeeId().equals(mondayOnly)));
        assertTrue(saved.stream().anyMatch(item -> item.getShiftId().equals(second.getShiftId())
                && item.getEmployeeId().equals(flexible)));

        List<ShiftAssignment> persisted = new ArrayList<>(saved);
        when(assignmentPortOut.findNotRemovedByShiftIds(any())).thenAnswer(invocation ->
                persisted.stream().filter(item -> item.getStatus() != ShiftAssignmentStatus.REMOVED).toList());
        when(assignmentPortOut.findNotRemovedEmployeeSchedule(any(), any(), any())).thenAnswer(invocation ->
                persisted.stream().filter(item -> item.getStatus() != ShiftAssignmentStatus.REMOVED)
                        .filter(item -> item.getEmployeeId().equals(invocation.getArgument(0))).toList());
        var rerun = useCase.assignWeek(lotId, monday);
        assertEquals(0, rerun.assignedNow());
        assertEquals(2, rerun.filledSlots());

        ShiftAssignment oldGateAssignment = new ShiftAssignment();
        oldGateAssignment.setShiftAssignmentId(UUID.randomUUID());
        oldGateAssignment.setShiftId(first.getShiftId());
        oldGateAssignment.setEmployeeId(mondayOnly);
        oldGateAssignment.setGateId(UUID.randomUUID());
        oldGateAssignment.setStatus(ShiftAssignmentStatus.DRAFT);
        persisted.removeIf(item -> item.getShiftId().equals(first.getShiftId()));
        persisted.add(oldGateAssignment);
        var afterMaintenance = useCase.assignWeek(lotId, monday);
        assertEquals(1, afterMaintenance.removedInactiveGateAssignments());
        assertEquals(ShiftAssignmentStatus.REMOVED, oldGateAssignment.getStatus());
        assertEquals(1, afterMaintenance.assignedNow());
        assertEquals(2, afterMaintenance.filledSlots());
    }

    private Shift shift(LocalDate date, UUID lotId) {
        Shift shift = new Shift();
        shift.setShiftId(UUID.randomUUID());
        shift.setParkingLotId(lotId);
        shift.setShiftDate(date);
        shift.setStartTime(date.atTime(8, 0).toInstant(ZoneOffset.UTC));
        shift.setEndTime(date.atTime(16, 0).toInstant(ZoneOffset.UTC));
        shift.setStatus(ShiftStatus.DRAFT);
        return shift;
    }

    private EmployeeRosterRule rule(UUID lotId, UUID employeeId, LocalDate from, DayOfWeek dayOff) {
        EmployeeRosterRule rule = new EmployeeRosterRule();
        rule.setParkingLotId(lotId);
        rule.setEmployeeId(employeeId);
        rule.setEffectiveFrom(from);
        rule.setWeeklyDayOff(dayOff);
        rule.setMaxMinutesPerWeek(4320);
        rule.setMaxMinutesPer24Hours(960);
        rule.setStatus(RosterRuleStatus.ACTIVE);
        return rule;
    }
}
