import { ListExportButton, exportEq } from "@/shared/export/ListExportButton";
import { useConfirmDialog } from "@/hooks/useConfirmDialog";
import { getEnumLabel } from "@/shared/utils/enumLabels";
import { getRoleLabel } from "@/shared/utils/accountStatus";
import { useCallback, useEffect, useMemo, useState } from "react";
import type { FormEvent } from "react";
import { useSearchParams } from "react-router-dom";

import { Badge, Button, Card, EntityAvatar, Modal, SelectMenu, useToast } from "@/components/ui";
import { ParkingLotManagersPanel } from "@/features/employees/components/ParkingLotManagersPanel";
import { ShiftConfigurationPanel } from "@/features/employees/components/ShiftConfigurationPanel";
import { getEmployees, type EmployeeApiResponse } from "@/features/employees/api/employeesApi";
import { getGates as getTopologyGates, getZones } from "@/features/parking/api/parkingTopologyApi";
import {
  assignEmployeeToParkingLot,
  autoAssignWorkScheduleWeek,
  approveShiftDraft,
  approveWorkScheduleWeek,
  createShiftDraft,
  createShiftAssignment,
  deleteShiftAssignment,
  generateDraftWorkScheduleWeek,
  getEmployeeRosterRules,
  getEmployeeParkingLotAssignments,
  getParkingLots,
  getMyShiftAssignments,
  openShift,
  type EmployeeShiftScheduleResponse,
  getShiftAssignments,
  getShiftTemplates,
  getShifts,
  replaceShiftAssignment,
  swapShiftAssignments,
  transferEmployeeToParkingLot,
  type EmployeeParkingLotAssignmentApiResponse,
  type EmployeeRosterRuleApiResponse,
  type EmployeeParkingLotAssignmentTypeApi,
  type GateApiResponse,
  type ParkingLotApiResponse,
  type ShiftApiResponse,
  type ShiftAssignmentApiResponse,
  type ShiftStatusApi,
  type ShiftTemplateApiResponse,
  type ShiftTypeApi,
  type WeeklyAutoAssignmentResult,
} from "@/features/employees/api/shiftsApi";
import { cn } from "@/lib/cn";
import { todayApplicationIsoDate } from "@/shared/time/applicationTime";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";

type DrawerPhase = "opening" | "open" | "closing";
type ShiftWorkspace = "schedule" | "parkingAssignments" | "templates" | "rules";

const dayOffLabels: Record<string, string> = {
  MONDAY: "thứ hai", TUESDAY: "thứ ba", WEDNESDAY: "thứ tư",
  THURSDAY: "thứ năm", FRIDAY: "thứ sáu", SATURDAY: "thứ bảy", SUNDAY: "chủ nhật",
};

type ShiftAssignmentView = {
  assignmentId: string;
  employeeId: string;
  employeeName: string;
  gateId?: string | null;
  gateName: string;
  gateOperational: boolean;
  initials: string;
  role: string;
  status: string;
};

type ShiftCell = {
  assigned: number;
  assignments: ShiftAssignmentView[];
  inactiveGateAssignments: number;
  capacity: number;
  code: string;
  name: string;
  dayIndex: number;
  endTime: string;
  id: string;
  isPlaceholder: boolean;
  lotName: string;
  parkingLotId: string;
  openingCash: string;
  closingCash: string;
  shiftDate: string;
  startTime: string;
  status: ShiftStatusApi;
  type: ShiftTypeApi;
};

type ScopedGate = GateApiResponse & { parkingLotId: string; zoneStatus: string };

const DRAWER_ANIMATION_MS = 280;

const statusOptions = [
  { label: "Tất cả", value: "all" },
  { label: "Nháp", value: "DRAFT" },
  { label: "Đã lên lịch", value: "SCHEDULED" },
  { label: "Đang mở", value: "OPEN" },
  { label: "Đã đóng", value: "CLOSED" },
  { label: "Đã hủy", value: "CANCELLED" },
];

const shiftTypeOptions = [
  { label: "Tất cả", value: "all" },
  { label: "Ca sáng", value: "MORNING" },
  { label: "Ca chiều", value: "AFTERNOON" },
  { label: "Ca đêm", value: "NIGHT" },
];

const statusLabels: Record<ShiftStatusApi, string> = {
  CANCELLED: "Đã hủy",
  CLOSED: "Đã đóng",
  DRAFT: "Nháp",
  OPEN: "Đang mở",
  SCHEDULED: "Đã lên lịch",
};

const shiftTypeLabels: Record<ShiftTypeApi, string> = {
  AFTERNOON: "Ca chiều",
  MORNING: "Ca sáng",
  NIGHT: "Ca đêm",
};

function pad(value: number) {
  return `${value}`.padStart(2, "0");
}

function toIsoDate(date: Date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

function parseIsoDate(value: string) {
  const [year, month, day] = value.split("-").map(Number);
  return new Date(year, month - 1, day);
}

function startOfWeek(date: Date) {
  const result = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  const day = result.getDay();
  const diff = day === 0 ? -6 : 1 - day;
  result.setDate(result.getDate() + diff);
  return result;
}

function addDays(date: Date, amount: number) {
  const result = new Date(date);
  result.setDate(result.getDate() + amount);
  return result;
}

function addWeeks(date: Date, amount: number) {
  return addDays(date, amount * 7);
}

function formatDate(value: string) {
  return new Intl.DateTimeFormat("vi-VN", { day: "2-digit", month: "2-digit" }).format(parseIsoDate(value));
}

function formatFullDate(value: string) {
  return new Intl.DateTimeFormat("vi-VN").format(parseIsoDate(value));
}

function formatDateTime(value?: string | null) {
  if (!value) return "Không giới hạn";
  return new Intl.DateTimeFormat("vi-VN", {
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    month: "2-digit",
    year: "numeric",
  }).format(new Date(value));
}

function formatShiftClock(value: string) {
  if (!value) return "";
  return new Intl.DateTimeFormat("vi-VN", {
    hour: "2-digit", minute: "2-digit", timeZone: "Asia/Ho_Chi_Minh",
  }).format(new Date(value));
}

function formatMoney(value?: string | number | null) {
  const amount = Number(value ?? 0);
  return new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 0, style: "currency", currency: "VND" }).format(Number.isFinite(amount) ? amount : 0);
}

function getEmployeeName(employee?: EmployeeApiResponse) {
  return employee?.userProfile?.fullName ?? employee?.employeeCode ?? "Chưa rõ nhân viên";
}

function getInitials(name: string) {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(-2)
    .map((part) => part[0]?.toUpperCase())
    .join("") || "NV";
}

function shortCode(prefix: string, id?: string | null) {
  return id ? `${prefix}-${id.slice(0, 8).toUpperCase()}` : "Chưa có";
}

function buildMap<T extends Record<K, string>, K extends keyof T>(items: T[], key: K) {
  return new Map(items.map((item) => [item[key], item]));
}

function statusTone(status: ShiftStatusApi) {
  if (status === "SCHEDULED") return "primary";
  if (status === "OPEN") return "success";
  if (status === "DRAFT") return "warning";
  if (status === "CANCELLED") return "danger";
  return "neutral";
}

function statusClassName(status: ShiftStatusApi) {
  if (status === "SCHEDULED") return "tw-bg-brand-50 tw-text-vm-primary";
  if (status === "OPEN") return "tw-bg-emerald-50 tw-text-emerald-700";
  if (status === "DRAFT") return "tw-bg-orange-50 tw-text-orange-600";
  if (status === "CANCELLED") return "tw-bg-red-50 tw-text-red-600";
  return "tw-bg-vm-slate-50 tw-text-vm-slate-700";
}

function toAssignmentView(
  assignment: ShiftAssignmentApiResponse,
  employeeMap: Map<string, EmployeeApiResponse>,
  gateMap: Map<string, ScopedGate>,
): ShiftAssignmentView {
  const employee = employeeMap.get(assignment.employeeId);
  const name = getEmployeeName(employee);
  const gate = assignment.gateId ? gateMap.get(assignment.gateId) : undefined;

  return {
    assignmentId: assignment.shiftAssignmentId,
    employeeId: assignment.employeeId,
    employeeName: name,
    gateId: assignment.gateId,
    gateName: gate?.name ?? gate?.code ?? shortCode("Cổng", assignment.gateId),
    gateOperational: !gate || (gate.status === "ACTIVE" && gate.zoneStatus === "ACTIVE"),
    initials: getInitials(name),
    role: employee?.jobTitle ?? "Nhân viên ca trực",
    status: assignment.status,
  };
}

function buildShiftCells({
  assignments,
  employees,
  gates,
  parkingLots,
  shifts,
  weekStartDate,
}: {
  assignments: ShiftAssignmentApiResponse[];
  employees: EmployeeApiResponse[];
  gates: ScopedGate[];
  parkingLots: ParkingLotApiResponse[];
  shifts: ShiftApiResponse[];
  weekStartDate: string;
}) {
  const employeeMap = buildMap(employees, "employeeId");
  const gateMap = buildMap(gates, "gateId");
  const lotMap = buildMap(parkingLots, "parkingLotId");
  const assignmentsByShift = new Map<string, ShiftAssignmentView[]>();

  assignments.forEach((assignment) => {
    const next = assignmentsByShift.get(assignment.shiftId) ?? [];
    next.push(toAssignmentView(assignment, employeeMap, gateMap));
    assignmentsByShift.set(assignment.shiftId, next);
  });

  const dayIndexes = new Map(Array.from({ length: 7 }, (_, index) => [
    toIsoDate(addDays(parseIsoDate(weekStartDate), index)), index,
  ]));

  return shifts.map((shift) => {
    const shiftAssignments = assignmentsByShift.get(shift.shiftId) ?? [];
    const currentAssignments = shiftAssignments.filter((assignment) => assignment.status !== "REMOVED");
    const checkCurrentGate = shift.status !== "CLOSED" && shift.status !== "CANCELLED";
    return {
      assigned: currentAssignments.filter((assignment) => !checkCurrentGate || assignment.gateOperational).length,
      assignments: shiftAssignments,
      inactiveGateAssignments: checkCurrentGate
        ? currentAssignments.filter((assignment) => !assignment.gateOperational).length : 0,
      capacity: shift.targetStaffCount,
      closingCash: formatMoney(shift.closingCash),
      code: shift.shiftCode,
      name: shift.name || shift.shiftCode,
      dayIndex: dayIndexes.get(shift.shiftDate) ?? -1,
      endTime: shift.endTime ?? "",
      id: shift.shiftId,
      isPlaceholder: false,
      lotName: lotMap.get(shift.parkingLotId)?.name ?? shortCode("Bãi", shift.parkingLotId),
      parkingLotId: shift.parkingLotId,
      openingCash: formatMoney(shift.openingCash),
      shiftDate: shift.shiftDate,
      startTime: shift.startTime ?? "",
      status: shift.status,
      type: shift.shiftType,
    } satisfies ShiftCell;
  });
}

function ShiftMetricCard({
  icon,
  label,
  tone,
  value,
}: {
  icon: string;
  label: string;
  tone: "blue" | "green" | "orange" | "red";
  value: string;
}) {
  const toneClassName = {
    blue: "tw-bg-brand-50 tw-text-vm-primary",
    green: "tw-bg-emerald-50 tw-text-emerald-600",
    orange: "tw-bg-orange-50 tw-text-orange-500",
    red: "tw-bg-red-50 tw-text-red-500",
  }[tone];

  return (
    <Card className="tw-min-h-[104px] tw-p-4">
      <div className="tw-flex tw-items-center tw-gap-4">
        <span className={cn("tw-inline-flex tw-h-14 tw-w-14 tw-flex-shrink-0 tw-items-center tw-justify-center tw-rounded-full tw-text-[1.28rem]", toneClassName)}>
          <i className={icon} />
        </span>
        <div className="tw-min-w-0">
          <p className="tw-m-0 tw-text-[0.88rem] tw-font-extrabold tw-text-vm-slate-700">{label}</p>
          <strong className="tw-mt-2 tw-block tw-text-[1.8rem] tw-font-extrabold tw-leading-none tw-text-vm-slate-900">{value}</strong>
        </div>
      </div>
    </Card>
  );
}

function ShiftCard({ shift, selected, onSelect }: { shift: ShiftCell; selected: boolean; onSelect: () => void }) {
  const isMissing = !shift.isPlaceholder && shift.assigned < shift.capacity;
  const missingCount = Math.max(shift.capacity - shift.assigned, 0);
  const currentAssignments = shift.assignments.filter((assignment) => assignment.status !== "REMOVED");
  const assignedGateNames = [...new Set(currentAssignments.map((assignment) => assignment.gateName))];
  const assignmentLabel = shift.isPlaceholder
    ? "Chưa tạo"
    : shift.inactiveGateAssignments > 0
      ? `Có ${shift.inactiveGateAssignments} phân công tại cổng ngưng hoạt động`
    : shift.assigned === 0
      ? `Chưa phân công (thiếu ${missingCount})`
    : isMissing
      ? `Còn thiếu ${missingCount}`
      : "Đủ nhân sự";

  return (
    <button
      className={cn(
        "tw-flex tw-h-full tw-min-h-[126px] tw-w-full tw-flex-col tw-rounded-vm-md tw-border tw-border-solid tw-bg-white tw-p-3 tw-text-left tw-transition hover:tw-border-brand-100 hover:tw-bg-brand-50/30",
        selected ? "tw-border-vm-primary tw-shadow-[0_0_0_3px_rgba(37,99,235,0.1)]" : "tw-border-vm-slate-100",
        shift.isPlaceholder ? "tw-bg-vm-slate-25 tw-opacity-80" : "",
      )}
      type="button"
      onClick={onSelect}
    >
      <Badge tone={statusTone(shift.status)} className="tw-w-fit tw-rounded-full tw-px-2 tw-py-0.5 tw-text-[0.62rem]">
        {statusLabels[shift.status]}
      </Badge>
      <span className="tw-mt-2 tw-text-[0.75rem] tw-font-bold tw-text-vm-slate-700">{formatShiftClock(shift.startTime)} – {formatShiftClock(shift.endTime)}</span>
      <div className="tw-mt-3 tw-rounded-vm-md tw-bg-vm-slate-25 tw-px-2.5 tw-py-2">
        <strong className={cn("tw-block tw-text-[0.82rem] tw-font-extrabold", shift.inactiveGateAssignments > 0 ? "tw-text-red-600" : isMissing ? "tw-text-orange-600" : "tw-text-emerald-700")}>
          {assignmentLabel}
        </strong>
        <span className="tw-mt-1 tw-block tw-text-[0.74rem] tw-font-bold tw-text-vm-slate-700">{shift.name}</span>
        <small className="tw-mt-0.5 tw-block tw-text-[0.68rem] tw-font-semibold tw-text-vm-slate-500">
          {shift.code}
        </small>
      </div>
      <div className="tw-mt-3 tw-flex tw-items-center tw-gap-2 tw-rounded-vm-sm tw-bg-brand-50 tw-px-2 tw-py-1.5 tw-text-[0.7rem] tw-font-extrabold tw-text-vm-primary">
        <i className="far fa-calendar-check" />
        {assignedGateNames.length ? `Cổng: ${assignedGateNames.join(", ")}` : "Chưa phân công nhân viên/cổng"}
      </div>
      <div className="tw-mt-auto tw-flex tw-items-center tw-gap-2 tw-text-[0.78rem] tw-font-extrabold">
        <i className="far fa-user tw-text-vm-slate-500" />
        <span className={isMissing ? "tw-text-red-500" : "tw-text-vm-slate-900"}>{shift.assigned}</span>
        <span className="tw-text-vm-slate-500">/ {shift.capacity}</span>
      </div>
    </button>
  );
}

function WeeklyScheduleBoard({
  days,
  onSelectShift,
  selectedShiftId,
  shifts,
}: {
  days: Array<{ date: string; label: string }>;
  onSelectShift: (shift: ShiftCell) => void;
  selectedShiftId: string | null;
  shifts: ShiftCell[];
}) {
  const shiftsByDay = days.map((_, index) => shifts.filter((item) => item.dayIndex === index)
    .sort((first, second) => first.startTime.localeCompare(second.startTime)));
  const rowCount = Math.max(1, ...shiftsByDay.map((dayShifts) => dayShifts.length));

  return (
    <Card className="tw-overflow-hidden">
      <div className="tw-overflow-x-auto tw-[scrollbar-width:none] tw-[-ms-overflow-style:none] [&::-webkit-scrollbar]:tw-hidden">
        <div className="tw-min-w-[920px]">
          <div className="tw-grid tw-grid-cols-7 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100">
            {days.map((day) => (
              <div className="tw-flex tw-min-h-[66px] tw-flex-col tw-items-center tw-justify-center tw-border-0 tw-border-r tw-border-solid tw-border-vm-slate-100 last:tw-border-r-0" key={day.date}>
                <strong className="tw-text-[0.9rem] tw-font-extrabold tw-text-vm-slate-900">{day.label}</strong>
                <span className="tw-text-[0.76rem] tw-font-semibold tw-text-vm-slate-500">{formatDate(day.date)}</span>
              </div>
            ))}
          </div>

          <div className="tw-grid tw-grid-cols-7">
            {Array.from({ length: rowCount }, (_, rowIndex) => days.map((day, dayIndex) => {
              const shift = shiftsByDay[dayIndex][rowIndex];
              return (
                <div
                  className={cn(
                    "tw-flex tw-min-w-0 tw-flex-col tw-border-0 tw-border-solid tw-border-vm-slate-100 tw-px-2.5 tw-pt-2.5",
                    dayIndex < 6 ? "tw-border-r" : "",
                    rowIndex === rowCount - 1 ? "tw-pb-2.5" : "",
                  )}
                  key={`${day.date}-${rowIndex}`}
                >
                  {shift ? <ShiftCard shift={shift} selected={selectedShiftId === shift.id} onSelect={() => onSelectShift(shift)} />
                    : rowIndex === 0 && shiftsByDay[dayIndex].length === 0
                      ? <span className="tw-w-full tw-py-4 tw-text-center tw-text-xs tw-text-vm-slate-500">Chưa có ca</span>
                      : null}
                </div>
              );
            }))}
          </div>
        </div>
      </div>
      <div className="tw-m-4 tw-flex tw-w-fit tw-flex-wrap tw-gap-7 tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-4 tw-py-3">
        {[
          ["Nháp", "tw-bg-orange-500"],
          ["Đã lên lịch", "tw-bg-vm-primary"],
          ["Đang mở", "tw-bg-emerald-600"],
          ["Đã đóng", "tw-bg-vm-slate-500"],
          ["Đã hủy", "tw-bg-red-500"],
        ].map(([label, color]) => (
          <span className="tw-inline-flex tw-items-center tw-gap-2 tw-text-[0.72rem] tw-font-extrabold tw-text-vm-slate-700" key={label}>
            <span className={cn("tw-h-2.5 tw-w-2.5 tw-rounded-full", color)} />
            {label}
          </span>
        ))}
      </div>
    </Card>
  );
}

function WeekSummaryPanel({ shifts }: { shifts: ShiftCell[] }) {
  const realShifts = shifts.filter((shift) => !shift.isPlaceholder);
  const totalCapacity = realShifts.reduce((total, shift) => total + shift.capacity, 0);
  const totalAssigned = realShifts.reduce((total, shift) => total + shift.assigned, 0);
  const assignmentPercent = totalCapacity ? Math.round((totalAssigned / totalCapacity) * 100) : 0;
  const missingShifts = realShifts.filter((shift) => shift.assigned < shift.capacity).length;

  return (
    <aside className="tw-mt-4 tw-grid tw-grid-cols-[0.85fr_1.2fr] tw-gap-4 max-[1024px]:tw-grid-cols-1">
      <Card className="tw-p-4">
        <h2 className="tw-m-0 tw-text-[1.02rem] tw-font-extrabold tw-text-vm-slate-900">Tổng quan tuần</h2>
        <div className="tw-mt-4 tw-flex tw-items-center tw-gap-5">
          <div className="tw-relative tw-flex tw-h-[106px] tw-w-[106px] tw-flex-shrink-0 tw-items-center tw-justify-center tw-rounded-full" style={{ background: `conic-gradient(#2563EB 0 ${assignmentPercent}%, #E2E8F0 ${assignmentPercent}% 100%)` }}>
            <div className="tw-flex tw-h-[72px] tw-w-[72px] tw-flex-col tw-items-center tw-justify-center tw-rounded-full tw-bg-white">
              <strong className="tw-text-[1.28rem] tw-font-extrabold tw-text-vm-slate-900">{assignmentPercent}%</strong>
              <span className="tw-text-[0.62rem] tw-font-extrabold tw-text-vm-slate-700">đã phân công</span>
            </div>
          </div>
          <div className="tw-grid tw-flex-1 tw-gap-3">
            {[
              ["Tổng ca", `${realShifts.length}`, "tw-bg-vm-primary"],
              ["Nhân sự đã gán", `${totalAssigned}`, "tw-bg-emerald-500"],
              ["Ca thiếu người", `${missingShifts}`, "tw-bg-red-500"],
              ["Ca đang mở", `${realShifts.filter((shift) => shift.status === "OPEN").length}`, "tw-bg-orange-500"],
            ].map(([label, value, color]) => (
              <div className="tw-flex tw-items-center tw-justify-between tw-gap-3" key={label}>
                <span className="tw-inline-flex tw-items-center tw-gap-2 tw-text-[0.76rem] tw-font-semibold tw-text-vm-slate-700">
                  <span className={cn("tw-h-2 tw-w-2 tw-rounded-full", color)} />
                  {label}
                </span>
                <strong className="tw-text-[0.88rem] tw-font-extrabold tw-text-vm-slate-900">{value}</strong>
              </div>
            ))}
          </div>
        </div>
      </Card>

      <Card className="tw-p-4">
        <h3 className="tw-m-0 tw-text-[1.02rem] tw-font-extrabold tw-text-vm-slate-900">Cảnh báo</h3>
        <div className="tw-mt-4 tw-grid tw-gap-3">
          {missingShifts ? (
            realShifts.filter((shift) => shift.assigned < shift.capacity).slice(0, 4).map((shift) => (
              <div className="tw-flex tw-gap-3" key={shift.id}>
                <i className="fas fa-exclamation-triangle tw-mt-0.5 tw-text-orange-500" />
                <p className="tw-m-0 tw-text-[0.76rem] tw-font-semibold tw-leading-5 tw-text-vm-slate-700">
                  {shiftTypeLabels[shift.type]} ngày {formatFullDate(shift.shiftDate)} còn thiếu {shift.capacity - shift.assigned} nhân sự.
                </p>
              </div>
            ))
          ) : (
            <div className="tw-flex tw-gap-3">
              <i className="far fa-check-circle tw-mt-0.5 tw-text-emerald-500" />
              <p className="tw-m-0 tw-text-[0.76rem] tw-font-semibold tw-leading-5 tw-text-vm-slate-700">Không có ca thiếu nhân sự trong dữ liệu tuần này.</p>
            </div>
          )}
        </div>
      </Card>
    </aside>
  );
}

function ShiftDetailDrawer({
  allShifts,
  employees,
  gates,
  gateLoadError,
  isOpen,
  onChanged,
  onClose,
  shift,
}: {
  allShifts: ShiftCell[];
  employees: EmployeeApiResponse[];
  gates: ScopedGate[];
  gateLoadError: string;
  isOpen: boolean;
  onChanged: () => Promise<void> | void;
  onClose: () => void;
  shift: ShiftCell | null;
}) {
  const { user } = useAuth();
  const canCreateAssignment = hasAnyPermission(user, ["SHIFT_ASSIGNMENT_CREATE_ALL"]);
  const canUpdateAssignment = hasAnyPermission(user, ["SHIFT_ASSIGNMENT_UPDATE_ALL"]);
  const canDeleteAssignment = hasAnyPermission(user, ["SHIFT_ASSIGNMENT_DELETE_ALL"]);
  const toast = useToast();
  const [isRendered, setIsRendered] = useState(isOpen);
  const [phase, setPhase] = useState<DrawerPhase>(isOpen ? "open" : "closing");
  const [assignmentAction, setAssignmentAction] = useState<"add" | "replace" | "swap">(canCreateAssignment ? "add" : "replace");
  useEffect(() => {
    if (assignmentAction === "add" && !canCreateAssignment && canUpdateAssignment) setAssignmentAction("replace");
    if (assignmentAction !== "add" && !canUpdateAssignment && canCreateAssignment) setAssignmentAction("add");
  }, [assignmentAction, canCreateAssignment, canUpdateAssignment]);
  const [selectedAssignmentId, setSelectedAssignmentId] = useState("");
  const [selectedEmployeeId, setSelectedEmployeeId] = useState("");
  const [selectedGateId, setSelectedGateId] = useState("");
  const [secondAssignmentId, setSecondAssignmentId] = useState("");
  const [actionReason, setActionReason] = useState("");
  const [actionError, setActionError] = useState("");
  const [savingAction, setSavingAction] = useState(false);

  const employeeOptions = useMemo(
    () => employees.map((employee) => ({ label: getEmployeeName(employee), value: employee.employeeId })),
    [employees],
  );
  const gateOptions = useMemo(
    () => gates.filter((gate) => gate.parkingLotId === shift?.parkingLotId && gate.status === "ACTIVE" && gate.zoneStatus === "ACTIVE")
      .map((gate) => ({ label: `${gate.code} - ${gate.name}`, value: gate.gateId })),
    [gates, shift?.parkingLotId],
  );
  const activeAssignments = useMemo(
    () => shift?.assignments.filter((assignment) => assignment.status !== "REMOVED") ?? [],
    [shift],
  );
  const currentAssignmentOptions = useMemo(
    () => activeAssignments.map((assignment) => ({ label: `${assignment.employeeName} - ${assignment.gateName}`, value: assignment.assignmentId })),
    [activeAssignments],
  );
  const allAssignmentOptions = useMemo(
    () => allShifts
      .filter((item) => !item.isPlaceholder)
      .flatMap((item) => item.assignments.filter((assignment) => assignment.status !== "REMOVED").map((assignment) => ({
        label: `${item.code} - ${assignment.employeeName}`,
        value: assignment.assignmentId,
      }))),
    [allShifts],
  );

  useEffect(() => {
    if (isOpen) {
      setIsRendered(true);
      setPhase("opening");
      const openTimer = window.setTimeout(() => setPhase("open"), DRAWER_ANIMATION_MS);
      return () => window.clearTimeout(openTimer);
    }

    if (!isRendered) return undefined;

    setPhase("closing");
    const closeTimer = window.setTimeout(() => setIsRendered(false), DRAWER_ANIMATION_MS);
    return () => window.clearTimeout(closeTimer);
  }, [isOpen, isRendered]);

  useEffect(() => {
    if (!isRendered) return undefined;

    const previousBodyOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") onClose();
    };

    window.addEventListener("keydown", handleKeyDown);
    return () => {
      document.body.style.overflow = previousBodyOverflow;
      window.removeEventListener("keydown", handleKeyDown);
    };
  }, [isRendered, onClose]);

  useEffect(() => {
    setActionError("");
    setSelectedAssignmentId(activeAssignments[0]?.assignmentId ?? "");
    setSelectedEmployeeId(employeeOptions[0]?.value ?? "");
    setSelectedGateId(gateOptions[0]?.value ?? "");
    setSecondAssignmentId(allAssignmentOptions.find((option) => option.value !== activeAssignments[0]?.assignmentId)?.value ?? "");
    setActionReason("");
  }, [activeAssignments, allAssignmentOptions, employeeOptions, gateOptions, shift]);

  async function handleAssignmentSubmit(event: FormEvent) {
    event.preventDefault();

    if (assignmentAction === "add" ? !canCreateAssignment : !canUpdateAssignment) return;
    if (!shift || shift.isPlaceholder) {
      setActionError("Chưa có ca trực để thao tác phân công.");
      return;
    }

    setActionError("");
    setSavingAction(true);

    try {
      if (assignmentAction === "add") {
        if (!selectedEmployeeId || !selectedGateId) {
          throw new Error("Vui lòng chọn nhân viên và cổng.");
        }

        await createShiftAssignment(shift.id, {
          employeeId: selectedEmployeeId,
          gateId: selectedGateId,
        });
        toast.success("Đã thêm phân công ca trực.");
      }

      if (assignmentAction === "replace") {
        if (!selectedAssignmentId || !selectedEmployeeId) {
          throw new Error("Vui lòng chọn phân công và nhân viên thay thế.");
        }

        await replaceShiftAssignment(selectedAssignmentId, {
          reason: actionReason || null,
          replacementEmployeeId: selectedEmployeeId,
        });
        toast.success("Đã thay nhân viên trong ca.");
      }

      if (assignmentAction === "swap") {
        if (!selectedAssignmentId || !secondAssignmentId || selectedAssignmentId === secondAssignmentId) {
          throw new Error("Vui lòng chọn hai phân công khác nhau để đổi ca.");
        }

        await swapShiftAssignments({
          firstAssignmentId: selectedAssignmentId,
          reason: actionReason || null,
          secondAssignmentId,
        });
        toast.success("Đã đổi ca trực.");
      }

      await onChanged();
    } catch (error) {
      setActionError(error instanceof Error ? error.message : "Không thể thực hiện thao tác phân công.");
    } finally {
      setSavingAction(false);
    }
  }

  async function handleDeleteAssignment(assignmentId: string) {
    if (!canDeleteAssignment) return;
    setActionError("");
    setSavingAction(true);

    try {
      await deleteShiftAssignment(assignmentId);
      toast.success("Đã xóa phân công.");
      await onChanged();
    } catch (error) {
      setActionError(error instanceof Error ? error.message : "Không thể xóa phân công.");
    } finally {
      setSavingAction(false);
    }
  }

  if (!isRendered || !shift) return null;

  return (
    <div className="tw-fixed tw-inset-0 tw-z-[2200] tw-isolate tw-flex tw-justify-end" role="dialog" aria-modal="true" aria-labelledby="shift-detail-drawer-title">
      <button
        type="button"
        aria-label="Đóng chi tiết ca trực"
        className={cn("tw-absolute tw-inset-0 tw-border-0 tw-bg-transparent tw-p-0 tw-will-change-opacity", phase === "opening" ? "tw-animate-vm-drawer-backdrop-in" : "", phase === "closing" ? "tw-animate-vm-drawer-backdrop-out" : "")}
        onClick={onClose}
      />

      <aside
        className={cn(
          "tw-relative tw-z-[1] tw-flex tw-h-full tw-w-[min(100%,520px)] tw-transform-gpu tw-flex-col tw-border-0 tw-border-l tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-shadow-vm-drawer tw-will-change-transform [backface-visibility:hidden] max-[768px]:tw-w-full",
          phase === "opening" ? "tw-animate-vm-drawer-panel-in" : "",
          phase === "closing" ? "tw-animate-vm-drawer-panel-out" : "",
        )}
      >
        <header className="tw-flex tw-items-start tw-justify-between tw-gap-4 tw-px-6 tw-py-5">
          <h2 id="shift-detail-drawer-title" className="tw-m-0 tw-text-[1.28rem] tw-font-extrabold tw-text-vm-slate-900">Chi tiết ca trực</h2>
          <button className="tw-inline-flex tw-h-9 tw-w-9 tw-flex-shrink-0 tw-items-center tw-justify-center tw-rounded-vm-md tw-border-0 tw-bg-transparent tw-text-vm-slate-600 tw-transition hover:tw-bg-vm-slate-100 hover:tw-text-vm-slate-900 focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus" type="button" aria-label="Đóng" onClick={onClose}>
            <i className="fas fa-times" />
          </button>
        </header>

        <div className="tw-min-h-0 tw-flex-1 tw-overflow-y-auto tw-px-6 tw-pb-5 tw-pt-0 tw-[scrollbar-width:none] tw-[-ms-overflow-style:none] [&::-webkit-scrollbar]:tw-hidden">
          <section className="tw-flex tw-items-center tw-gap-4 tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-4">
            <span className="tw-inline-flex tw-h-12 tw-w-12 tw-flex-shrink-0 tw-items-center tw-justify-center tw-rounded-vm-md tw-bg-brand-50 tw-text-[1.1rem] tw-text-vm-primary">
              <i className="far fa-calendar-alt" />
            </span>
            <div className="tw-min-w-0 tw-flex-1">
              <div className="tw-flex tw-flex-wrap tw-items-center tw-gap-2">
                <strong className="tw-text-[1rem] tw-font-extrabold tw-text-vm-slate-900">{shift.name}</strong>
                <Badge tone={statusTone(shift.status)} className="tw-rounded-full tw-px-3">{statusLabels[shift.status]}</Badge>
              </div>
              <p className="tw-m-0 tw-mt-1 tw-text-[0.82rem] tw-font-semibold tw-text-vm-slate-500">{shift.code} · {formatFullDate(shift.shiftDate)}</p>
            </div>
          </section>

          <section className="tw-mt-5">
            <h3 className="tw-m-0 tw-text-[0.98rem] tw-font-extrabold tw-text-vm-slate-900">Thông tin ca</h3>
            <dl className="tw-m-0 tw-mt-4 tw-grid tw-grid-cols-2 tw-gap-x-10 tw-gap-y-4">
              {[
                ["Bãi xe", shift.lotName],
                ["Trạng thái", statusLabels[shift.status]],
                ["Thời gian", `${shift.startTime} - ${shift.endTime}`],
                ["Tiền đầu ca", shift.openingCash],
                ["Tiền cuối ca", shift.closingCash],
              ].map(([label, value]) => (
                <div key={label}>
                  <dt className="tw-text-[0.76rem] tw-font-extrabold tw-text-vm-slate-500">{label}</dt>
                  <dd className="tw-m-0 tw-mt-1 tw-text-[0.86rem] tw-font-bold tw-text-vm-slate-900">{value}</dd>
                </div>
              ))}
            </dl>
          </section>

          <section className="tw-mt-6">
            <h3 className="tw-m-0 tw-text-[0.98rem] tw-font-extrabold tw-text-vm-slate-900">Nhân sự hợp lệ ({shift.assigned}/{shift.capacity}){shift.inactiveGateAssignments ? ` · ${shift.inactiveGateAssignments} phân công ở cổng ngưng hoạt động` : ""}</h3>
            <div className="tw-mt-4 tw-grid tw-gap-3">
              {activeAssignments.length ? activeAssignments.map((employee) => (
                <div className="tw-flex tw-flex-wrap tw-items-center tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-3" key={employee.assignmentId}>
                  <EntityAvatar initials={employee.initials} size="md" tone="blue" />
                  <div className="tw-min-w-0 tw-flex-1">
                    <strong className="tw-block tw-text-[0.86rem] tw-font-extrabold tw-text-vm-slate-900">{employee.employeeName}</strong>
                    <small className="tw-text-[0.72rem] tw-font-semibold tw-text-vm-slate-500">{getRoleLabel(employee.role, employee.role)} · {employee.gateName}</small>
                  </div>
                  <Badge tone={employee.gateOperational || shift.status === "CLOSED" || shift.status === "CANCELLED" ? "success" : "danger"} className="tw-rounded-full tw-px-3">{employee.gateOperational || shift.status === "CLOSED" || shift.status === "CANCELLED" ? getEnumLabel("shiftAssignmentStatus", employee.status) : "Cổng/khu ngưng hoạt động"}</Badge>
                  {canDeleteAssignment ? <Button size="sm" variant="danger" disabled={savingAction} onClick={() => void handleDeleteAssignment(employee.assignmentId)}>
                    Xóa
                  </Button> : null}
                </div>
              )) : (
                <div className="tw-rounded-vm-md tw-border tw-border-dashed tw-border-vm-slate-200 tw-bg-vm-slate-25 tw-p-4 tw-text-center tw-text-[0.82rem] tw-font-bold tw-text-vm-slate-500">
                  Chưa có nhân sự phân công cho ca này.
                </div>
              )}
            </div>
          </section>

          {canCreateAssignment || canUpdateAssignment ? <section className="tw-mt-6">
            <h3 className="tw-m-0 tw-text-[0.98rem] tw-font-extrabold tw-text-vm-slate-900">Thao tác nhanh</h3>
            <form className="tw-mt-4 tw-grid tw-gap-3" onSubmit={(event) => void handleAssignmentSubmit(event)}>
              <div className="tw-grid tw-grid-cols-3 tw-gap-2">
                {[
                  ["add", "Thêm"],
                  ["replace", "Thay"],
                  ["swap", "Đổi ca"],
                ].filter(([value]) => value === "add" ? canCreateAssignment : canUpdateAssignment).map(([value, label]) => (
                  <button
                    className={cn(
                      "tw-h-9 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-700",
                      assignmentAction === value ? "tw-border-vm-primary tw-bg-brand-50 tw-text-vm-primary" : "",
                    )}
                    key={value}
                    type="button"
                    onClick={() => setAssignmentAction(value as "add" | "replace" | "swap")}
                  >
                    {label}
                  </button>
                ))}
              </div>

              {assignmentAction !== "add" ? (
                <SelectMenu
                  ariaLabel="Phân công hiện tại"
                  label="Phân công hiện tại"
                  disabled={!currentAssignmentOptions.length}
                  options={currentAssignmentOptions.length ? currentAssignmentOptions : [{ label: "Chưa có phân công", value: "" }]}
                  value={selectedAssignmentId}
                  onChange={setSelectedAssignmentId}
                />
              ) : null}

              {assignmentAction === "swap" ? (
                <SelectMenu
                  ariaLabel="Phân công đổi ca"
                  label="Phân công đổi ca"
                  disabled={!allAssignmentOptions.length}
                  options={allAssignmentOptions}
                  value={secondAssignmentId}
                  onChange={setSecondAssignmentId}
                />
              ) : (
                <SelectMenu
                  ariaLabel="Nhân viên"
                  label="Nhân viên"
                  disabled={!employeeOptions.length}
                  options={employeeOptions.length ? employeeOptions : [{ label: "Chưa có nhân viên", value: "" }]}
                  value={selectedEmployeeId}
                  onChange={setSelectedEmployeeId}
                />
              )}

              {assignmentAction === "add" ? (
                <>
                  <SelectMenu
                    ariaLabel="Cổng"
                    label="Cổng"
                    disabled={!gateOptions.length}
                    options={gateOptions.length ? gateOptions : [{ label: "Chưa có cổng hoạt động", value: "" }]}
                    value={selectedGateId}
                    onChange={setSelectedGateId}
                  />
                  {!gateOptions.length ? <p className="tw-m-0 tw-text-xs tw-text-amber-700">{gateLoadError || "Bãi của ca chưa có cổng đang hoạt động. Kiểm tra khu vực và cổng trong Bãi xe & thiết bị."}</p> : null}
                </>
              ) : null}

              {assignmentAction !== "add" ? (
                <textarea
                  className="tw-min-h-[76px] tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-3 tw-text-[0.86rem] tw-font-semibold tw-text-vm-slate-900 tw-outline-none focus:tw-border-brand-200 focus:tw-shadow-[0_0_0_3px_rgba(37,99,235,0.08)]"
                  placeholder="Lý do thay đổi"
                  value={actionReason}
                  onChange={(event) => setActionReason(event.target.value)}
                />
              ) : null}

              {actionError ? (
                <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-red-100 tw-bg-red-50 tw-p-3 tw-text-[0.78rem] tw-font-bold tw-text-red-600">{actionError}</div>
              ) : null}

              <Button disabled={shift.isPlaceholder || (assignmentAction === "add" ? !canCreateAssignment : !canUpdateAssignment)} loading={savingAction} type="submit">
                {savingAction ? "Đang lưu..." : assignmentAction === "add" ? "Thêm phân công" : assignmentAction === "replace" ? "Thay nhân viên" : "Đổi ca trực"}
              </Button>
            </form>
            <div className="tw-mt-4 tw-hidden tw-rounded-vm-md tw-border tw-border-solid tw-border-orange-100 tw-bg-orange-50 tw-p-3 tw-text-[0.8rem] tw-font-bold tw-text-orange-700">
              Mở ca, đóng ca, đổi nhân viên và swap ca cần form nhập liệu riêng theo payload backend. Màn này hiện đã gắn dữ liệu đọc, sinh lịch tuần và duyệt lịch tuần.
            </div>
          </section> : null}
        </div>

        <footer className="tw-grid tw-grid-cols-1 tw-gap-3 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-6 tw-py-4">
          <Button variant="secondary" onClick={onClose}>Đóng</Button>
        </footer>
      </aside>
    </div>
  );
}

const employeeParkingLotAssignmentTypeOptions: Array<{
  label: string;
  value: EmployeeParkingLotAssignmentTypeApi;
}> = [
  { label: "Bãi làm việc chính", value: "PRIMARY" },
  { label: "Hỗ trợ bãi", value: "SUPPORT" },
  { label: "Phân công tạm thời", value: "TEMPORARY" },
];

function EmployeeParkingLotAssignmentModal({
  employees,
  initialParkingLotId,
  onAssigned,
  onClose,
  open,
  parkingLots,
}: {
  employees: EmployeeApiResponse[];
  initialParkingLotId: string;
  onAssigned: () => Promise<void> | void;
  onClose: () => void;
  open: boolean;
  parkingLots: ParkingLotApiResponse[];
}) {
  const toast = useToast();
  const eligibleEmployees = useMemo(
    () => employees.filter((employee) => employee.roleCode === "EMPLOYEE"
      && employee.status === "ACTIVE"
      && employee.accountStatus === "ACTIVE"),
    [employees],
  );
  const activeParkingLots = useMemo(
    () => parkingLots.filter((parkingLot) => parkingLot.status === "ACTIVE"),
    [parkingLots],
  );
  const employeeOptions = useMemo(
    () => eligibleEmployees.map((employee) => ({
      label: `${getEmployeeName(employee)}${employee.employeeCode ? ` · ${employee.employeeCode}` : ""}`,
      value: employee.employeeId,
    })),
    [eligibleEmployees],
  );
  const parkingLotOptions = useMemo(
    () => activeParkingLots.map((parkingLot) => ({
      label: `${parkingLot.code} - ${parkingLot.name}`,
      value: parkingLot.parkingLotId,
    })),
    [activeParkingLots],
  );
  const [employeeId, setEmployeeId] = useState("");
  const [parkingLotId, setParkingLotId] = useState("");
  const [assignmentType, setAssignmentType] = useState<EmployeeParkingLotAssignmentTypeApi>("PRIMARY");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    if (!open) return;
    const preferredParkingLotId = initialParkingLotId !== "all"
      && activeParkingLots.some((parkingLot) => parkingLot.parkingLotId === initialParkingLotId)
      ? initialParkingLotId
      : activeParkingLots[0]?.parkingLotId ?? "";
    setEmployeeId(eligibleEmployees[0]?.employeeId ?? "");
    setParkingLotId(preferredParkingLotId);
    setAssignmentType("PRIMARY");
    setError("");
  }, [activeParkingLots, eligibleEmployees, initialParkingLotId, open]);

  async function handleAssign() {
    const parkingLot = activeParkingLots.find((item) => item.parkingLotId === parkingLotId);
    if (!employeeId || !parkingLot) {
      setError("Vui lòng chọn nhân viên và bãi xe đang hoạt động.");
      return;
    }

    setSaving(true);
    setError("");
    try {
      const response = await assignEmployeeToParkingLot(
        parkingLot.organizationId,
        parkingLot.parkingLotId,
        {
          assignmentType,
          effectiveFrom: null,
          effectiveTo: null,
          employeeId,
        },
      );
      toast.success(
        response.data.status === "ACTIVE"
          ? "Nhân viên đã được phân công và quyền truy cập đang được đồng bộ."
          : "Đã ghi nhận lịch phân công nhân viên.",
        "Phân công thành công",
      );
      await onAssigned();
      onClose();
    } catch (assignmentError) {
      setError(assignmentError instanceof Error
        ? assignmentError.message
        : "Không thể phân công nhân viên vào bãi xe.");
    } finally {
      setSaving(false);
    }
  }

  const noEligibleEmployees = employeeOptions.length === 0;
  const noActiveParkingLots = parkingLotOptions.length === 0;

  return (
    <Modal
      actions={(
        <div className="tw-flex tw-justify-end tw-gap-2">
          <Button variant="secondary" disabled={saving} onClick={onClose}>Hủy</Button>
          <Button
            disabled={saving || noEligibleEmployees || noActiveParkingLots}
            loading={saving}
            onClick={() => void handleAssign()}
          >
            {saving ? "Đang phân công..." : "Phân công vào bãi"}
          </Button>
        </div>
      )}
      description="Chọn Employee đã được duyệt và bãi xe thuộc phạm vi đối tác. Phân công có hiệu lực ngay."
      onClose={() => { if (!saving) onClose(); }}
      open={open}
      title="Phân công nhân viên vào bãi"
    >
      <div className="tw-grid tw-gap-4">
        <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-brand-100 tw-bg-brand-50 tw-p-3 tw-text-[0.8rem] tw-font-semibold tw-leading-5 tw-text-vm-slate-700">
          <i className="fas fa-shield-alt tw-mr-2 tw-text-vm-primary" />
          Chỉ hiển thị nhân viên đang hoạt động cùng đối tác và các bãi đang hoạt động trong phạm vi quản lý.
        </div>

        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-700">Nhân viên</span>
          <SelectMenu
            ariaLabel="Nhân viên cần phân công"
            disabled={saving || noEligibleEmployees}
            options={employeeOptions.length ? employeeOptions : [{ label: "Không có nhân viên đang hoạt động phù hợp", value: "" }]}
            value={employeeId}
            onChange={setEmployeeId}
          />
        </label>

        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-700">Bãi xe</span>
          <SelectMenu
            ariaLabel="Bãi xe phân công"
            disabled={saving || noActiveParkingLots}
            options={parkingLotOptions.length ? parkingLotOptions : [{ label: "Không có bãi xe đang hoạt động trong phạm vi", value: "" }]}
            value={parkingLotId}
            onChange={setParkingLotId}
          />
        </label>

        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-700">Loại phân công</span>
          <SelectMenu
            ariaLabel="Loại phân công bãi xe"
            disabled={saving}
            options={employeeParkingLotAssignmentTypeOptions}
            value={assignmentType}
            onChange={(value) => setAssignmentType(value as EmployeeParkingLotAssignmentTypeApi)}
          />
        </label>

        {error ? (
          <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-red-100 tw-bg-red-50 tw-p-3 tw-text-[0.8rem] tw-font-bold tw-text-red-600">
            {error}
          </div>
        ) : null}
      </div>
    </Modal>
  );
}

const employeeParkingLotAssignmentStatusLabels: Record<string, string> = {
  ACTIVE: "Đang công tác",
  CANCELLED: "Đã hủy",
  ENDED: "Đã kết thúc",
  PENDING_REVIEW: "Chờ xem xét",
  SCHEDULED: "Sắp hiệu lực",
  SUSPENDED: "Tạm dừng",
};

const employeeParkingLotAssignmentTypeLabels: Record<EmployeeParkingLotAssignmentTypeApi, string> = {
  PRIMARY: "Bãi chính",
  SUPPORT: "Hỗ trợ",
  TEMPORARY: "Tạm thời",
};

function employeeParkingLotAssignmentStatusTone(status: string) {
  if (status === "ACTIVE") return "success" as const;
  if (status === "SCHEDULED" || status === "PENDING_REVIEW") return "warning" as const;
  if (status === "SUSPENDED" || status === "CANCELLED") return "danger" as const;
  return "neutral" as const;
}

function effectiveEmployeeParkingLotAssignmentStatus(
  assignment: EmployeeParkingLotAssignmentApiResponse,
): EmployeeParkingLotAssignmentApiResponse["status"] {
  if (!["ACTIVE", "SCHEDULED"].includes(assignment.status)) return assignment.status;
  const now = Date.now();
  if (new Date(assignment.effectiveFrom).getTime() > now) return "SCHEDULED";
  if (assignment.effectiveTo && new Date(assignment.effectiveTo).getTime() <= now) return "ENDED";
  return "ACTIVE";
}

function TransferEmployeeParkingLotModal({
  assignment,
  employees,
  onClose,
  onTransferred,
  parkingLots,
}: {
  assignment: EmployeeParkingLotAssignmentApiResponse | null;
  employees: EmployeeApiResponse[];
  onClose: () => void;
  onTransferred: () => Promise<void> | void;
  parkingLots: ParkingLotApiResponse[];
}) {
  const toast = useToast();
  const [targetParkingLotId, setTargetParkingLotId] = useState("");
  const [reason, setReason] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const employee = employees.find((item) => item.employeeId === assignment?.employeeId);
  const sourceParkingLot = parkingLots.find((item) => item.parkingLotId === assignment?.parkingLotId);
  const targetParkingLots = useMemo(
    () => parkingLots.filter((item) => item.status === "ACTIVE"
      && item.organizationId === assignment?.organizationId
      && item.parkingLotId !== assignment?.parkingLotId),
    [assignment?.organizationId, assignment?.parkingLotId, parkingLots],
  );

  useEffect(() => {
    if (!assignment) return;
    setTargetParkingLotId(targetParkingLots[0]?.parkingLotId ?? "");
    setReason("");
    setError("");
  }, [assignment, targetParkingLots]);

  async function handleTransfer() {
    if (!assignment || !targetParkingLotId || !reason.trim()) {
      setError("Vui lòng chọn bãi nhận công tác và nhập lý do điều chuyển.");
      return;
    }

    setSaving(true);
    setError("");
    try {
      await transferEmployeeToParkingLot(assignment.organizationId, {
        effectiveAt: null,
        employeeId: assignment.employeeId,
        reason: reason.trim(),
        sourceParkingLotId: assignment.parkingLotId,
        targetParkingLotId,
      });
      toast.success(
        "Nhân viên đã được chuyển sang bãi mới và quyền truy cập đang được đồng bộ.",
        "Chuyển công tác thành công",
      );
      await onTransferred();
      onClose();
    } catch (transferError) {
      setError(transferError instanceof Error ? transferError.message : "Không thể chuyển nhân viên sang bãi khác.");
    } finally {
      setSaving(false);
    }
  }

  return (
    <Modal
      actions={(
        <div className="tw-flex tw-justify-end tw-gap-2">
          <Button variant="secondary" disabled={saving} onClick={onClose}>Hủy</Button>
          <Button disabled={saving || targetParkingLots.length === 0} loading={saving} onClick={() => void handleTransfer()}>
            {saving ? "Đang chuyển..." : "Xác nhận chuyển công tác"}
          </Button>
        </div>
      )}
      description={`${getEmployeeName(employee)} · Từ ${sourceParkingLot?.name ?? "bãi hiện tại"} sang bãi mới trong cùng đối tác.`}
      onClose={() => { if (!saving) onClose(); }}
      open={Boolean(assignment)}
      title="Chuyển công tác sang bãi khác"
    >
      <div className="tw-grid tw-gap-4">
        <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-orange-100 tw-bg-orange-50 tw-p-3 tw-text-[0.8rem] tw-font-semibold tw-leading-5 tw-text-orange-800">
          Phân công tại bãi cũ sẽ kết thúc vào thời điểm hiệu lực. Một phân công chính tại bãi mới sẽ được tạo và quyền truy cập của Employee được đồng bộ lại.
        </div>

        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-700">Bãi nhận công tác</span>
          <SelectMenu
            ariaLabel="Bãi nhận công tác"
            disabled={saving || targetParkingLots.length === 0}
            options={targetParkingLots.length
              ? targetParkingLots.map((lot) => ({ label: `${lot.code} - ${lot.name}`, value: lot.parkingLotId }))
              : [{ label: "Không có bãi đang hoạt động khác của cùng đối tác", value: "" }]}
            value={targetParkingLotId}
            onChange={setTargetParkingLotId}
          />
        </label>

        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-700">Lý do điều chuyển</span>
          <textarea
            className="tw-min-h-24 tw-resize-y tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-3.5 tw-text-[0.88rem] tw-font-semibold tw-text-vm-slate-900 tw-outline-none focus:tw-border-brand-200"
            disabled={saving}
            maxLength={500}
            placeholder="Ví dụ: Bổ sung nhân sự vận hành cho bãi mới"
            value={reason}
            onChange={(event) => setReason(event.target.value)}
          />
        </label>

        {error ? (
          <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-red-100 tw-bg-red-50 tw-p-3 tw-text-[0.8rem] tw-font-bold tw-text-red-600">{error}</div>
        ) : null}
      </div>
    </Modal>
  );
}

function EmployeeParkingLotAssignmentsPanel({
  canReadManagers,
  canManageManagers,
  assignments,
  canTransfer,
  employees,
  loading,
  onChanged,
  onSelectedLotChange,
  parkingLots,
  selectedLot,
}: {
  canReadManagers: boolean;
  canManageManagers: boolean;
  assignments: EmployeeParkingLotAssignmentApiResponse[];
  canTransfer: boolean;
  employees: EmployeeApiResponse[];
  loading: boolean;
  onChanged: () => Promise<void> | void;
  onSelectedLotChange: (parkingLotId: string) => void;
  parkingLots: ParkingLotApiResponse[];
  selectedLot: string;
}) {
  const [statusFilter, setStatusFilter] = useState("CURRENT");
  const [keyword, setKeyword] = useState("");
  const [transferAssignment, setTransferAssignment] = useState<EmployeeParkingLotAssignmentApiResponse | null>(null);
  const employeeMap = useMemo(() => buildMap(employees, "employeeId"), [employees]);
  const parkingLotMap = useMemo(() => buildMap(parkingLots, "parkingLotId"), [parkingLots]);
  const normalizedKeyword = keyword.trim().toLocaleLowerCase("vi");
  const filteredAssignments = assignments.filter((assignment) => {
    const effectiveStatus = effectiveEmployeeParkingLotAssignmentStatus(assignment);
    if (selectedLot !== "all" && assignment.parkingLotId !== selectedLot) return false;
    if (statusFilter === "CURRENT" && !["ACTIVE", "SCHEDULED"].includes(effectiveStatus)) return false;
    if (statusFilter !== "all" && statusFilter !== "CURRENT" && effectiveStatus !== statusFilter) return false;
    if (!normalizedKeyword) return true;
    const employee = employeeMap.get(assignment.employeeId);
    const parkingLot = parkingLotMap.get(assignment.parkingLotId);
    return [getEmployeeName(employee), employee?.employeeCode, employee?.accountEmail, parkingLot?.name, parkingLot?.code]
      .filter(Boolean)
      .some((value) => String(value).toLocaleLowerCase("vi").includes(normalizedKeyword));
  });
  const scopedAssignments = assignments.filter(item => selectedLot === "all" || item.parkingLotId === selectedLot);
  const activeCount = scopedAssignments.filter((item) => effectiveEmployeeParkingLotAssignmentStatus(item) === "ACTIVE").length;
  const scheduledCount = scopedAssignments.filter((item) => effectiveEmployeeParkingLotAssignmentStatus(item) === "SCHEDULED").length;
  const historyCount = scopedAssignments.filter((item) => ["ENDED", "CANCELLED"].includes(effectiveEmployeeParkingLotAssignmentStatus(item))).length;

  return (
    <div className="tw-grid tw-gap-4">
      <div className="tw-grid tw-grid-cols-3 tw-gap-4 max-[820px]:tw-grid-cols-1">
        <ShiftMetricCard icon="fas fa-map-marker-alt" label="Nhân viên đang công tác" tone="green" value={`${activeCount}`} />
        <ShiftMetricCard icon="far fa-clock" label="Nhân viên sắp hiệu lực" tone="orange" value={`${scheduledCount}`} />
        <ShiftMetricCard icon="fas fa-history" label="Lịch sử công tác nhân viên" tone="blue" value={`${historyCount}`} />
      </div>

      <Card className="tw-p-4">
        <div className="tw-grid tw-items-end tw-grid-cols-[minmax(220px,1fr)_240px_220px] tw-gap-3 max-[960px]:tw-grid-cols-1">
          <label className="tw-flex tw-h-[42px] tw-items-center tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3.5 focus-within:tw-border-brand-200">
            <i className="fas fa-search tw-text-vm-slate-500" />
            <input
              className="tw-h-full tw-min-w-0 tw-flex-1 tw-border-0 tw-bg-transparent tw-text-[0.88rem] tw-font-semibold tw-outline-none"
              placeholder="Tìm quản lý, nhân viên hoặc bãi xe..."
              value={keyword}
              onChange={(event) => setKeyword(event.target.value)}
            />
          </label>
          <SelectMenu
            ariaLabel="Lọc theo bãi xe"
            label="Bãi xe"
            options={[
              { label: "Tất cả", value: "all" },
              ...parkingLots.map((lot) => ({ label: `${lot.code} - ${lot.name}`, value: lot.parkingLotId })),
            ]}
            value={selectedLot}
            onChange={onSelectedLotChange}
          />
          <SelectMenu
            ariaLabel="Lọc trạng thái phân công bãi xe"
            label="Trạng thái phân công"
            options={[
              { label: "Đang hiệu lực & sắp tới", value: "CURRENT" },
              { label: "Tất cả", value: "all" },
              { label: "Đang hiệu lực", value: "ACTIVE" },
              { label: "Sắp hiệu lực", value: "SCHEDULED" },
              { label: "Đã kết thúc", value: "ENDED" },
              { label: "Đã hủy", value: "CANCELLED" },
              ...(canReadManagers ? [{ label: "Chờ tiếp nhận quản lý", value: "PENDING_ACCEPTANCE" }] : []),
              { label: "Tạm dừng", value: "SUSPENDED" },
            ]}
            value={statusFilter}
            onChange={setStatusFilter}
          />
        </div>
      </Card>

      {canReadManagers ? <ParkingLotManagersPanel parkingLots={parkingLots} employees={employees}
        selectedLot={selectedLot} keyword={keyword} statusFilter={statusFilter}
        canManage={canManageManagers} loading={loading} /> : null}

      <Card className="tw-overflow-hidden tw-p-0">
        <div className="tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-px-5 tw-py-4">
          <h2 className="tw-m-0 tw-text-[1rem] tw-font-extrabold tw-text-vm-slate-900">Nhân viên công tác</h2>
          <p className="tw-m-0 tw-mt-1 tw-text-[0.8rem] tw-font-semibold tw-text-vm-slate-500">Theo dõi bãi đang công tác, lịch sắp hiệu lực và lịch sử điều chuyển của Employee.</p>
        </div>
        {loading ? (
          <div className="tw-p-8 tw-text-center tw-text-sm tw-font-semibold tw-text-vm-slate-500">Đang tải danh sách phân công...</div>
        ) : filteredAssignments.length === 0 ? (
          <div className="tw-p-8 tw-text-center">
            <i className="fas fa-user-tag tw-mb-3 tw-text-3xl tw-text-vm-slate-300" />
            <p className="tw-m-0 tw-text-sm tw-font-bold tw-text-vm-slate-600">Không có phân công phù hợp với bộ lọc.</p>
          </div>
        ) : (
          <div className="tw-overflow-x-auto">
            <table className="table tw-m-0 tw-min-w-[1080px] [&_td]:tw-border-0 [&_td]:tw-border-t [&_td]:tw-border-solid [&_td]:tw-border-vm-slate-100 [&_td]:tw-px-4 [&_td]:tw-py-3 [&_td]:tw-align-middle [&_thead_th]:tw-border-0 [&_thead_th]:tw-bg-vm-slate-25 [&_thead_th]:tw-px-4 [&_thead_th]:tw-py-3.5 [&_thead_th]:tw-text-left [&_thead_th]:tw-text-[0.78rem] [&_thead_th]:tw-font-black [&_thead_th]:tw-text-vm-slate-700">
              <thead>
                <tr>
                  <th>Nhân viên</th>
                  <th>Bãi công tác</th>
                  <th>Loại phân công</th>
                  <th>Hiệu lực</th>
                  <th>Trạng thái</th>
                  <th>Nguồn</th>
                  <th className="tw-text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {filteredAssignments.map((assignment) => {
                  const employee = employeeMap.get(assignment.employeeId);
                  const parkingLot = parkingLotMap.get(assignment.parkingLotId);
                  const effectiveStatus = effectiveEmployeeParkingLotAssignmentStatus(assignment);
                  return (
                    <tr key={assignment.assignmentId}>
                      <td>
                        <div className="tw-flex tw-items-center tw-gap-3">
                          <EntityAvatar initials={getInitials(getEmployeeName(employee))} size="sm" src={employee?.userProfile?.avatarUrl} />
                          <div>
                            <div className="tw-font-extrabold tw-text-vm-slate-900">{getEmployeeName(employee)}</div>
                            <div className="tw-mt-0.5 tw-text-[0.75rem] tw-font-semibold tw-text-vm-slate-500">{employee?.employeeCode ?? shortCode("EMP", assignment.employeeId)}</div>
                          </div>
                        </div>
                      </td>
                      <td>
                        <div className="tw-font-bold tw-text-vm-slate-900">{parkingLot?.name ?? "Bãi không còn trong danh mục"}</div>
                        <div className="tw-mt-0.5 tw-text-[0.75rem] tw-font-semibold tw-text-vm-slate-500">{parkingLot?.code ?? shortCode("LOT", assignment.parkingLotId)}</div>
                      </td>
                      <td><Badge tone="primary">{employeeParkingLotAssignmentTypeLabels[assignment.assignmentType]}</Badge></td>
                      <td>
                        <div className="tw-text-[0.8rem] tw-font-bold tw-text-vm-slate-700">Từ {formatDateTime(assignment.effectiveFrom)}</div>
                        <div className="tw-mt-1 tw-text-[0.75rem] tw-font-semibold tw-text-vm-slate-500">Đến {formatDateTime(assignment.effectiveTo)}</div>
                      </td>
                      <td><Badge tone={employeeParkingLotAssignmentStatusTone(effectiveStatus)}>{employeeParkingLotAssignmentStatusLabels[effectiveStatus] ?? "Chưa xác định"}</Badge></td>
                      <td className="tw-text-[0.8rem] tw-font-bold tw-text-vm-slate-600">{assignment.assignmentSource === "PARTNER" ? "Đối tác" : assignment.assignmentSource === "MANAGER" ? "Quản lý bãi" : "Chuyển đổi dữ liệu"}</td>
                      <td className="tw-text-right">
                        {canTransfer && effectiveStatus === "ACTIVE" ? (
                          <Button size="sm" variant="secondary" onClick={() => setTransferAssignment(assignment)}>
                            <i className="fas fa-exchange-alt" />
                            Chuyển công tác
                          </Button>
                        ) : <span className="tw-text-vm-slate-400">—</span>}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      <TransferEmployeeParkingLotModal
        assignment={transferAssignment}
        employees={employees}
        onClose={() => setTransferAssignment(null)}
        onTransferred={onChanged}
        parkingLots={parkingLots}
      />
    </div>
  );
}

export function ShiftSchedulePage() {
  const { confirm, confirmationDialog } = useConfirmDialog();
  const [searchParams] = useSearchParams();
  const requestedWorkspace = searchParams.get("workspace");
  const requestedParkingLotId = searchParams.get("parkingLotId")?.trim() ?? "";
  const requestedShiftId = searchParams.get("shiftId")?.trim() ?? "";
  const { user } = useAuth();
  const canCreateShifts = hasAnyPermission(user, ["SHIFT_CREATE_ALL"]);
  const canAutoAssignShifts = hasAnyPermission(user, ["SHIFT_ASSIGNMENT_CREATE_ALL"]);
  const canUpdateShifts = hasAnyPermission(user, ["SHIFT_UPDATE_ALL"]);
  const canOpenOwnShift = hasAnyPermission(user, ["SHIFT_OPEN_OWN"]);
  const canReadTemplates = hasAnyPermission(user, ["SHIFT_READ_ALL"]);
  const canReadRosterRules = hasAnyPermission(user, ["SHIFT_ASSIGNMENT_READ_ALL"]);
  const canReadAllAssignments = hasAnyPermission(user, ["SHIFT_ASSIGNMENT_READ_ALL"]);
  const canReadOwnAssignments = hasAnyPermission(user, ["SHIFT_ASSIGNMENT_READ_OWN"]);
  const canReadEmployeeParkingLotAssignments = hasAnyPermission(user, ["EMPLOYEE_READ_ALL"])
    && hasAnyPermission(user, ["PARKING_SCOPE_PARTNER"]);
  const canAssignEmployeeToParkingLot = hasAnyPermission(user, ["EMPLOYEE_UPDATE_ALL"])
    && hasAnyPermission(user, ["PARKING_SCOPE_PARTNER"]);
  const canTransferEmployeeParkingLot = canAssignEmployeeToParkingLot
    && hasAnyPermission(user, ["ORGANIZATION_MEMBERSHIP_MANAGE_ALL"]);
  const ownShiftView = !canReadAllAssignments && canReadOwnAssignments;
  const toast = useToast();
  const [ownSchedule, setOwnSchedule] = useState<EmployeeShiftScheduleResponse[]>([]);
  const [openingShift, setOpeningShift] = useState<EmployeeShiftScheduleResponse | null>(null);
  const [openingCash, setOpeningCash] = useState("0");
  const [openingNote, setOpeningNote] = useState("");
  const [parkingLots, setParkingLots] = useState<ParkingLotApiResponse[]>([]);
  const [gates, setGates] = useState<ScopedGate[]>([]);
  const [gateLoadError, setGateLoadError] = useState("");
  const [employees, setEmployees] = useState<EmployeeApiResponse[]>([]);
  const [shifts, setShifts] = useState<ShiftApiResponse[]>([]);
  const [assignments, setAssignments] = useState<ShiftAssignmentApiResponse[]>([]);
  const [shiftTemplates, setShiftTemplates] = useState<ShiftTemplateApiResponse[]>([]);
  const [rosterRules, setRosterRules] = useState<EmployeeRosterRuleApiResponse[]>([]);
  const [employeeParkingLotAssignments, setEmployeeParkingLotAssignments] = useState<EmployeeParkingLotAssignmentApiResponse[]>([]);
  const [workspace, setWorkspace] = useState<ShiftWorkspace>(() => (
    requestedWorkspace === "parkingAssignments" || requestedWorkspace === "templates" || requestedWorkspace === "rules"
      ? requestedWorkspace
      : "schedule"
  ));
  const [selectedLot, setSelectedLot] = useState(requestedParkingLotId || "all");
  const [selectedShiftType, setSelectedShiftType] = useState("all");
  const [selectedStatus, setSelectedStatus] = useState("all");
  const [selectedShiftId, setSelectedShiftId] = useState<string | null>(requestedShiftId || null);
  const [drawerOpen, setDrawerOpen] = useState(Boolean(requestedShiftId));
  const [employeeParkingLotAssignmentOpen, setEmployeeParkingLotAssignmentOpen] = useState(false);
  const [weekStartDate, setWeekStartDate] = useState(() => toIsoDate(startOfWeek(parseIsoDate(todayApplicationIsoDate()))));
  const [manualShiftOpen, setManualShiftOpen] = useState(false);
  const [manualShiftName, setManualShiftName] = useState("");
  const [manualShiftStart, setManualShiftStart] = useState("");
  const [manualShiftEnd, setManualShiftEnd] = useState("");
  const [manualShiftNote, setManualShiftNote] = useState("");
  const [searchValue, setSearchValue] = useState("");
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState(false);
  const [error, setError] = useState("");
  const [autoAssignmentResult, setAutoAssignmentResult] = useState<WeeklyAutoAssignmentResult | null>(null);
  const [autoAssignmentScope, setAutoAssignmentScope] = useState("");
  const [autoWarningDismissed, setAutoWarningDismissed] = useState(false);
  const [dismissedDayOffKey, setDismissedDayOffKey] = useState("");

  const weekEndDate = useMemo(() => toIsoDate(addDays(parseIsoDate(weekStartDate), 6)), [weekStartDate]);
  const dayOffConflict = useMemo(() => {
    if (selectedLot === "all") return { key: "", messages: [] as string[] };
    const activeIds = new Set(employeeParkingLotAssignments
      .filter((item) => item.parkingLotId === selectedLot && item.status === "ACTIVE")
      .map((item) => item.employeeId));
    if (activeIds.size > 7) return { key: "", messages: [] as string[] };
    const effectiveRules = rosterRules.filter((rule) => rule.parkingLotId === selectedLot
      && rule.status === "ACTIVE" && activeIds.has(rule.employeeId)
      && rule.effectiveFrom <= weekEndDate
      && (!rule.effectiveTo || rule.effectiveTo >= weekStartDate));
    const groups = new Map<string, string[]>();
    for (const rule of effectiveRules) {
      const ids = groups.get(rule.weeklyDayOff) ?? [];
      ids.push(rule.employeeId);
      groups.set(rule.weeklyDayOff, ids);
    }
    const messages = [...groups.entries()].filter(([, ids]) => ids.length > 1).map(([day, ids]) =>
      `${ids.length} nhân viên cùng nghỉ ${dayOffLabels[day] ?? day}. Bạn có muốn cập nhật ngày nghỉ để phân công đều hơn không?`);
    const key = `${selectedLot}:${[...activeIds].sort().join(",")}:${effectiveRules.map((rule) => `${rule.rosterRuleId}:${rule.weeklyDayOff}`).sort().join(",")}`;
    return { key, messages };
  }, [employeeParkingLotAssignments, rosterRules, selectedLot, weekEndDate, weekStartDate]);
  const days = useMemo(() => Array.from({ length: 7 }, (_, index) => {
    const date = toIsoDate(addDays(parseIsoDate(weekStartDate), index));
    return {
      date,
      label: index === 6 ? "CN" : `Thứ ${index + 2}`,
    };
  }), [weekStartDate]);

  const lotOptions = useMemo(() => [
    { label: "Tất cả", value: "all" },
    ...parkingLots.map((lot) => ({ label: `${lot.code} - ${lot.name}`, value: lot.parkingLotId })),
  ], [parkingLots]);
  const workspaceTabs = useMemo<Array<{ label: string; value: ShiftWorkspace }>>(() => [
    { label: "Lịch tuần", value: "schedule" },
    ...(canReadEmployeeParkingLotAssignments
      ? [{ label: "Phân công bãi xe", value: "parkingAssignments" as const }]
      : []),
    ...(canReadTemplates ? [{ label: "Mẫu ca", value: "templates" as const }] : []),
    ...(canReadRosterRules ? [{ label: "Quy tắc phân công", value: "rules" as const }] : []),
  ], [canReadEmployeeParkingLotAssignments, canReadTemplates, canReadRosterRules]);

  useEffect(() => {
    if (!workspaceTabs.some((tab) => tab.value === workspace)) setWorkspace("schedule");
  }, [workspace, workspaceTabs]);

  useEffect(() => {
    if (selectedLot === "all" && parkingLots.length === 1) {
      setSelectedLot(parkingLots[0].parkingLotId);
    }
  }, [parkingLots, selectedLot]);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError("");

    try {
      if (ownShiftView) {
        const assignmentResponse = await getMyShiftAssignments({
          fromDate: weekStartDate,
          toDate: weekEndDate,
        });
        setOwnSchedule(assignmentResponse.data ?? []);
        setAssignments([]);
        setShifts([]);
        setEmployees([]);
        setParkingLots([]);
        setGates([]);
        setGateLoadError("");
        setShiftTemplates([]);
        setRosterRules([]);
        setEmployeeParkingLotAssignments([]);
        return;
      }

      const results = await Promise.allSettled([
        canReadTemplates ? getShifts({
          fromDate: weekStartDate,
          keyword: searchValue.trim() || undefined,
          parkingLotId: selectedLot === "all" ? undefined : selectedLot,
          shiftType: selectedShiftType === "all" ? undefined : (selectedShiftType as ShiftTypeApi),
          status: selectedStatus === "all" ? undefined : (selectedStatus as ShiftStatusApi),
          toDate: weekEndDate,
        }) : Promise.resolve({ data: [] }),
        canReadAllAssignments ? getShiftAssignments({
          fromDate: weekStartDate,
          parkingLotId: selectedLot === "all" ? undefined : selectedLot,
          shiftType: selectedShiftType === "all" ? undefined : (selectedShiftType as ShiftTypeApi),
          toDate: weekEndDate,
        }) : Promise.resolve({ data: [] }),
        hasAnyPermission(user, ["EMPLOYEE_READ_ALL"]) ? getEmployees() : Promise.resolve({ data: [] }),
        hasAnyPermission(user, ["PARKING_LOT_READ_ALL"]) ? getParkingLots() : Promise.resolve({ data: [] }),
        canReadTemplates ? getShiftTemplates({
          parkingLotId: selectedLot === "all" ? undefined : selectedLot,
        }) : Promise.resolve({ data: [] }),
        canReadRosterRules ? getEmployeeRosterRules({
          parkingLotId: selectedLot === "all" ? undefined : selectedLot,
        }) : Promise.resolve({ data: [] }),
      ]);
      const [shiftResult, assignmentResult, employeeResult, lotResult, templateResult, rosterRuleResult] = results;
      const loadedShifts = shiftResult.status === "fulfilled" ? shiftResult.value.data ?? [] : [];
      setShifts(loadedShifts);
      setAssignments(assignmentResult.status === "fulfilled" ? assignmentResult.value.data ?? [] : []);
      setEmployees(employeeResult.status === "fulfilled" ? employeeResult.value.data ?? [] : []);
      const nextParkingLots = lotResult.status === "fulfilled" ? lotResult.value.data ?? [] : [];
      setParkingLots(nextParkingLots);
      if (hasAnyPermission(user, ["PARKING_SPACE_READ_ALL"])) {
        const lotIds = [...new Set([
          ...nextParkingLots.map((lot) => lot.parkingLotId),
          ...loadedShifts.map((shift) => shift.parkingLotId),
        ])];
        const zoneResults = await Promise.allSettled(lotIds.map((parkingLotId) => getZones({ parkingLotId })));
        const zones = zoneResults.flatMap((result) => result.status === "fulfilled" ? result.value.data ?? [] : []);
        const gateResults = await Promise.allSettled(zones.map((zone) => getTopologyGates({ zoneId: zone.zoneId })));
        setGates(gateResults.flatMap((result, index) => result.status === "fulfilled"
          ? (result.value.data ?? []).map((gate) => ({ ...gate, parkingLotId: zones[index].parkingLotId, zoneStatus: zones[index].status }))
          : []));
        setGateLoadError(zoneResults.some((result) => result.status === "rejected") || gateResults.some((result) => result.status === "rejected")
          ? "Không tải được đầy đủ cổng của bãi. Vui lòng thử làm mới trang."
          : "");
      } else {
        setGates([]);
        setGateLoadError("Tài khoản thiếu quyền xem khu vực và cổng của bãi.");
      }
      setShiftTemplates(templateResult.status === "fulfilled" ? templateResult.value.data ?? [] : []);
      setRosterRules(rosterRuleResult.status === "fulfilled" ? rosterRuleResult.value.data ?? [] : []);
      if (shiftResult.status === "rejected" || assignmentResult.status === "rejected") {
        throw new Error("Không thể tải dữ liệu lịch ca bắt buộc.");
      }

      if (canReadEmployeeParkingLotAssignments) {
        const organizationIds = [...new Set(nextParkingLots.map((lot) => lot.organizationId).filter(Boolean))];
        const employeeParkingLotResponses = await Promise.all(
          organizationIds.map((organizationId) => getEmployeeParkingLotAssignments(organizationId)),
        );
        setEmployeeParkingLotAssignments(employeeParkingLotResponses.flatMap((response) => response.data ?? []));
      } else {
        setEmployeeParkingLotAssignments([]);
      }
    } catch (loadError) {
      setError(loadError instanceof Error ? loadError.message : "Không thể tải dữ liệu ca trực.");
    } finally {
      setLoading(false);
    }
  }, [user, canReadAllAssignments, canReadTemplates, canReadRosterRules, canReadEmployeeParkingLotAssignments, ownShiftView, searchValue, selectedLot, selectedShiftType, selectedStatus, weekEndDate, weekStartDate]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const shiftCells = useMemo(() => buildShiftCells({
    assignments,
    employees,
    gates,
    parkingLots,
    shifts,
    weekStartDate,
  }), [assignments, employees, gates, parkingLots, shifts, weekStartDate]);

  const selectedShift = useMemo(() => shiftCells.find((shift) => shift.id === selectedShiftId) ?? null, [selectedShiftId, shiftCells]);
  const realShifts = shiftCells.filter((shift) => !shift.isPlaceholder);
  const assignedCount = realShifts.reduce((total, shift) => total + shift.assigned, 0);
  const needsAttention = realShifts.filter((shift) => shift.assigned < shift.capacity || shift.status === "DRAFT").length;
  const draftShifts = shifts.filter((shift) => shift.status === "DRAFT");
  const weekListIsUnfiltered = selectedStatus === "all" && selectedShiftType === "all" && !searchValue.trim();

  function handleSelectShift(shift: ShiftCell) {
    setSelectedShiftId(shift.id);
    setDrawerOpen(true);
  }

  async function handleGenerateDraftWeek() {
    if (!canCreateShifts) return;
    if (selectedLot === "all") {
      setError("Vui lòng chọn một bãi xe cụ thể trước khi sinh ca nháp.");
      return;
    }

    setActionLoading(true);
    setError("");
    let draftsGenerated = false;
    try {
      const response = await generateDraftWorkScheduleWeek(selectedLot, weekStartDate);
      draftsGenerated = true;
      const previousShifts = new Map(shifts.map((shift) => [shift.shiftId, shift]));
      const assignedShiftIds = new Set(assignments.filter((assignment) => assignment.status !== "REMOVED")
        .map((assignment) => assignment.shiftId));
      const rescheduledShifts = response.data.filter((shift) => {
        const previous = previousShifts.get(shift.shiftId);
        return previous?.status === "DRAFT" && assignedShiftIds.has(shift.shiftId)
          && (previous.startTime !== shift.startTime || previous.endTime !== shift.endTime);
      }).length;
      if (canAutoAssignShifts) {
        const assignmentResponse = await autoAssignWorkScheduleWeek(selectedLot, weekStartDate);
        setAutoAssignmentResult(assignmentResponse.data);
        setAutoAssignmentScope(`${selectedLot}:${weekStartDate}`);
        setAutoWarningDismissed(false);
        toast.success(`Đã tạo/cập nhật ${response.data.length} ca nháp, phân công thêm ${assignmentResponse.data.assignedNow} vị trí${assignmentResponse.data.removedInactiveGateAssignments ? `, gỡ ${assignmentResponse.data.removedInactiveGateAssignments} phân công ở cổng ngưng hoạt động` : ""}.${rescheduledShifts ? ` Đã xếp lại nhân sự cho ${rescheduledShifts} ca đổi giờ.` : ""}`);
      } else {
        toast.success(`Đã tạo/cập nhật ${response.data.length} ca nháp.${rescheduledShifts ? ` Phân công cũ của ${rescheduledShifts} ca đổi giờ đã được gỡ; cần phân công lại.` : ""}`);
      }
    } catch (generateError) {
      const message = generateError instanceof Error ? generateError.message : "Không thể sinh ca nháp.";
      setError(draftsGenerated ? `Ca nháp đã cập nhật nhưng phân công tự động thất bại: ${message}` : message);
    } finally {
      if (draftsGenerated) await loadData();
      setActionLoading(false);
    }
  }

  async function handleCreateManualShift(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!canCreateShifts || selectedLot === "all") {
      setError("Vui lòng chọn một bãi xe cụ thể.");
      return;
    }
    if (!manualShiftName.trim()) {
      setError("Vui lòng nhập tên ca.");
      return;
    }
    const start = new Date(manualShiftStart);
    const end = new Date(manualShiftEnd);
    if (!Number.isFinite(start.getTime()) || !Number.isFinite(end.getTime()) || end <= start) {
      setError("Thời gian kết thúc phải sau thời gian bắt đầu.");
      return;
    }
    setActionLoading(true);
    setError("");
    try {
      await createShiftDraft({ parkingLotId: selectedLot, name: manualShiftName.trim(),
        startTime: start.toISOString(), endTime: end.toISOString(),
        note: manualShiftNote });
      setManualShiftOpen(false);
      setManualShiftName("");
      setManualShiftNote("");
      toast.success("Đã tạo ca nháp.");
      await loadData();
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : "Không thể tạo ca.");
    } finally {
      setActionLoading(false);
    }
  }

  async function handleApproveSingleShift(shift: ShiftApiResponse) {
    if (!canUpdateShifts) return;
    const assigned = assignments.filter((item) => item.shiftId === shift.shiftId && item.status !== "REMOVED").length;
    const target = shift.targetStaffCount;
    const shortage = assigned < target;
    if (shortage && !await confirm({ title: "Duyệt ca còn thiếu nhân sự", message: `Ca này hiện có ${assigned}/${target} người. Bạn vẫn muốn duyệt và tiếp tục bổ sung nhân sự?` })) return;
    setActionLoading(true);
    setError("");
    try {
      await approveShiftDraft(shift.shiftId, shortage);
      toast.success("Đã duyệt ca trực.");
      await loadData();
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : "Không thể duyệt ca.");
    } finally {
      setActionLoading(false);
    }
  }

  async function handleApproveWeek() {
    if (!canUpdateShifts || selectedLot === "all" || !weekListIsUnfiltered || draftShifts.length === 0) return;
    const shortageCount = draftShifts.filter((shift) => assignments.filter((item) =>
      item.shiftId === shift.shiftId && item.status !== "REMOVED").length < shift.targetStaffCount).length;
    const shortageWarning = shortageCount
      ? ` ${shortageCount} ca đang thiếu nhân sự và vẫn sẽ được duyệt; bạn có thể bổ sung người sau.`
      : "";
    if (!await confirm({ title: "Duyệt ca hàng loạt", message: `Duyệt tất cả ${draftShifts.length} ca nháp của bãi trong tuần này?${shortageWarning}` })) return;
    setActionLoading(true);
    setError("");
    try {
      const response = await approveWorkScheduleWeek(selectedLot, weekStartDate);
      toast.success(`Đã duyệt ${response.data.length} ca trong tuần.`);
      await loadData();
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : "Không thể duyệt lịch tuần.");
    } finally {
      setActionLoading(false);
    }
  }

  async function handleOpenOwnShift(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!canOpenOwnShift || !openingShift) return;
    const cash = Number(openingCash);
    if (!openingCash.trim() || !Number.isFinite(cash) || cash < 0) {
      setError("Tiền đầu ca phải là số không âm.");
      return;
    }
    setActionLoading(true);
    try {
      await openShift(openingShift.shiftId, cash, openingNote);
      setOpeningShift(null);
      toast.success("Đã mở ca trực.");
      await loadData();
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : "Không thể mở ca trực.");
    } finally {
      setActionLoading(false);
    }
  }

  if (ownShiftView) {
    return (
      <main className="tw-px-4 tw-py-4 lg:tw-px-5">
        <section data-user-guide-anchor="WORKFLOW.SHIFTS.OWN" className="tw-mx-auto tw-w-[min(100%,980px)] tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-5 tw-shadow-vm-card">
          <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3">
            <div><h1 className="tw-m-0 tw-text-vm-page-title tw-text-vm-slate-900">Ca trực của tôi</h1>
<ListExportButton source={{ dataset: "own-shift-assignments", pageKeys: ownSchedule.map(row => row.shiftAssignmentId), query: { fromDate: weekStartDate, toDate: weekEndDate } }} /><p className="tw-mt-1 tw-text-sm tw-text-vm-slate-500">Ca trực được phân công trong tuần này. Bạn có thể mở ca khi đến giờ bắt đầu.</p></div>
            <Button variant="secondary" disabled={loading} onClick={() => void loadData()}><i className="fas fa-sync-alt" /> Làm mới</Button>
          </div>
          {error ? <div role="alert" className="tw-mt-4 tw-rounded-vm-md tw-bg-amber-50 tw-p-3 tw-text-sm tw-text-amber-800">{error}</div> : null}
          <div className="tw-mt-5 tw-grid tw-gap-3">
            {!loading && ownSchedule.length === 0 ? <p className="tw-text-sm tw-text-vm-slate-500">Không có ca được phân công trong tuần này.</p> : null}
            {ownSchedule.map((assignment) => (
              <Card key={assignment.shiftAssignmentId} className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-4 tw-p-4 tw-shadow-none">
                <div className="tw-min-w-0">
                  <strong className="tw-block tw-break-words tw-text-sm tw-text-vm-slate-900">{assignment.shiftCode || `Ca #${assignment.shiftId.slice(0, 8)}`} · {assignment.parkingLotName}</strong>
                  <span className="tw-mt-1 tw-block tw-text-xs tw-text-vm-slate-500">{formatDateTime(assignment.startTime)} – {formatDateTime(assignment.endTime)}</span>
                </div>
                <div className="tw-flex tw-flex-wrap tw-items-center tw-gap-3">
                  <Badge tone={assignment.status === "ACTIVE" ? "success" : "neutral"}>{getEnumLabel("shiftAssignmentStatus", assignment.status)}</Badge>
                  {canOpenOwnShift && assignment.status === "SCHEDULED" && assignment.shiftStatus === "SCHEDULED" ? (
                    <Button disabled={actionLoading || Date.now() < new Date(assignment.startTime).getTime() || Date.now() >= new Date(assignment.endTime).getTime()}
                      onClick={() => { setOpeningShift(assignment); setOpeningCash("0"); setOpeningNote(""); setError(""); }}>Mở ca</Button>
                  ) : null}
                </div>
              </Card>
            ))}
          </div>
        </section>
        <Modal open={canOpenOwnShift && openingShift !== null} onClose={() => { if (!actionLoading) setOpeningShift(null); }} title="Mở ca trực">
          <form className="tw-grid tw-gap-4" onSubmit={(event) => void handleOpenOwnShift(event)}>
            <p>{openingShift?.shiftCode} · {openingShift?.parkingLotName}</p>
            <label className="tw-grid tw-gap-2">Tiền đầu ca (đồng)<input aria-label="Tiền đầu ca (đồng)" type="number" min="0" step="1" required value={openingCash} onChange={(event) => setOpeningCash(event.target.value)} className="form-control" /></label>
            <label className="tw-grid tw-gap-2">Ghi chú<textarea aria-label="Ghi chú mở ca" value={openingNote} onChange={(event) => setOpeningNote(event.target.value)} className="form-control" /></label>
            {error ? <p role="alert" className="tw-text-red-700">{error}</p> : null}
            <Button type="submit" loading={actionLoading}>Xác nhận mở ca</Button>
          </form>
        </Modal>
      </main>
    );
  }

  return (
    <>
      <div className="tw-px-4 tw-py-4 lg:tw-px-5">
        <section data-user-guide-anchor="WORKFLOW.SHIFTS.WORKSPACE" className="tw-mx-auto tw-min-h-[calc(100vh-104px)] tw-w-[min(100%,1560px)] tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-5 tw-shadow-vm-card">
          <div className="tw-mb-5 tw-flex tw-items-center tw-justify-between tw-gap-4 max-[1024px]:tw-flex-col max-[1024px]:tw-items-stretch">
            <div className="tw-flex tw-min-w-0 tw-items-center tw-gap-4">
              <h1 className="tw-m-0 tw-text-vm-page-title tw-tracking-normal tw-text-vm-slate-900">Ca trực & Phân công</h1>
<ListExportButton sources={[{ dataset: workspace === "templates" ? "shift-templates" : workspace === "rules" ? "roster-rules" : workspace === "parkingAssignments" ? "parking-assignments" : "shifts", pageKeys: workspace === "templates" ? shiftTemplates.map(row => row.shiftTemplateId) : workspace === "rules" ? rosterRules.map(row => row.rosterRuleId) : workspace === "parkingAssignments" ? employeeParkingLotAssignments.map(row => row.assignmentId) : shifts.map(row => row.shiftId), params: { organizationId: parkingLots.find(lot => lot.parkingLotId === selectedLot)?.organizationId ?? parkingLots[0]?.organizationId }, query: workspace === "schedule" ? { fromDate: weekStartDate, toDate: weekEndDate, parkingLotId: selectedLot === "all" ? undefined : selectedLot, status: selectedStatus === "all" ? undefined : selectedStatus, shiftType: selectedShiftType === "all" ? undefined : selectedShiftType, keyword: searchValue } : {}, filters: workspace === "templates" || workspace === "rules" ? [...exportEq("parkingLotId", selectedLot)] : [] }, ...(workspace === "schedule" && canReadAllAssignments ? [{ dataset: "shift-assignments", pageKeys: assignments.map(row => row.shiftAssignmentId), query: { fromDate: weekStartDate, toDate: weekEndDate } }] : [])]} />
            </div>
            <div className="tw-flex tw-flex-shrink-0 tw-items-center tw-gap-3 max-[720px]:tw-grid max-[720px]:tw-grid-cols-1">
              {canAssignEmployeeToParkingLot ? (
                <Button size="lg" variant="primary" disabled={loading} onClick={() => setEmployeeParkingLotAssignmentOpen(true)}>
                  <i className="fas fa-user-plus" />
                  Phân công nhân viên vào bãi
                </Button>
              ) : null}
              {canCreateShifts ? <Button size="lg" variant="primary" disabled={actionLoading} onClick={() => void handleGenerateDraftWeek()}>
                <i className="fas fa-plus" />
                Sinh lịch tuần
              </Button> : null}
              {canCreateShifts ? <Button size="lg" variant="secondary" disabled={actionLoading} onClick={() => setManualShiftOpen(true)}>Tạo ca thủ công</Button> : null}
              <Button size="lg" variant="secondary" disabled={loading} onClick={() => void loadData()}>
                <i className="fas fa-sync-alt" />
                Làm mới
              </Button>
            </div>
          </div>

          <nav
            className="tw-mb-4 tw-flex tw-h-[52px] tw-items-end tw-gap-4 tw-overflow-x-auto tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100"
            role="tablist"
            aria-label="Quản lý ca trực"
          >
            {workspaceTabs.map(({ label, value }) => (
              <button
                aria-selected={workspace === value}
                className={cn(
                  "tw-relative tw-inline-flex tw-h-[52px] tw-flex-shrink-0 tw-items-center tw-border-0 tw-bg-transparent tw-px-4 tw-text-[0.9rem] tw-font-bold tw-transition hover:tw-text-vm-primary",
                  workspace === value ? "tw-text-vm-primary" : "tw-text-vm-slate-500",
                )}
                key={value}
                role="tab"
                type="button"
                onClick={() => setWorkspace(value)}
              >
                {label}
                {workspace === value ? <span className="tw-absolute tw-inset-x-0 tw-bottom-[-1px] tw-h-0.5 tw-bg-vm-primary" /> : null}
              </button>
            ))}
          </nav>

          {workspace === "schedule" ? (
            <>
          {dayOffConflict.messages.length > 0 && dismissedDayOffKey !== dayOffConflict.key ? <Card className="tw-mb-4 tw-bg-amber-50 tw-p-4">
            {dayOffConflict.messages.map((message) => <p className="tw-m-0 tw-text-sm tw-font-semibold tw-text-amber-900" key={message}>{message}</p>)}
            <div className="tw-mt-2 tw-flex tw-gap-2">
              <Button size="sm" variant="secondary" onClick={() => setWorkspace("rules")}>Cập nhật quy tắc</Button>
              <Button size="sm" variant="ghost" onClick={() => setDismissedDayOffKey(dayOffConflict.key)}>Giữ nguyên</Button>
            </div>
          </Card> : null}
          {autoAssignmentResult && autoAssignmentScope === `${selectedLot}:${weekStartDate}` ? <Card className="tw-mb-4 tw-p-4">
            <p className="tw-m-0 tw-font-bold tw-text-vm-slate-900">Đã bố trí {autoAssignmentResult.filledSlots}/{autoAssignmentResult.totalSlots} vị trí trong các ca nháp; còn thiếu {autoAssignmentResult.totalSlots - autoAssignmentResult.filledSlots}.</p>
            <p className="tw-m-0 tw-mt-1 tw-text-sm tw-text-vm-slate-600">{autoAssignmentResult.availableCandidates} nhân viên khả dụng cho chỗ trống; mỗi ca cần {autoAssignmentResult.requiredPerShift} người theo số làn đang hoạt động.</p>
            {autoAssignmentResult.shortages.length ? <ul className="tw-mb-0 tw-mt-2 tw-grid tw-grid-cols-2 tw-gap-x-6 tw-pl-6 tw-text-sm tw-text-orange-700 max-[720px]:tw-grid-cols-1">
              {autoAssignmentResult.shortages.map((shortage) => <li key={`${shortage.shiftId}-${shortage.gateId}`}>{shortage.date}: {gates.find((gate) => gate.gateId === shortage.gateId)?.name ?? shortage.gateId} thiếu {shortage.missing} nhân viên</li>)}
            </ul> : null}
            {!autoWarningDismissed && autoAssignmentResult.warnings.some((warning) => !canReadEmployeeParkingLotAssignments || !warning.includes("nhân viên cùng nghỉ")) ? <div className="tw-mt-3 tw-rounded-vm-md tw-bg-amber-50 tw-p-3">
              {autoAssignmentResult.warnings.filter((warning) => !canReadEmployeeParkingLotAssignments || !warning.includes("nhân viên cùng nghỉ")).map((warning) => <p className="tw-m-0 tw-text-sm tw-text-amber-900" key={warning}>{warning}</p>)}
              <div className="tw-mt-2 tw-flex tw-gap-2">
                <Button size="sm" variant="secondary" onClick={() => setWorkspace("rules")}>Cập nhật quy tắc</Button>
                <Button size="sm" variant="ghost" onClick={() => setAutoWarningDismissed(true)}>Giữ nguyên</Button>
              </div>
            </div> : null}
          </Card> : null}
          <div className="tw-grid tw-grid-cols-4 tw-gap-4 max-[1180px]:tw-grid-cols-2 max-[720px]:tw-grid-cols-1">
            <ShiftMetricCard icon="far fa-calendar-alt" label="Ca tuần này" tone="blue" value={`${realShifts.length}`} />
            <ShiftMetricCard icon="fas fa-users" label="Đã phân công" tone="green" value={`${assignedCount}`} />
            <ShiftMetricCard icon="far fa-clock" label="Đang mở" tone="orange" value={`${realShifts.filter((shift) => shift.status === "OPEN").length}`} />
            <ShiftMetricCard icon="fas fa-exclamation-triangle" label="Cần xử lý" tone="red" value={`${needsAttention}`} />
          </div>

          <WeekSummaryPanel shifts={shiftCells} />

          <Card className="tw-mt-4 tw-overflow-visible tw-p-3">
            <div
              className="tw-grid tw-grid-cols-[minmax(220px,270px)_44px_minmax(190px,1fr)_44px_minmax(140px,150px)_minmax(150px,160px)_minmax(180px,1fr)] tw-items-end tw-gap-3 max-[1450px]:tw-grid-cols-3 max-[720px]:tw-grid-cols-1"
            >
              <SelectMenu className="tw-self-start" ariaLabel="Bãi xe" label="Bãi xe" options={lotOptions} value={selectedLot} clearValue="all" onChange={setSelectedLot} />
              <Button className="tw-h-[42px] tw-px-0" variant="secondary" aria-label="Tuần trước" onClick={() => setWeekStartDate(toIsoDate(addWeeks(parseIsoDate(weekStartDate), -1)))}>
                <i className="fas fa-chevron-left" />
              </Button>
              <Button className="tw-h-[42px] tw-justify-between" variant="secondary">
                <span>Tuần {formatDate(weekStartDate)} - {formatDate(weekEndDate)}</span>
                <i className="far fa-calendar-alt" />
              </Button>
              <Button className="tw-h-[42px] tw-px-0" variant="secondary" aria-label="Tuần sau" onClick={() => setWeekStartDate(toIsoDate(addWeeks(parseIsoDate(weekStartDate), 1)))}>
                <i className="fas fa-chevron-right" />
              </Button>
              <SelectMenu className="tw-self-start" ariaLabel="Loại ca" label="Loại ca" options={shiftTypeOptions} value={selectedShiftType} onChange={setSelectedShiftType} />
              <SelectMenu className="tw-self-start" ariaLabel="Trạng thái" label="Trạng thái" options={statusOptions} value={selectedStatus} onChange={setSelectedStatus} />
              <label className="tw-m-0 tw-box-border tw-flex tw-h-[42px] tw-self-start tw-items-center tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3.5 tw-shadow-[0_4px_10px_rgba(15,23,42,0.025)] focus-within:tw-border-brand-200 focus-within:tw-shadow-[0_0_0_4px_rgba(37,99,235,0.08)]">
                <i className="fas fa-search tw-flex-shrink-0 tw-text-[0.92rem] tw-leading-none tw-text-vm-slate-500" />
                <input className="tw-m-0 tw-h-full tw-min-w-0 tw-flex-1 tw-border-0 tw-bg-transparent tw-p-0 tw-text-[0.88rem] tw-font-semibold tw-leading-[42px] tw-text-vm-slate-900 tw-outline-none placeholder:tw-text-vm-slate-500" placeholder="Tìm nhân viên, cổng, ca..." value={searchValue} onChange={(event) => setSearchValue(event.target.value)} />
              </label>
            </div>
          </Card>

          {error ? (
            <div className="tw-mt-4 tw-rounded-vm-md tw-border tw-border-solid tw-border-red-100 tw-bg-red-50 tw-p-3 tw-text-[0.84rem] tw-font-bold tw-text-red-600">
              {error}
            </div>
          ) : null}

          <div className="tw-mt-4">
            {loading ? (
              <Card className="tw-p-8 tw-text-center tw-text-[0.9rem] tw-font-bold tw-text-vm-slate-500">Đang tải dữ liệu ca trực...</Card>
            ) : (
              <WeeklyScheduleBoard days={days} selectedShiftId={selectedShiftId} shifts={shiftCells} onSelectShift={handleSelectShift} />
            )}
          </div>
          <Card className="tw-mt-4 tw-p-4">
            <div className="tw-mb-3 tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3">
              <h2 className="tw-m-0 tw-text-base tw-font-bold">Danh sách ca trong tuần ({shifts.length})</h2>
              {canUpdateShifts ? <Button
                disabled={actionLoading || loading || selectedLot === "all" || !weekListIsUnfiltered || draftShifts.length === 0}
                onClick={() => void handleApproveWeek()}
                title={selectedLot === "all" ? "Chọn một bãi xe để duyệt lịch tuần" : !weekListIsUnfiltered ? "Bỏ bộ lọc để duyệt toàn bộ ca nháp trong tuần" : draftShifts.length === 0 ? "Không có ca nháp để duyệt" : undefined}
              >Duyệt tất cả ca</Button> : null}
            </div>
            <div className="tw-grid tw-gap-2">
              {shifts.length === 0 ? <p className="tw-m-0 tw-text-sm">Chưa có ca trong tuần này.</p> : shifts.map((shift) => {
                const assigned = assignments.filter((item) => item.shiftId === shift.shiftId && item.status !== "REMOVED").length;
                return <div key={shift.shiftId} className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-p-3">
                  <div><strong>{shift.name || shift.shiftCode}</strong><div className="tw-text-xs tw-text-vm-slate-500">{shift.shiftCode}</div><div className="tw-text-sm">{shift.startTime ? formatDateTime(shift.startTime) : ""} – {shift.endTime ? formatDateTime(shift.endTime) : ""}</div>
                    <div className={assigned < shift.targetStaffCount ? "tw-text-sm tw-font-bold tw-text-amber-700" : "tw-text-sm"}>{assigned}/{shift.targetStaffCount} người · {statusLabels[shift.status]}</div></div>
                  {canUpdateShifts && shift.status === "DRAFT" ? <Button disabled={actionLoading} onClick={() => void handleApproveSingleShift(shift)}>Duyệt ca</Button> : null}
                </div>;
              })}
            </div>
          </Card>
            </>
          ) : workspace === "parkingAssignments" ? (
            <EmployeeParkingLotAssignmentsPanel
              assignments={employeeParkingLotAssignments}
              canReadManagers={hasAnyPermission(user, ["ORGANIZATION_READ_ALL"])}
              canManageManagers={hasAnyPermission(user, ["ORGANIZATION_MEMBERSHIP_MANAGE_ALL"])
                && hasAnyPermission(user, ["ACCOUNT_READ_ALL"])}
              canTransfer={canTransferEmployeeParkingLot}
              employees={employees}
              loading={loading}
              onChanged={loadData}
              onSelectedLotChange={setSelectedLot}
              parkingLots={parkingLots}
              selectedLot={selectedLot}
            />
          ) : (
            <ShiftConfigurationPanel
              employees={employees}
              assignmentScopeLoaded={canReadEmployeeParkingLotAssignments}
              employeeParkingLotAssignments={employeeParkingLotAssignments}
              mode={workspace}
              onChanged={loadData}
              parkingLots={parkingLots}
              rosterRules={rosterRules}
              selectedLot={selectedLot}
              shiftTemplates={shiftTemplates}
            />
          )}
        </section>
      </div>

      <ShiftDetailDrawer
        allShifts={shiftCells}
        employees={employees}
        gates={gates}
        gateLoadError={gateLoadError}
        isOpen={drawerOpen}
        onChanged={() => { setAutoAssignmentResult(null); return loadData(); }}
        onClose={() => setDrawerOpen(false)}
        shift={selectedShift}
      />
      <Modal open={manualShiftOpen} onClose={() => { if (!actionLoading) setManualShiftOpen(false); }} title="Tạo ca thủ công">
        <form className="tw-grid tw-gap-3" onSubmit={(event) => void handleCreateManualShift(event)}>
          <p className="tw-m-0 tw-text-sm">Chọn một bãi xe ở bộ lọc trước khi tạo ca. Ca mới được lưu dưới dạng nháp.</p>
          <label>Tên ca<input className="form-control" type="text" maxLength={100} required value={manualShiftName} onChange={(event) => setManualShiftName(event.target.value)} placeholder="Ví dụ: Ca tăng cường" /></label>
          <label>Bắt đầu<input className="form-control" type="datetime-local" required value={manualShiftStart} onChange={(event) => setManualShiftStart(event.target.value)} /></label>
          <label>Kết thúc<input className="form-control" type="datetime-local" required value={manualShiftEnd} onChange={(event) => setManualShiftEnd(event.target.value)} /></label>
          <label>Ghi chú<textarea className="form-control" value={manualShiftNote} onChange={(event) => setManualShiftNote(event.target.value)} /></label>
          <Button type="submit" loading={actionLoading}>Lưu ca nháp</Button>
        </form>
      </Modal>
      <EmployeeParkingLotAssignmentModal
        employees={employees}
        initialParkingLotId={selectedLot}
        onAssigned={loadData}
        onClose={() => setEmployeeParkingLotAssignmentOpen(false)}
        open={employeeParkingLotAssignmentOpen}
        parkingLots={parkingLots}
      />
      {confirmationDialog}
    </>
  );
}
