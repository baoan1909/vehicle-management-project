package com.ban.vehicle_management.application.operations.shiftassignment.usecase;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.operations.employeerosterrule.port.out.EmployeeRosterRulePortOut;
import com.ban.vehicle_management.application.operations.shift.port.out.ShiftPortOut;
import com.ban.vehicle_management.application.operations.shiftassignment.port.in.WeeklyAutoAssignmentPortIn;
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
import com.ban.vehicle_management.domain.operations.shiftassignment.policy.ShiftScheduleEligibilityPolicy;
import com.ban.vehicle_management.domain.parking.gate.model.Gate;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.people.employee.model.Employee;
import com.ban.vehicle_management.shared.enumeration.operations.RosterRuleStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftAssignmentStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftStatus;
import com.ban.vehicle_management.shared.enumeration.parking.GateStatus;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WeeklyAutoAssignmentUseCaseImpl implements WeeklyAutoAssignmentPortIn {

    private static final int BEAM_WIDTH = 128;
    private final CurrentAccountPortIn currentAccountPortIn;
    private final OrganizationAccessGuard organizationAccessGuard;
    private final ParkingLotPortOut parkingLotPortOut;
    private final ShiftPortOut shiftPortOut;
    private final ShiftAssignmentPortOut assignmentPortOut;
    private final EmployeeRosterRulePortOut rosterRulePortOut;
    private final EmployeePortOut employeePortOut;
    private final EmployeeOrganizationAccessGuard employeeAccessGuard;
    private final ZonePortOut zonePortOut;
    private final GatePortOut gatePortOut;
    private final LanePortOut lanePortOut;
    private final ShiftScheduleEligibilityPolicy eligibility = new ShiftScheduleEligibilityPolicy();

    public WeeklyAutoAssignmentUseCaseImpl(
            CurrentAccountPortIn currentAccountPortIn,
            OrganizationAccessGuard organizationAccessGuard,
            ParkingLotPortOut parkingLotPortOut,
            ShiftPortOut shiftPortOut,
            ShiftAssignmentPortOut assignmentPortOut,
            EmployeeRosterRulePortOut rosterRulePortOut,
            EmployeePortOut employeePortOut,
            EmployeeOrganizationAccessGuard employeeAccessGuard,
            ZonePortOut zonePortOut,
            GatePortOut gatePortOut,
            LanePortOut lanePortOut) {
        this.currentAccountPortIn = currentAccountPortIn;
        this.organizationAccessGuard = organizationAccessGuard;
        this.parkingLotPortOut = parkingLotPortOut;
        this.shiftPortOut = shiftPortOut;
        this.assignmentPortOut = assignmentPortOut;
        this.rosterRulePortOut = rosterRulePortOut;
        this.employeePortOut = employeePortOut;
        this.employeeAccessGuard = employeeAccessGuard;
        this.zonePortOut = zonePortOut;
        this.gatePortOut = gatePortOut;
        this.lanePortOut = lanePortOut;
    }

    @Override
    @Transactional
    public Result assignWeek(UUID parkingLotId, LocalDate weekStartDate) {
        currentAccountPortIn.requirePermission("SHIFT_ASSIGNMENT_CREATE_ALL");
        if (parkingLotId == null || weekStartDate == null || weekStartDate.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new BadRequestException("parkingLotId and a Monday weekStartDate are required");
        }
        ParkingLot lot = parkingLotPortOut.findById(parkingLotId)
                .orElseThrow(() -> new NotFoundException("Parking lot not found"));
        organizationAccessGuard.ensureCanOperateParkingLot(lot);
        if (lot.getStatus() == ParkingLotStatus.CLOSED) {
            throw new ConflictException("Cannot assign shifts for a closed parking lot");
        }
        LocalDate weekEnd = weekStartDate.plusDays(6);
        List<Shift> shifts = shiftPortOut.findByParkingLotAndDateRangeForUpdate(
                parkingLotId, weekStartDate, weekEnd).stream()
                .filter(shift -> shift.getStatus() == ShiftStatus.DRAFT)
                .filter(shift -> shift.getStartTime().isAfter(Instant.now()))
                .sorted(Comparator.comparing(Shift::getStartTime).thenComparing(Shift::getShiftId))
                .toList();
        if (shifts.isEmpty()) {
            return new Result(0, 0, 0, 0, 0, 0, List.of(), List.of());
        }
        Map<UUID, Integer> gateDemand = gateDemand(parkingLotId);
        if (gateDemand.isEmpty()) {
            throw new ConflictException("Parking lot has no active lanes to staff");
        }
        List<ShiftAssignment> existing = new ArrayList<>(assignmentPortOut.findNotRemovedByShiftIds(
                shifts.stream().map(Shift::getShiftId).toList()));
        List<ShiftAssignment> inactiveGateAssignments = existing.stream()
                .filter(assignment -> !gateDemand.containsKey(assignment.getGateId()))
                .toList();
        Set<UUID> inactiveAssignmentIds = new HashSet<>();
        for (ShiftAssignment assignment : inactiveGateAssignments) {
            assignment.setStatus(ShiftAssignmentStatus.REMOVED);
            inactiveAssignmentIds.add(assignment.getShiftAssignmentId());
        }
        if (!inactiveGateAssignments.isEmpty()) {
            assignmentPortOut.saveAll(inactiveGateAssignments);
            existing.removeAll(inactiveGateAssignments);
        }
        Map<UUID, List<ShiftAssignment>> existingByShift = new HashMap<>();
        for (ShiftAssignment assignment : existing) {
            existingByShift.computeIfAbsent(assignment.getShiftId(), ignored -> new ArrayList<>()).add(assignment);
        }
        List<EmployeeRosterRule> rules = rosterRulePortOut.findActiveByParkingLotId(parkingLotId).stream()
                .filter(rule -> rule.getStatus() == RosterRuleStatus.ACTIVE)
                .toList();
        Map<UUID, Employee> available = new HashMap<>();
        for (EmployeeRosterRule rule : rules) {
            employeePortOut.findById(rule.getEmployeeId())
                    .filter(employee -> employee.getStatus() == EmployeeStatus.ACTIVE)
                    .filter(employee -> employeePortOut.hasAccountRole(rule.getEmployeeId(), "EMPLOYEE"))
                    .ifPresent(employee -> available.put(rule.getEmployeeId(), employee));
        }
        Map<UUID, Shift> shiftCache = new HashMap<>();
        for (Shift shift : shifts) {
            shiftCache.put(shift.getShiftId(), shift);
        }
        Map<UUID, List<Shift>> schedules = new HashMap<>();
        for (UUID employeeId : available.keySet()) {
            List<Shift> schedule = assignmentPortOut.findNotRemovedEmployeeSchedule(
                    employeeId, weekStartDate.minusDays(2), weekEnd.plusDays(7)).stream()
                    .filter(assignment -> !inactiveAssignmentIds.contains(assignment.getShiftAssignmentId()))
                    .map(assignment -> shiftCache.computeIfAbsent(assignment.getShiftId(), id ->
                            shiftPortOut.findById(id).orElseThrow(() -> new NotFoundException("Shift not found"))))
                    .toList();
            schedules.put(employeeId, schedule);
        }
        List<Slot> slots = new ArrayList<>();
        int totalSlots = 0;
        for (Shift shift : shifts) {
            for (var gate : gateDemand.entrySet()) {
                int required = gate.getValue();
                totalSlots += required;
                int assigned = (int) existingByShift.getOrDefault(shift.getShiftId(), List.of()).stream()
                        .filter(item -> gate.getKey().equals(item.getGateId())).count();
                for (int i = assigned; i < required; i++) {
                    Map<UUID, UUID> candidates = new HashMap<>();
                    for (UUID employeeId : available.keySet()) {
                        EmployeeRosterRule rule = activeRule(rules, employeeId, shift.getShiftDate());
                        if (rule == null || rule.getWeeklyDayOff() == shift.getShiftDate().getDayOfWeek()) {
                            continue;
                        }
                        try {
                            UUID lotAssignmentId = employeeAccessGuard.requireAssignmentCovering(
                                    employeeId, parkingLotId, shift.getStartTime(), shift.getEndTime());
                            eligibility.validate(shift, schedules.get(employeeId), rule);
                            candidates.put(employeeId, lotAssignmentId);
                        } catch (AccessDeniedException | ConflictException ignored) {
                            // A candidate may be unavailable for this shift while other shifts remain possible.
                        }
                    }
                    slots.add(new Slot(shift, gate.getKey(), candidates));
                }
            }
        }
        slots.sort(Comparator.comparingInt((Slot slot) -> slot.candidates().size())
                .thenComparing(slot -> slot.shift().getStartTime())
                .thenComparing(slot -> slot.gateId().toString()));
        Plan best = plan(slots, schedules, rules);
        List<ShiftAssignment> additions = new ArrayList<>();
        for (Selection selection : best.selections()) {
            Slot slot = selection.slot();
            ShiftAssignment assignment = new ShiftAssignment();
            assignment.setShiftAssignmentId(UUID.randomUUID());
            assignment.setShiftId(slot.shift().getShiftId());
            assignment.setEmployeeId(selection.employeeId());
            assignment.setGateId(slot.gateId());
            assignment.setEmployeeParkingLotAssignmentId(slot.candidates().get(selection.employeeId()));
            assignment.setStatus(ShiftAssignmentStatus.DRAFT);
            additions.add(assignment);
        }
        if (!additions.isEmpty()) {
            assignmentPortOut.saveAll(additions);
        }
        Map<String, Integer> missing = new HashMap<>();
        List<Shortage> shortages = new ArrayList<>();
        for (Slot slot : slots) {
            String key = slot.shift().getShiftId() + ":" + slot.gateId();
            if (!best.selections().stream().anyMatch(selected -> selected.slot() == slot)) {
                missing.merge(key, 1, Integer::sum);
            }
        }
        Set<String> reported = new HashSet<>();
        for (Slot slot : slots) {
            String key = slot.shift().getShiftId() + ":" + slot.gateId();
            if (reported.add(key) && missing.containsKey(key)) {
                shortages.add(new Shortage(slot.shift().getShiftId(), slot.shift().getShiftDate(),
                        slot.gateId(), missing.get(key)));
            }
        }
        List<String> warnings = new ArrayList<>();
        if (!inactiveGateAssignments.isEmpty()) {
            warnings.add("Đã gỡ " + inactiveGateAssignments.size()
                    + " phân công nháp tại cổng không còn hoạt động để xếp lại vào cổng đang hoạt động.");
        }
        Set<UUID> eligibleEmployeeIds = new HashSet<>();
        for (Slot slot : slots) {
            eligibleEmployeeIds.addAll(slot.candidates().keySet());
        }
        for (DayOfWeek day : DayOfWeek.values()) {
            long duplicateDays = rules.stream().filter(rule -> eligibleEmployeeIds.contains(rule.getEmployeeId()))
                    .filter(rule -> rule.getWeeklyDayOff() == day)
                    .count();
            if (duplicateDays > 1) {
                warnings.add(duplicateDays + " nhân viên cùng nghỉ " + day + ". Có thể cập nhật quy tắc để phân công đều hơn.");
            }
        }
        int missingRules = (int) employeePortOut.findEmployeeIdsLinkedToParkingLot(parkingLotId).stream()
                .filter(id -> !available.containsKey(id)).count();
        if (missingRules > 0) {
            warnings.add(missingRules + " nhân viên ở bãi chưa có quy tắc hoạt động hoặc chưa khả dụng.");
        }
        return new Result(totalSlots, totalSlots - shortages.stream().mapToInt(Shortage::missing).sum(),
                additions.size(), inactiveGateAssignments.size(), eligibleEmployeeIds.size(),
                gateDemand.values().stream().mapToInt(Integer::intValue).sum(), shortages, warnings);
    }

    private Map<UUID, Integer> gateDemand(UUID lotId) {
        Map<UUID, Integer> demand = new HashMap<>();
        for (Zone zone : zonePortOut.findAll(lotId, null, ZoneStatus.ACTIVE, null)) {
            for (Gate gate : gatePortOut.findAll(zone.getZoneId(), GateStatus.ACTIVE, null)) {
                int lanes = lanePortOut.findAll(gate.getGateId(), null, LaneStatus.ACTIVE, null).size();
                if (lanes > 0) {
                    demand.put(gate.getGateId(), (lanes + 1) / 2);
                }
            }
        }
        return demand;
    }

    private EmployeeRosterRule activeRule(List<EmployeeRosterRule> rules, UUID employeeId, LocalDate date) {
        return rules.stream().filter(rule -> employeeId.equals(rule.getEmployeeId()))
                .filter(rule -> !date.isBefore(rule.getEffectiveFrom()))
                .filter(rule -> rule.getEffectiveTo() == null || !date.isAfter(rule.getEffectiveTo()))
                .findFirst().orElse(null);
    }

    private Plan plan(List<Slot> slots, Map<UUID, List<Shift>> schedules,
                      List<EmployeeRosterRule> rules) {
        List<Plan> beam = List.of(new Plan(schedules, List.of(), 0, 0));
        for (Slot slot : slots) {
            List<Plan> next = new ArrayList<>();
            for (Plan state : beam) {
                next.add(state);
                for (UUID employeeId : slot.candidates().keySet()) {
                    EmployeeRosterRule rule = activeRule(rules, employeeId, slot.shift().getShiftDate());
                    try {
                        eligibility.validate(slot.shift(), state.schedule().get(employeeId), rule);
                    } catch (ConflictException ignored) {
                        continue;
                    }
                    Map<UUID, List<Shift>> schedule = new HashMap<>(state.schedule());
                    List<Shift> employeeSchedule = new ArrayList<>(schedule.get(employeeId));
                    employeeSchedule.add(slot.shift());
                    schedule.put(employeeId, employeeSchedule);
                    List<Selection> selections = new ArrayList<>(state.selections());
                    selections.add(new Selection(slot, employeeId));
                    next.add(new Plan(schedule, selections, state.filled() + 1,
                            state.earlyScore() + 7 - slot.shift().getShiftDate().getDayOfWeek().getValue()));
                }
            }
            beam = next.stream().sorted(Comparator.comparingLong(Plan::score).reversed())
                    .limit(BEAM_WIDTH).toList();
        }
        return beam.get(0);
    }

    private record Slot(Shift shift, UUID gateId, Map<UUID, UUID> candidates) {}
    private record Selection(Slot slot, UUID employeeId) {}
    private record Plan(Map<UUID, List<Shift>> schedule, List<Selection> selections,
                        int filled, int earlyScore) {
        long score() {
            long imbalance = schedule.values().stream().mapToLong(shifts -> {
                long hours = shifts.stream().mapToLong(shift ->
                        Duration.between(shift.getStartTime(), shift.getEndTime()).toMinutes()).sum() / 60;
                return hours * hours + 100L * shifts.size() * shifts.size();
            }).sum();
            return filled * 1_000_000_000L + earlyScore * 1_000_000L - imbalance;
        }
    }
}
