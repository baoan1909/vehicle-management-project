package com.ban.vehicle_management.domain.operations.shiftassignment.policy;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ban.vehicle_management.domain.operations.employeerosterrule.model.EmployeeRosterRule;
import com.ban.vehicle_management.domain.operations.shift.model.Shift;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.ArrayList;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ShiftScheduleEligibilityPolicyTest {

    private final ShiftScheduleEligibilityPolicy policy = new ShiftScheduleEligibilityPolicy();

    @Test
    void respectsFixedDayOffAndWeeklyHoursLimit() {
        EmployeeRosterRule rule = rule(DayOfWeek.MONDAY, 480, 960);
        Shift monday = shift(LocalDate.of(2026, 12, 7), 8, 16);
        assertThrows(ConflictException.class, () -> policy.validate(monday, List.of(), rule));

        Shift tuesday = shift(LocalDate.of(2026, 12, 8), 8, 16);
        Shift wednesday = shift(LocalDate.of(2026, 12, 9), 8, 16);
        assertThrows(ConflictException.class, () -> policy.validate(wednesday, List.of(tuesday), rule));
    }

    @Test
    void rejectsDuplicateShiftAndOverlappingShift() {
        Shift first = shift(LocalDate.of(2026, 12, 7), 8, 16);
        Shift overlapping = shift(LocalDate.of(2026, 12, 7), 12, 20);
        assertThrows(ConflictException.class, () -> policy.validate(first, List.of(first), null));
        assertThrows(ConflictException.class, () -> policy.validate(overlapping, List.of(first), null));
    }

    @Test
    void appliesRollingDailyHoursAndAllowsConfiguredLongerDay() {
        Shift longShift = shift(LocalDate.of(2026, 12, 7), 5, 20);
        assertThrows(ConflictException.class,
                () -> policy.validate(longShift, List.of(), rule(DayOfWeek.SUNDAY, 4320, 720)));
        assertDoesNotThrow(() -> policy.validate(longShift, List.of(), rule(DayOfWeek.SUNDAY, 4320, 960)));
    }

    @Test
    void combinesHoursAcrossTwoDatesInsideRollingWindow() {
        Shift monday = shift(LocalDate.of(2026, 12, 7), 5, 15);
        Shift tuesday = shift(LocalDate.of(2026, 12, 8), 0, 10);
        assertThrows(ConflictException.class,
                () -> policy.validate(tuesday, List.of(monday), rule(DayOfWeek.SUNDAY, 4320, 720)));
        assertDoesNotThrow(() -> policy.validate(tuesday, List.of(monday), rule(DayOfWeek.SUNDAY, 4320, 960)));
    }

    @Test
    void allowsTwoShortShiftsOnOneDayWhenRestAndHourLimitsAreSatisfied() {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        Shift early = shift(monday, 6, 10);
        Shift late = shift(monday, 18, 22);

        assertDoesNotThrow(() -> policy.validate(late, List.of(early),
                rule(DayOfWeek.SUNDAY, 2880, 480)));
    }

    @Test
    void allowsSeventyTwoHoursButRejectsMoreInTheSameWeek() {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        List<Shift> firstFive = new ArrayList<>();
        for (int day = 0; day < 5; day++) {
            firstFive.add(shift(monday.plusDays(day), 6, 18));
        }
        Shift saturday = shift(monday.plusDays(5), 6, 18);
        EmployeeRosterRule rule = rule(null, 4320, 720);
        assertDoesNotThrow(() -> policy.validate(saturday, firstFive, rule));

        firstFive.add(saturday);
        Shift sunday = shift(monday.plusDays(6), 6, 18);
        assertThrows(ConflictException.class, () -> policy.validate(sunday, firstFive, rule));
    }

    @Test
    void countsOvernightHoursInTheFollowingWeek() {
        LocalDate sunday = LocalDate.of(2026, 12, 13);
        Shift overnight = new Shift();
        overnight.setShiftId(UUID.randomUUID());
        overnight.setShiftDate(sunday);
        overnight.setStartTime(sunday.atTime(20, 0).atZone(DateTimeUtils.VIETNAM_ZONE).toInstant());
        overnight.setEndTime(sunday.plusDays(1).atTime(4, 0)
                .atZone(DateTimeUtils.VIETNAM_ZONE).toInstant());
        List<Shift> nextWeek = new ArrayList<>();
        for (int day = 1; day <= 6; day++) {
            nextWeek.add(shift(sunday.plusDays(day + 1), 6, 18));
        }
        assertThrows(ConflictException.class,
                () -> policy.validate(overnight, nextWeek, rule(null, 4320, 960)));
    }

    private EmployeeRosterRule rule(DayOfWeek dayOff, int weeklyMinutes, int dailyMinutes) {
        EmployeeRosterRule rule = new EmployeeRosterRule();
        rule.setWeeklyDayOff(dayOff);
        rule.setMaxMinutesPerWeek(weeklyMinutes);
        rule.setMaxMinutesPer24Hours(dailyMinutes);
        return rule;
    }

    private Shift shift(LocalDate date, int fromHour, int toHour) {
        Shift shift = new Shift();
        shift.setShiftId(UUID.randomUUID());
        shift.setShiftDate(date);
        shift.setStartTime(date.atTime(fromHour, 0).toInstant(ZoneOffset.UTC));
        shift.setEndTime(date.atTime(toHour, 0).toInstant(ZoneOffset.UTC));
        return shift;
    }
}
