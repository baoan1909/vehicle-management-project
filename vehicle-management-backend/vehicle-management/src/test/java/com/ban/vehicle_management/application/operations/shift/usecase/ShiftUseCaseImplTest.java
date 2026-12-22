package com.ban.vehicle_management.application.operations.shift.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.iam.organization.model.result.ParkingLotAccessScope;
import com.ban.vehicle_management.application.operations.employeerosterrule.port.out.EmployeeRosterRulePortOut;
import com.ban.vehicle_management.application.operations.shift.port.out.ShiftPortOut;
import com.ban.vehicle_management.application.operations.shiftassignment.port.in.ShiftAssignmentPortIn;
import com.ban.vehicle_management.application.operations.shiftassignment.port.out.ShiftAssignmentPortOut;
import com.ban.vehicle_management.application.operations.shifttemplate.port.out.ShiftTemplatePortOut;
import com.ban.vehicle_management.application.parking.gate.port.out.GatePortOut;
import com.ban.vehicle_management.application.parking.lane.port.out.LanePortOut;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.application.people.employee.port.out.EmployeePortOut;
import com.ban.vehicle_management.application.people.employee.authorization.EmployeeOrganizationAccessGuard;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.domain.operations.employeerosterrule.model.EmployeeRosterRule;
import com.ban.vehicle_management.domain.operations.shift.model.Shift;
import com.ban.vehicle_management.domain.operations.shiftassignment.model.ShiftAssignment;
import com.ban.vehicle_management.domain.operations.shifttemplate.model.ShiftTemplate;
import com.ban.vehicle_management.domain.parking.gate.model.Gate;
import com.ban.vehicle_management.domain.parking.lane.model.Lane;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.people.employee.model.Employee;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.operations.AssignmentMode;
import com.ban.vehicle_management.shared.enumeration.operations.RosterRuleStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftAssignmentStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftTemplateStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftType;
import com.ban.vehicle_management.shared.enumeration.parking.GateStatus;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class ShiftUseCaseImplTest {
    @BeforeEach
    void stubLotLock() {
        org.mockito.Mockito.lenient().when(shiftPortOut.findParkingLotId(any(UUID.class)))
                .thenAnswer(invocation -> shiftPortOut.findById(invocation.getArgument(0)).map(Shift::getParkingLotId));
        org.mockito.Mockito.lenient().when(shiftPortOut.findById(any(UUID.class)))
                .thenAnswer(invocation -> shiftPortOut.findByIdForUpdate(invocation.getArgument(0)));
        org.mockito.Mockito.lenient().when(parkingLotPortOut.findByIdForUpdate(any(UUID.class)))
                .thenAnswer(invocation -> parkingLotPortOut.findById(invocation.getArgument(0)));
    }


    @Test
    void shouldGenerateDraftWeekFromOneTemplateWithoutAssignments() {
        LocalDate monday = nextMonday();
        UUID lotId = UUID.randomUUID();
        ShiftTemplate morning = template(lotId, 6, 14);
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(parkingLot(lotId, ParkingLotStatus.ACTIVE)));
        when(templatePortOut.findActiveByParkingLotId(lotId)).thenReturn(List.of(morning));
        stubStaffing(lotId, 3, 1);
        when(shiftPortOut.findByParkingLotAndDateRange(lotId, monday, monday.plusDays(6)))
                .thenReturn(List.of());
        when(shiftPortOut.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Shift> drafts = useCase.generateDraftWeek(lotId, monday);

        assertEquals(7, drafts.size());
        assertEquals(7, drafts.stream().map(Shift::getShiftCode).distinct().count());
        drafts.forEach(shift -> assertEquals(ShiftStatus.DRAFT, shift.getStatus()));
        drafts.forEach(shift -> assertEquals("Ca truc", shift.getName()));
        drafts.forEach(shift -> assertEquals(3, shift.getTargetStaffCount()));
        verify(assignmentPortIn, never()).createAssignment(any(UUID.class), any(ShiftAssignment.class));
    }

    @Test
    void shouldKeepEarlyHandoverTemplateInMorningDisplayGroup() {
        LocalDate monday = nextMonday();
        UUID lotId = UUID.randomUUID();
        ShiftTemplate template = template(lotId, 6, 14);
        template.setStartLocalTime(LocalTime.of(5, 30));
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(parkingLot(lotId, ParkingLotStatus.ACTIVE)));
        when(templatePortOut.findActiveByParkingLotId(lotId)).thenReturn(List.of(template));
        stubStaffing(lotId, 3);
        when(shiftPortOut.findByParkingLotAndDateRange(lotId, monday, monday.plusDays(6)))
                .thenReturn(List.of());
        when(shiftPortOut.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Shift> drafts = useCase.generateDraftWeek(lotId, monday);

        assertEquals(7, drafts.size());
        drafts.forEach(shift -> assertEquals(ShiftType.MORNING, shift.getShiftType()));
    }

    @Test
    void rejectsOverlappingTemplatesBeforeGeneratingAnyDrafts() {
        LocalDate monday = nextMonday();
        UUID lotId = UUID.randomUUID();
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(parkingLot(lotId, ParkingLotStatus.ACTIVE)));
        when(templatePortOut.findActiveByParkingLotId(lotId)).thenReturn(List.of(template(lotId, 6, 14), template(lotId, 13, 20)));
        assertThrows(ConflictException.class, () -> useCase.generateDraftWeek(lotId, monday));
        verify(shiftPortOut, never()).saveAll(anyList());
        verify(assignmentPortOut, never()).saveAll(anyList());
    }

    @Test
    void rerunPreservesExistingDraftAndItsAssignmentsEvenAfterTemplateChanges() {
        LocalDate monday = nextMonday();
        UUID lotId = UUID.randomUUID();
        ShiftTemplate template = template(lotId, 6, 14);
        Shift existing = draftShift(lotId);
        existing.setShiftDate(monday);
        existing.setShiftTemplateId(template.getShiftTemplateId());
        Instant originalStart = existing.getStartTime();
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(parkingLot(lotId, ParkingLotStatus.ACTIVE)));
        when(templatePortOut.findActiveByParkingLotId(lotId)).thenReturn(List.of(template));
        stubStaffing(lotId, 3, 1);
        when(shiftPortOut.findByParkingLotAndDateRange(lotId, monday, monday.plusDays(6))).thenReturn(List.of(existing));
        when(shiftPortOut.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        List<Shift> created = useCase.generateDraftWeek(lotId, monday);
        assertEquals(6, created.size());
        assertEquals(originalStart, existing.getStartTime());
        org.junit.jupiter.api.Assertions.assertFalse(created.stream().anyMatch(item -> item.getShiftId().equals(existing.getShiftId())));
        verify(assignmentPortOut, never()).saveAll(anyList());
    }

    @Test
    void shouldKeepAssignmentsWhenTemplateHoursHaveNotChanged() {
        LocalDate monday = nextMonday();
        UUID lotId = UUID.randomUUID();
        ShiftTemplate template = template(lotId, 6, 14);
        Shift existing = draftShift(lotId);
        existing.setShiftDate(monday);
        existing.setShiftTemplateId(template.getShiftTemplateId());
        existing.setStartTime(monday.atTime(6, 0).atZone(DateTimeUtils.VIETNAM_ZONE).toInstant());
        existing.setEndTime(monday.atTime(14, 0).atZone(DateTimeUtils.VIETNAM_ZONE).toInstant());
        existing.setTargetStaffCount(3);
        ShiftAssignment assignment = assignment(existing.getShiftId(), UUID.randomUUID(), UUID.randomUUID());
        assignment.setStatus(ShiftAssignmentStatus.DRAFT);
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(parkingLot(lotId, ParkingLotStatus.ACTIVE)));
        when(templatePortOut.findActiveByParkingLotId(lotId)).thenReturn(List.of(template));
        stubStaffing(lotId, 3, 1);
        when(shiftPortOut.findByParkingLotAndDateRange(lotId, monday, monday.plusDays(6)))
                .thenReturn(List.of(existing));
        when(shiftPortOut.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        useCase.generateDraftWeek(lotId, monday);

        assertEquals(ShiftAssignmentStatus.DRAFT, assignment.getStatus());
        verify(assignmentPortOut, never()).findNotRemovedByShiftId(existing.getShiftId());
        verify(assignmentPortOut, never()).saveAll(anyList());
    }

    @Test
    void shouldShowCurrentStaffTargetForExistingDraftAfterTopologyChanges() {
        UUID lotId = UUID.randomUUID();
        Shift draft = draftShift(lotId);
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(parkingLot(lotId, ParkingLotStatus.ACTIVE)));
        when(shiftPortOut.findAll(lotId, null, null, null, null, null, null)).thenReturn(List.of(draft));
        stubStaffing(lotId, 3, 1);

        List<Shift> shifts = useCase.getShifts(lotId, null, null, null, null, null, null);

        assertEquals(3, shifts.getFirst().getTargetStaffCount());
        verify(shiftPortOut, never()).save(any(Shift.class));
    }

    @Test
    void shouldCreateStandaloneShiftWithFlexibleHours() {
        UUID lotId = UUID.randomUUID();
        Instant start = nextMonday().atTime(6, 0).atZone(DateTimeUtils.VIETNAM_ZONE).toInstant();
        Instant end = start.plusSeconds(6 * 3600);
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(parkingLot(lotId, ParkingLotStatus.ACTIVE)));
        when(shiftPortOut.save(any(Shift.class))).thenAnswer(invocation -> invocation.getArgument(0));
        stubStaffing(lotId, 3, 1);

        Shift result = useCase.createShift(lotId, "  Ca tăng cường  ", start, end, "Extra coverage");

        assertEquals(ShiftStatus.DRAFT, result.getStatus());
        assertEquals("Ca tăng cường", result.getName());
        assertEquals(ShiftType.MORNING, result.getShiftType());
        assertNull(result.getShiftTemplateId());
        assertEquals(end, result.getEndTime());
        assertEquals(3, result.getTargetStaffCount());
        verify(shiftPortOut).save(any(Shift.class));
    }

    @Test
    void shouldRequireShortageAcknowledgementBeforeApprovingEmptyShift() {
        Shift shift = draftShift(UUID.randomUUID());
        when(shiftPortOut.findByIdForUpdate(shift.getShiftId())).thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(shift.getParkingLotId())).thenReturn(
                Optional.of(parkingLot(shift.getParkingLotId(), ParkingLotStatus.ACTIVE)));
        stubStaffing(shift.getParkingLotId(), 3);
        when(assignmentPortOut.findByShiftId(shift.getShiftId(), ShiftAssignmentStatus.DRAFT))
                .thenReturn(List.of());

        assertThrows(ConflictException.class, () -> useCase.approveShift(shift.getShiftId(), false));
        verify(shiftPortOut, never()).save(any());
    }

    @Test
    void shouldApproveEmptyShiftAfterShortageAcknowledgement() {
        Shift shift = draftShift(UUID.randomUUID());
        when(shiftPortOut.findByIdForUpdate(shift.getShiftId())).thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(shift.getParkingLotId())).thenReturn(
                Optional.of(parkingLot(shift.getParkingLotId(), ParkingLotStatus.ACTIVE)));
        stubStaffing(shift.getParkingLotId(), 3);
        when(assignmentPortOut.findByShiftId(shift.getShiftId(), ShiftAssignmentStatus.DRAFT))
                .thenReturn(List.of());
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        when(shiftPortOut.save(any(Shift.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Shift result = useCase.approveShift(shift.getShiftId(), true);

        assertEquals(ShiftStatus.SCHEDULED, result.getStatus());
        assertEquals(2, result.getTargetStaffCount());
        verify(shiftPortOut).save(shift);
    }

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;
    @Mock
    private OrganizationAccessGuard organizationAccessGuard;
    @Mock
    private ShiftPortOut shiftPortOut;
    @Mock
    private ShiftTemplatePortOut templatePortOut;
    @Mock
    private EmployeeRosterRulePortOut rosterRulePortOut;
    @Mock
    private ShiftAssignmentPortIn assignmentPortIn;
    @Mock
    private ShiftAssignmentPortOut assignmentPortOut;
    @Mock
    private ParkingLotPortOut parkingLotPortOut;
    @Mock
    private EmployeePortOut employeePortOut;
    @Mock
    private EmployeeOrganizationAccessGuard employeeOrganizationAccessGuard;
    @Mock
    private GatePortOut gatePortOut;
    @Mock
    private ZonePortOut zonePortOut;
    @Mock
    private LanePortOut lanePortOut;

    @Mock
    private com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn notificationPortIn;
    @InjectMocks
    private ShiftUseCaseImpl useCase;

    @Test
    void employeeCannotOpenShiftAfterLosingParkingLotAssignment() {
        Shift shift = scheduledCurrentShift(UUID.randomUUID());
        when(shiftPortOut.findByIdForUpdate(shift.getShiftId())).thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(shift.getParkingLotId())).thenReturn(Optional.of(parkingLot(
                shift.getParkingLotId(), ParkingLotStatus.ACTIVE)));
        doThrow(new AccessDeniedException("Assignment revoked"))
                .when(organizationAccessGuard).ensureCanOperateParkingLot(any());
        assertThrows(AccessDeniedException.class, () -> useCase.openShift(shift.getShiftId(), BigDecimal.ZERO, null));
        verify(shiftPortOut, never()).save(any());
        verify(assignmentPortOut, never()).saveAll(anyList());
    }

    @Test
    void legacyGenerateWeekUsesFlexibleDraftGeneration() {
        LocalDate weekStart = nextMonday();
        UUID parkingLotId = UUID.randomUUID();
        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(
                Optional.of(parkingLot(parkingLotId, ParkingLotStatus.ACTIVE)));
        when(templatePortOut.findActiveByParkingLotId(parkingLotId))
                .thenReturn(List.of(template(parkingLotId, 6, 14)));
        stubStaffing(parkingLotId, 3);
        when(shiftPortOut.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<Shift> result = useCase.generateWeek(
                parkingLotId,
                weekStart
        );

        assertEquals(7, result.size());
        verify(currentAccountPortIn)
                .requirePermission("SHIFT_CREATE_ALL");
        verify(shiftPortOut).saveAll(
                org.mockito.ArgumentMatchers.argThat(
                        shifts -> shifts.size() == 7
                                && shifts.stream().allMatch(
                                shift -> shift.getStatus()
                                        == ShiftStatus.DRAFT
                        )
                )
        );
        verify(assignmentPortIn, never()).createAssignment(any(UUID.class), any(ShiftAssignment.class));
    }

    @Test
    void shouldRejectGeneratingWeekWhenStartDateIsNotMonday() {
        LocalDate tuesday = nextMonday().plusDays(1);

        assertThrows(
                BadRequestException.class,
                () -> useCase.generateWeek(
                        UUID.randomUUID(),
                        tuesday
                )
        );

        verify(shiftPortOut, never()).saveAll(anyList());
    }

    @Test
    void shouldApproveWeekWithOneDraftAndStaffShortage() {
        UUID parkingLotId = UUID.randomUUID();
        LocalDate weekStart = nextMonday();
        Shift shift = draftShift(parkingLotId);

        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(
                        parkingLotId,
                        ParkingLotStatus.ACTIVE
                )));
        when(shiftPortOut.findByParkingLotAndDateRangeForUpdate(
                parkingLotId,
                weekStart,
                weekStart.plusDays(6)
        )).thenReturn(List.of(shift));
        when(shiftPortOut.findByIdForUpdate(shift.getShiftId())).thenReturn(Optional.of(shift));
        stubStaffing(parkingLotId, 3);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        when(shiftPortOut.save(any(Shift.class))).thenAnswer(invocation -> invocation.getArgument(0));

        List<Shift> approved = useCase.approveWeek(parkingLotId, weekStart);

        assertEquals(1, approved.size());
        assertEquals(ShiftStatus.SCHEDULED, approved.getFirst().getStatus());
    }

    @Test
    void shouldOpenScheduledShiftWhenOperationalRequirementsAreValid() {
        UUID parkingLotId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID zoneId = UUID.randomUUID();
        Shift shift = scheduledCurrentShift(parkingLotId);
        List<ShiftAssignment> assignments = List.of(
                assignment(shift.getShiftId(), UUID.randomUUID(), UUID.randomUUID()),
                assignment(shift.getShiftId(), UUID.randomUUID(), UUID.randomUUID())
        );
        assignments.forEach(item -> item.setStatus(ShiftAssignmentStatus.SCHEDULED));

        when(currentAccountPortIn.hasPermission("SHIFT_UPDATE_ALL"))
                .thenReturn(true);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow())
                .thenReturn(accountId);
        when(shiftPortOut.findByIdForUpdate(shift.getShiftId()))
                .thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(
                        parkingLotId,
                        ParkingLotStatus.ACTIVE
                )));
        when(assignmentPortOut.findByShiftId(
                shift.getShiftId(),
                ShiftAssignmentStatus.SCHEDULED
        )).thenReturn(assignments);
        stubValidAssignmentReferences(assignments, zoneId, parkingLotId);
        when(shiftPortOut.hasOpenShift(parkingLotId)).thenReturn(false);
        when(shiftPortOut.save(shift)).thenReturn(shift);

        UUID notifiedAccount = UUID.randomUUID();
        when(employeePortOut.findAccountIdByEmployeeId(assignments.get(0).getEmployeeId()))
                .thenReturn(Optional.of(notifiedAccount));
        Shift result = useCase.openShift(
                shift.getShiftId(),
                new BigDecimal("500000"),
                "Received cash"
        );

        assertEquals(ShiftStatus.OPEN, result.getStatus());
        assertEquals(new BigDecimal("500000"), result.getOpeningCash());
        assertEquals(accountId, result.getOpenedBy());
        verify(organizationAccessGuard).ensureCanOperateParkingLot(any());
        verify(notificationPortIn).sendWebNotification(org.mockito.ArgumentMatchers.argThat(command ->
                command.notificationType() == com.ban.vehicle_management.shared.enumeration.notification.NotificationType.SHIFT_CHANGED
                        && "Ca trực đã mở".equals(command.title())));

    }

    @Test
    void managerCanOpenApprovedShiftWithStaffingShortage() {
        UUID parkingLotId = UUID.randomUUID();
        Shift shift = scheduledCurrentShift(parkingLotId);

        when(currentAccountPortIn.hasPermission("SHIFT_UPDATE_ALL"))
                .thenReturn(true);
        when(shiftPortOut.findByIdForUpdate(shift.getShiftId()))
                .thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(
                        parkingLotId,
                        ParkingLotStatus.ACTIVE
                )));
        when(assignmentPortOut.findByShiftId(
                shift.getShiftId(),
                ShiftAssignmentStatus.SCHEDULED
        )).thenReturn(List.of());

        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        when(shiftPortOut.save(any(Shift.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Shift opened = useCase.openShift(shift.getShiftId(), BigDecimal.ZERO, null);

        assertEquals(ShiftStatus.OPEN, opened.getStatus());
        verify(shiftPortOut).save(shift);
    }

    @Test
    void rejectsOpeningAnotherShiftAtTheSameParkingLot() {
        Shift shift = scheduledCurrentShift(UUID.randomUUID());
        stubOpeningScheduledShift(shift);
        when(shiftPortOut.hasOpenShift(shift.getParkingLotId())).thenReturn(true);

        ConflictException failure = assertThrows(ConflictException.class,
                () -> useCase.openShift(shift.getShiftId(), BigDecimal.ZERO, null));

        assertEquals("Ca trước của bãi chưa đóng. Vui lòng đóng ca trước khi mở ca mới", failure.getMessage());
        assertEquals(ShiftStatus.SCHEDULED, shift.getStatus());
        verify(shiftPortOut, never()).save(any());
        verify(assignmentPortOut, never()).saveAll(anyList());
    }

    @Test
    void rejectsOpeningScheduledShiftBeforeItsStart() {
        Shift shift = scheduledCurrentShift(UUID.randomUUID());
        Instant now = Instant.now();
        shift.setStartTime(now.plusSeconds(600));
        shift.setEndTime(now.plusSeconds(3600));
        stubOpeningScheduledShift(shift);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());

        ConflictException failure = assertThrows(ConflictException.class,
                () -> useCase.openShift(shift.getShiftId(), BigDecimal.ZERO, null));

        assertEquals("Shift can only be opened between startTime and endTime", failure.getMessage());
        assertEquals(ShiftStatus.SCHEDULED, shift.getStatus());
        verify(shiftPortOut, never()).save(any());
        verify(assignmentPortOut, never()).saveAll(anyList());
    }

    @Test
    void manualShiftRejectsOverlapWithExistingOvernightShift() {
        UUID lotId = UUID.randomUUID();
        Instant start = nextMonday().atTime(6, 0).atZone(DateTimeUtils.VIETNAM_ZONE).toInstant();
        Shift overnight = draftShift(lotId);
        overnight.setStartTime(start.minusSeconds(8 * 3600));
        overnight.setEndTime(start.plusSeconds(3600));
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(parkingLot(lotId, ParkingLotStatus.ACTIVE)));
        stubStaffing(lotId, 3, 1);
        when(shiftPortOut.findOverlapping(lotId, start, start.plusSeconds(8 * 3600))).thenReturn(List.of(overnight));
        assertThrows(ConflictException.class, () -> useCase.createShift(lotId, "Ca sang", start, start.plusSeconds(8 * 3600), null));
        verify(shiftPortOut, never()).save(any());
    }

    @Test
    void weeklyGenerationChecksOvernightShiftsFromPreviousWeekBeforeSaving() {
        UUID lotId = UUID.randomUUID();
        LocalDate monday = nextMonday();
        Shift existing = draftShift(lotId);
        Instant boundary = monday.atTime(6, 0).atZone(DateTimeUtils.VIETNAM_ZONE).toInstant();
        existing.setShiftDate(monday.minusDays(1));
        existing.setStartTime(boundary.minusSeconds(8 * 3600));
        existing.setEndTime(boundary.plusSeconds(3600));
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(parkingLot(lotId, ParkingLotStatus.ACTIVE)));
        when(templatePortOut.findActiveByParkingLotId(lotId)).thenReturn(List.of(template(lotId, 6, 14)));
        stubStaffing(lotId, 3, 1);
        when(shiftPortOut.findOverlapping(eq(lotId), any(Instant.class), any(Instant.class))).thenReturn(List.of(existing));
        assertThrows(ConflictException.class, () -> useCase.generateDraftWeek(lotId, monday));
        verify(shiftPortOut, never()).saveAll(anyList());
        verify(assignmentPortOut, never()).saveAll(anyList());
    }

    @Test
    void employeeMayCloseOnlyTheirOwnAssignedOpenShift() {
        UUID accountId = UUID.randomUUID();
        UUID employeeId = UUID.randomUUID();
        Shift shift = openShift(UUID.randomUUID());
        ShiftAssignment assignment = assignment(shift.getShiftId(), employeeId, null);
        assignment.setStatus(ShiftAssignmentStatus.ACTIVE);
        when(currentAccountPortIn.hasPermission("SHIFT_UPDATE_ALL")).thenReturn(false);
        when(currentAccountPortIn.hasPermission("SHIFT_OPEN_OWN")).thenReturn(true);
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(new CurrentAccountAccess(
                accountId, "subject", "employee", "staff@example.com", UUID.randomUUID(), "EMPLOYEE",
                AccountStatus.ACTIVE, EmployeeStatus.ACTIVE, Set.of("SHIFT_OPEN_OWN")));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(accountId);
        Employee employee = new Employee(); employee.setEmployeeId(employeeId);
        when(employeePortOut.findByAccountId(accountId)).thenReturn(Optional.of(employee));
        when(shiftPortOut.findByIdForUpdate(shift.getShiftId())).thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(shift.getParkingLotId())).thenReturn(Optional.of(parkingLot(shift.getParkingLotId(), ParkingLotStatus.ACTIVE)));
        when(assignmentPortOut.findByShiftId(shift.getShiftId(), ShiftAssignmentStatus.ACTIVE)).thenReturn(List.of(assignment));
        when(shiftPortOut.save(shift)).thenReturn(shift);
        Shift result = useCase.closeShift(shift.getShiftId(), new BigDecimal("150000"), "Ban giao");
        assertEquals(ShiftStatus.CLOSED, result.getStatus());
        assertEquals(new BigDecimal("150000"), result.getClosingCash());
        assertEquals(accountId, result.getClosedBy());
        verify(currentAccountPortIn).requirePermission("SHIFT_OPEN_OWN");
    }

    @Test
    void employeeCannotCloseAnUnassignedShift() {
        UUID accountId = UUID.randomUUID();
        Shift shift = openShift(UUID.randomUUID());
        when(currentAccountPortIn.hasPermission("SHIFT_UPDATE_ALL")).thenReturn(false);
        when(currentAccountPortIn.hasPermission("SHIFT_OPEN_OWN")).thenReturn(true);
        when(currentAccountPortIn.getCurrentAccountOrThrow()).thenReturn(new CurrentAccountAccess(
                accountId, "subject", "employee", "staff@example.com", UUID.randomUUID(), "EMPLOYEE",
                AccountStatus.ACTIVE, EmployeeStatus.ACTIVE, Set.of("SHIFT_OPEN_OWN")));
        Employee employee = new Employee(); employee.setEmployeeId(UUID.randomUUID());
        when(employeePortOut.findByAccountId(accountId)).thenReturn(Optional.of(employee));
        when(shiftPortOut.findByIdForUpdate(shift.getShiftId())).thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(shift.getParkingLotId())).thenReturn(Optional.of(parkingLot(shift.getParkingLotId(), ParkingLotStatus.ACTIVE)));
        assertThrows(ConflictException.class, () -> useCase.closeShift(shift.getShiftId(), BigDecimal.ZERO, null));
        verify(shiftPortOut, never()).save(any());
        assertEquals(ShiftStatus.OPEN, shift.getStatus());
    }

    private void stubOpeningScheduledShift(Shift shift) {
        when(currentAccountPortIn.hasPermission("SHIFT_UPDATE_ALL")).thenReturn(true);
        when(shiftPortOut.findByIdForUpdate(shift.getShiftId())).thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(shift.getParkingLotId()))
                .thenReturn(Optional.of(parkingLot(shift.getParkingLotId(), ParkingLotStatus.ACTIVE)));
        when(assignmentPortOut.findByShiftId(shift.getShiftId(), ShiftAssignmentStatus.SCHEDULED)).thenReturn(List.of());
    }

    @Test
    void shouldCloseOpenShift() {
        when(currentAccountPortIn.hasPermission("SHIFT_UPDATE_ALL")).thenReturn(true);
        UUID accountId = UUID.randomUUID();
        Shift shift = openShift(UUID.randomUUID());

        when(shiftPortOut.findByIdForUpdate(shift.getShiftId()))
                .thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(shift.getParkingLotId()))
                .thenReturn(Optional.of(parkingLot(shift.getParkingLotId(), ParkingLotStatus.ACTIVE)));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow())
                .thenReturn(accountId);
        when(shiftPortOut.save(shift)).thenReturn(shift);

        Shift result = useCase.closeShift(
                shift.getShiftId(),
                new BigDecimal("3200000"),
                "Counted"
        );

        verify(currentAccountPortIn, org.mockito.Mockito.atLeastOnce())
                .hasPermission("SHIFT_UPDATE_ALL");
        assertEquals(ShiftStatus.CLOSED, result.getStatus());
        assertEquals(accountId, result.getClosedBy());
    }

    @Test
    void shouldCancelShiftAndRemoveActiveAssignments() {
        UUID accountId = UUID.randomUUID();
        Shift shift = draftShift(UUID.randomUUID());
        ShiftAssignment assignment = assignment(
                shift.getShiftId(),
                UUID.randomUUID(),
                UUID.randomUUID()
        );

        when(shiftPortOut.findByIdForUpdate(shift.getShiftId()))
                .thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(shift.getParkingLotId()))
                .thenReturn(Optional.of(parkingLot(shift.getParkingLotId(), ParkingLotStatus.ACTIVE)));
        when(assignmentPortOut.findNotRemovedByShiftId(shift.getShiftId()))
                .thenReturn(List.of(assignment));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow())
                .thenReturn(accountId);
        when(assignmentPortOut.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(shiftPortOut.save(shift)).thenReturn(shift);

        Shift result = useCase.cancelShift(
                shift.getShiftId(),
                "Parking lot maintenance"
        );

        assertEquals(ShiftStatus.CANCELLED, result.getStatus());
        assertEquals(ShiftAssignmentStatus.REMOVED, assignment.getStatus());
        assertEquals("Parking lot maintenance", result.getCancellationReason());
        verify(assignmentPortOut).saveAll(List.of(assignment));
    }

    @Test
    void shouldDelegateListFiltersAndNormalizeKeyword() {
        UUID parkingLotId = UUID.randomUUID();
        UUID employeeId = UUID.randomUUID();
        LocalDate fromDate = LocalDate.of(2026, 7, 6);
        LocalDate toDate = fromDate.plusDays(6);

        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(parkingLotId, ParkingLotStatus.ACTIVE)));

        when(shiftPortOut.findAll(
                parkingLotId,
                fromDate,
                toDate,
                ShiftType.MORNING,
                ShiftStatus.SCHEDULED,
                employeeId,
                "HCMUTE"
        )).thenReturn(List.of(new Shift()));

        List<Shift> result = useCase.getShifts(
                parkingLotId,
                fromDate,
                toDate,
                ShiftType.MORNING,
                ShiftStatus.SCHEDULED,
                employeeId,
                "  HCMUTE  "
        );

        assertEquals(1, result.size());
        verify(currentAccountPortIn)
                .requirePermission("SHIFT_READ_ALL");
    }

    @Test
    void managerListWithoutLotFilterReadsOnlyAssignedLots() {
        UUID assignedLotId = UUID.randomUUID();
        Shift shift = draftShift(assignedLotId);
        when(organizationAccessGuard.resolveParkingLotAccessScope())
                .thenReturn(new ParkingLotAccessScope(false, Set.of(), Set.of(assignedLotId)));
        when(shiftPortOut.findAll(assignedLotId, null, null, null, null, null, null))
                .thenReturn(List.of(shift));

        assertEquals(List.of(shift), useCase.getShifts(null, null, null, null, null, null, null));
        verify(shiftPortOut, never()).findAll(null, null, null, null, null, null, null);
    }

    @Test
    void crossLotShiftUpdateIsRejectedBeforeSaving() {
        Shift shift = draftShift(UUID.randomUUID());
        ParkingLot lot = parkingLot(shift.getParkingLotId(), ParkingLotStatus.ACTIVE);
        when(shiftPortOut.findByIdForUpdate(shift.getShiftId())).thenReturn(Optional.of(shift));
        when(parkingLotPortOut.findById(shift.getParkingLotId())).thenReturn(Optional.of(lot));
        doThrow(new AccessDeniedException("other lot"))
                .when(organizationAccessGuard).ensureCanOperateParkingLot(lot);

        assertThrows(AccessDeniedException.class,
                () -> useCase.cancelShift(shift.getShiftId(), "not allowed"));
        verify(shiftPortOut, never()).save(any(Shift.class));
    }

    @Test
    void shouldThrowWhenShiftDoesNotExist() {
        UUID shiftId = UUID.randomUUID();
        when(shiftPortOut.findById(shiftId))
                .thenReturn(Optional.empty());

        assertThrows(
                NotFoundException.class,
                () -> useCase.getShiftById(shiftId)
        );
    }

    private void stubValidAssignmentReferences(
            List<ShiftAssignment> assignments,
            UUID zoneId,
            UUID parkingLotId
    ) {
        when(employeePortOut.findById(any(UUID.class)))
                .thenAnswer(invocation -> Optional.of(employee(
                        invocation.getArgument(0),
                        EmployeeStatus.ACTIVE
                )));
        when(employeePortOut.hasAccountRole(
                any(UUID.class),
                eq("EMPLOYEE")
        )).thenReturn(true);
        org.mockito.Mockito.lenient().when(gatePortOut.findById(any(UUID.class)))
                .thenAnswer(invocation -> Optional.of(gate(
                        invocation.getArgument(0),
                        zoneId,
                        GateStatus.ACTIVE
                )));
        org.mockito.Mockito.lenient().when(zonePortOut.findById(zoneId))
                .thenReturn(Optional.of(zone(zoneId, parkingLotId)));
    }

    private List<ShiftTemplate> templates(UUID parkingLotId) {
        return List.of(
                template(parkingLotId, 6, 14),
                template(parkingLotId, 14, 22),
                template(parkingLotId, 22, 6)
        );
    }

    private List<EmployeeRosterRule> rosterRules(
            UUID parkingLotId,
            UUID firstGateId,
            UUID secondGateId,
            LocalDate effectiveFrom
    ) {
        List<EmployeeRosterRule> rules = new ArrayList<>();
        rules.add(fixedRule(parkingLotId, firstGateId, ShiftType.MORNING, DayOfWeek.MONDAY, effectiveFrom));
        rules.add(fixedRule(parkingLotId, secondGateId, ShiftType.MORNING, DayOfWeek.TUESDAY, effectiveFrom));
        rules.add(fixedRule(parkingLotId, firstGateId, ShiftType.AFTERNOON, DayOfWeek.WEDNESDAY, effectiveFrom));
        rules.add(fixedRule(parkingLotId, secondGateId, ShiftType.AFTERNOON, DayOfWeek.THURSDAY, effectiveFrom));
        rules.add(fixedRule(parkingLotId, firstGateId, ShiftType.NIGHT, DayOfWeek.FRIDAY, effectiveFrom));
        rules.add(fixedRule(parkingLotId, secondGateId, ShiftType.NIGHT, DayOfWeek.SATURDAY, effectiveFrom));

        EmployeeRosterRule relief = baseRule(
                parkingLotId,
                DayOfWeek.SUNDAY,
                effectiveFrom
        );
        relief.setAssignmentMode(AssignmentMode.RELIEF);
        rules.add(relief);
        return rules;
    }

    private EmployeeRosterRule fixedRule(
            UUID parkingLotId,
            UUID gateId,
            ShiftType shiftType,
            DayOfWeek dayOff,
            LocalDate effectiveFrom
    ) {
        EmployeeRosterRule rule = baseRule(
                parkingLotId,
                dayOff,
                effectiveFrom
        );
        rule.setAssignmentMode(AssignmentMode.FIXED);
        rule.setPreferredShiftType(shiftType);
        rule.setPreferredGateId(gateId);
        return rule;
    }

    private EmployeeRosterRule baseRule(
            UUID parkingLotId,
            DayOfWeek dayOff,
            LocalDate effectiveFrom
    ) {
        EmployeeRosterRule rule = new EmployeeRosterRule();
        rule.setRosterRuleId(UUID.randomUUID());
        rule.setParkingLotId(parkingLotId);
        rule.setEmployeeId(UUID.randomUUID());
        rule.setWeeklyDayOff(dayOff);
        rule.setEffectiveFrom(effectiveFrom);
        rule.setStatus(RosterRuleStatus.ACTIVE);
        return rule;
    }

    private ShiftTemplate template(
            UUID parkingLotId,
            int startHour,
            int endHour
    ) {
        ShiftTemplate template = new ShiftTemplate();
        template.setShiftTemplateId(UUID.randomUUID());
        template.setParkingLotId(parkingLotId);
        template.setName("Ca truc");
        template.setStartLocalTime(LocalTime.of(startHour, 0));
        template.setEndLocalTime(LocalTime.of(endHour, 0));
        template.setStatus(ShiftTemplateStatus.ACTIVE);
        return template;
    }

    private Shift draftShift(UUID parkingLotId) {
        Shift shift = baseShift(parkingLotId);
        shift.setStatus(ShiftStatus.DRAFT);
        return shift;
    }

    private Shift scheduledCurrentShift(UUID parkingLotId) {
        Shift shift = baseShift(parkingLotId);
        shift.setStatus(ShiftStatus.SCHEDULED);
        shift.setApprovedAt(Instant.now().minusSeconds(3600));
        shift.setApprovedBy(UUID.randomUUID());
        shift.setStartTime(Instant.now().minusSeconds(60));
        shift.setEndTime(Instant.now().plusSeconds(3600));
        return shift;
    }

    private Shift openShift(UUID parkingLotId) {
        Shift shift = scheduledCurrentShift(parkingLotId);
        shift.setStatus(ShiftStatus.OPEN);
        shift.setOpeningCash(BigDecimal.ZERO);
        shift.setOpenedAt(Instant.now().minusSeconds(30));
        shift.setOpenedBy(UUID.randomUUID());
        return shift;
    }

    private Shift baseShift(UUID parkingLotId) {
        Shift shift = new Shift();
        shift.setShiftId(UUID.randomUUID());
        shift.setShiftTemplateId(UUID.randomUUID());
        shift.setParkingLotId(parkingLotId);
        shift.setShiftCode("HCMUTE-20260706-MORNING");
        shift.setName("Ca trực");
        shift.setShiftDate(nextMonday());
        shift.setShiftType(ShiftType.MORNING);
        shift.setStartTime(Instant.now().plusSeconds(3600));
        shift.setEndTime(Instant.now().plusSeconds(7200));
        return shift;
    }

    private ShiftAssignment assignment(
            UUID shiftId,
            UUID employeeId,
            UUID gateId
    ) {
        ShiftAssignment assignment = new ShiftAssignment();
        assignment.setShiftAssignmentId(UUID.randomUUID());
        assignment.setShiftId(shiftId);
        assignment.setEmployeeId(employeeId);
        assignment.setGateId(gateId);
        assignment.setStatus(ShiftAssignmentStatus.ACTIVE);
        return assignment;
    }

    private ParkingLot parkingLot(
            UUID parkingLotId,
            ParkingLotStatus status
    ) {
        ParkingLot parkingLot = new ParkingLot();
        parkingLot.setParkingLotId(parkingLotId);
        parkingLot.setCode("HCMUTE");
        parkingLot.setName("HCMUTE Parking Lot");
        parkingLot.setTotalCapacity(1000);
        parkingLot.setStatus(status);
        return parkingLot;
    }

    private Employee employee(
            UUID employeeId,
            EmployeeStatus status
    ) {
        Employee employee = new Employee();
        employee.setEmployeeId(employeeId);
        employee.setEmployeeCode("EMP-" + employeeId);
        employee.setStatus(status);
        return employee;
    }

    private Gate gate(
            UUID gateId,
            UUID zoneId,
            GateStatus status
    ) {
        Gate gate = new Gate();
        gate.setGateId(gateId);
        gate.setZoneId(zoneId);
        gate.setCode("GATE");
        gate.setName("Gate");
        gate.setStatus(status);
        return gate;
    }

    private Zone zone(UUID zoneId, UUID parkingLotId) {
        Zone zone = new Zone();
        zone.setZoneId(zoneId);
        zone.setParkingLotId(parkingLotId);
        zone.setStatus(ZoneStatus.ACTIVE);
        return zone;
    }

    private void stubStaffing(UUID parkingLotId, int... laneCounts) {
        UUID zoneId = UUID.randomUUID();
        Zone zone = zone(zoneId, parkingLotId);
        when(zonePortOut.findAll(parkingLotId, null, ZoneStatus.ACTIVE, null)).thenReturn(List.of(zone));
        List<Gate> activeGates = new ArrayList<>();
        for (int count : laneCounts) {
            UUID gateId = UUID.randomUUID();
            activeGates.add(gate(gateId, zoneId, GateStatus.ACTIVE));
            List<Lane> lanes = new ArrayList<>();
            for (int index = 0; index < count; index++) {
                Lane lane = new Lane();
                lane.setLaneId(UUID.randomUUID());
                lane.setGateId(gateId);
                lane.setStatus(LaneStatus.ACTIVE);
                lanes.add(lane);
            }
            when(lanePortOut.findAll(gateId, null, LaneStatus.ACTIVE, null)).thenReturn(lanes);
        }
        when(gatePortOut.findAll(zoneId, GateStatus.ACTIVE, null)).thenReturn(activeGates);
    }

    private CurrentAccountAccess managerAccess(UUID accountId) {
        return new CurrentAccountAccess(
                accountId,
                "manager-subject",
                "manager",
                "manager@example.com",
                UUID.randomUUID(),
                "PARKING_MANAGER",
                AccountStatus.ACTIVE,
                EmployeeStatus.ACTIVE,
                Set.of("SHIFT_UPDATE_ALL")
        );
    }

    private LocalDate nextMonday() {
        return LocalDate.now(DateTimeUtils.VIETNAM_ZONE)
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }
}
