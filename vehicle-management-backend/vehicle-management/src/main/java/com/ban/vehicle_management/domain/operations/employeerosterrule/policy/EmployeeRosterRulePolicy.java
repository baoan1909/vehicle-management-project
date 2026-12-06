package com.ban.vehicle_management.domain.operations.employeerosterrule.policy;

import com.ban.vehicle_management.domain.operations.employeerosterrule.model.EmployeeRosterRule;
import com.ban.vehicle_management.shared.enumeration.operations.RosterRuleStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.LocalDate;

public class EmployeeRosterRulePolicy {

    public void initialize(EmployeeRosterRule rule) {
        requireRule(rule);

        if (rule.getStatus() == null) {
            rule.setStatus(RosterRuleStatus.ACTIVE);
        }

        validateState(rule);
    }

    public void validateState(EmployeeRosterRule rule) {
        requireRule(rule);

        requireField(rule.getParkingLotId(), "parkingLotId");
        requireField(rule.getEmployeeId(), "employeeId");
        requireField(rule.getWeeklyDayOff(), "weeklyDayOff");
        requireField(rule.getEffectiveFrom(), "effectiveFrom");
        requireField(rule.getStatus(), "status");

        if (rule.getMaxMinutesPerWeek() == null) {
            rule.setMaxMinutesPerWeek(4320);
        }
        if (rule.getMaxMinutesPer24Hours() == null) {
            rule.setMaxMinutesPer24Hours(960);
        }
        if (rule.getMaxMinutesPerWeek() < 60 || rule.getMaxMinutesPerWeek() > 4320) {
            throw new BadRequestException("maxMinutesPerWeek must be between 60 and 4320");
        }
        if (rule.getMaxMinutesPer24Hours() < 60 || rule.getMaxMinutesPer24Hours() > 1440) {
            throw new BadRequestException("maxMinutesPer24Hours must be between 60 and 1440");
        }

        validateEffectivePeriod(rule);
    }

    public void activate(EmployeeRosterRule rule, LocalDate currentDate) {
        requireRule(rule);
        requireField(currentDate, "currentDate");

        validateState(rule);

        if (rule.getEffectiveTo() != null
                && rule.getEffectiveTo().isBefore(currentDate)) {
            throw new ConflictException(
                    "Cannot activate an expired employee roster rule"
            );
        }

        rule.setStatus(RosterRuleStatus.ACTIVE);
    }

    public void deactivate(EmployeeRosterRule rule) {
        requireRule(rule);
        rule.setStatus(RosterRuleStatus.INACTIVE);
        validateState(rule);
    }

    public boolean periodsOverlap(
            EmployeeRosterRule first,
            EmployeeRosterRule second
    ) {
        LocalDate firstEnd = first.getEffectiveTo();
        LocalDate secondEnd = second.getEffectiveTo();

        boolean firstStartsBeforeSecondEnds =
                secondEnd == null
                        || !first.getEffectiveFrom().isAfter(secondEnd);

        boolean secondStartsBeforeFirstEnds =
                firstEnd == null
                        || !second.getEffectiveFrom().isAfter(firstEnd);

        return firstStartsBeforeSecondEnds
                && secondStartsBeforeFirstEnds;
    }

    public boolean isEffectiveOn(
            EmployeeRosterRule rule,
            LocalDate effectiveDate
    ) {
        requireRule(rule);
        requireField(effectiveDate, "effectiveDate");

        boolean started =
                !effectiveDate.isBefore(rule.getEffectiveFrom());

        boolean notEnded =
                rule.getEffectiveTo() == null
                        || !effectiveDate.isAfter(rule.getEffectiveTo());

        return started && notEnded;
    }

    private void validateEffectivePeriod(EmployeeRosterRule rule) {
        if (rule.getEffectiveTo() != null
                && rule.getEffectiveTo().isBefore(
                rule.getEffectiveFrom()
        )) {
            throw new BadRequestException(
                    "effectiveTo must not be before effectiveFrom"
            );
        }
    }

    private void requireRule(EmployeeRosterRule rule) {
        requireField(rule, "employeeRosterRule");
    }

    private void requireField(Object value, String fieldName) {
        if (value == null) {
            throw new BadRequestException(
                    fieldName + " must not be null"
            );
        }
    }
}
