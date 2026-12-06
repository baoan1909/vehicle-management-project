package com.ban.vehicle_management.domain.operations.shiftassignment.policy;

import com.ban.vehicle_management.domain.operations.employeerosterrule.model.EmployeeRosterRule;
import com.ban.vehicle_management.domain.operations.shift.model.Shift;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/** The same availability rules are used by manual assignment and weekly planning. */
public final class ShiftScheduleEligibilityPolicy {

    private static final Duration MINIMUM_REST = Duration.ofHours(8);
    private static final Duration DAILY_WINDOW = Duration.ofHours(24);

    public void validate(Shift candidate, List<Shift> existing, EmployeeRosterRule rule) {
        int weeklyMinutes = rule == null || rule.getMaxMinutesPerWeek() == null
                ? 4320 : rule.getMaxMinutesPerWeek();
        int dailyMinutes = rule == null || rule.getMaxMinutesPer24Hours() == null
                ? 960 : rule.getMaxMinutesPer24Hours();

        if (rule != null && rule.getWeeklyDayOff() == candidate.getShiftDate().getDayOfWeek()) {
            throw new ConflictException("Employee has a fixed day off on this date");
        }
        for (Shift shift : existing) {
            if (candidate.getShiftId().equals(shift.getShiftId())) {
                throw new ConflictException("Employee is already assigned to this shift");
            }
            if (candidate.getStartTime().isBefore(shift.getEndTime())
                    && shift.getStartTime().isBefore(candidate.getEndTime())) {
                throw new ConflictException("Employee has an overlapping shift");
            }
            Duration rest = candidate.getStartTime().isAfter(shift.getEndTime())
                    ? Duration.between(shift.getEndTime(), candidate.getStartTime())
                    : Duration.between(candidate.getEndTime(), shift.getStartTime());
            if (rest.compareTo(MINIMUM_REST) < 0) {
                throw new ConflictException("Employee must have at least eight hours of rest between shifts");
            }
        }
        List<Shift> schedule = new ArrayList<>(existing);
        schedule.add(candidate);
        LocalDate weekStart = candidate.getStartTime().atZone(DateTimeUtils.VIETNAM_ZONE)
                .toLocalDate().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
        while (weekStart.atStartOfDay(DateTimeUtils.VIETNAM_ZONE).toInstant()
                .isBefore(candidate.getEndTime())) {
            Instant start = weekStart.atStartOfDay(DateTimeUtils.VIETNAM_ZONE).toInstant();
            Instant end = weekStart.plusWeeks(1).atStartOfDay(DateTimeUtils.VIETNAM_ZONE).toInstant();
            if (minutesInside(schedule, start, end) > weeklyMinutes) {
                throw new ConflictException("Employee exceeds the maximum working minutes in a week");
            }
            weekStart = weekStart.plusWeeks(1);
        }
        List<Instant> boundaries = schedule.stream()
                .flatMap(shift -> java.util.stream.Stream.of(shift.getStartTime(), shift.getEndTime()))
                .toList();
        for (Instant boundary : boundaries) {
            if (minutesInside(schedule, boundary, boundary.plus(DAILY_WINDOW)) > dailyMinutes
                    || minutesInside(schedule, boundary.minus(DAILY_WINDOW), boundary) > dailyMinutes) {
                throw new ConflictException("Employee exceeds the maximum working minutes in 24 hours");
            }
        }
    }

    private long minutesInside(List<Shift> schedule, Instant start, Instant end) {
        return schedule.stream().mapToLong(shift -> {
            Instant overlapStart = shift.getStartTime().isAfter(start) ? shift.getStartTime() : start;
            Instant overlapEnd = shift.getEndTime().isBefore(end) ? shift.getEndTime() : end;
            return overlapEnd.isAfter(overlapStart)
                    ? Duration.between(overlapStart, overlapEnd).toMinutes() : 0;
        }).sum();
    }
}
