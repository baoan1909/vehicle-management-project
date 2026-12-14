import { useCatalogRevisionList, isRevisionRowId, revisionRowId } from "@/features/catalog-revisions/useCatalogRevisionList";
import { withRevisionRows, namedRevisionRow } from "@/features/catalog-revisions/revisionListRows";
import { CatalogRevisionDrawer } from "@/features/catalog-revisions/components/CatalogRevisionDrawer";
import { RevisionListNotice } from "@/features/catalog-revisions/components/CatalogRevisionRow";
import { CreateRevisionButton } from "@/features/catalog-revisions/components/CreateRevisionButton";
import { ListExportButton, exportEq, exportSearch } from "@/shared/export/ListExportButton";
import { SelectMenu } from "@/shared/components/ui/SelectMenu";
import { useEffect, useState } from "react";
import type { ReactNode } from "react";
import { useAuth } from "@/core/auth/useAuth";
import { useConfirmDialog } from "@/hooks/useConfirmDialog";
import { useListSelection } from "@/hooks/useListSelection";
import { useBulkAction } from "@/hooks/useBulkAction";
import { BulkActionBar, SelectionCheckbox } from "@/shared/components/table/ListSelection";
import { BulkEditDialog } from "@/shared/components/table/BulkEditDialog";
import { Button, Modal, useToast } from "@/components/ui";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { Drawer } from "@/shared/components/ui/Drawer";
import { getApplicationTimeZone } from "@/shared/time/applicationTime";
import { ParkingLotCatalogControls } from "@/features/catalog/components/ParkingLotCatalogControls";
import { useParkingLotCatalogScope } from "@/features/catalog/hooks/useParkingLotCatalogScope";
import { userGuideAnchorProps, useUserGuideActivation } from "@/features/user-guide";
import {
  CatalogFilterSelect,
  CatalogHeader,
  CatalogMetricGrid,
  CatalogPagination,
  CatalogStatusTabs,
  CatalogToolbar,
  TicketCatalogTable,
  TicketDetailPanel,
  VehicleCatalogGrid,
  VehicleDetailPanel,
  getStatusCounts,
  type CatalogMetric
} from "@/features/catalog/components/CatalogManageComponents";
import {
  type CatalogStatus,
  type CatalogStatusTabValue,
  type TicketCatalogRecord,
  type VehicleCatalogRecord
} from "@/features/catalog/components/catalogManageData";
import {
  activateTicketType,
  createTicketType,
  deactivateTicketType,
  getTicketTypes,
  updateTicketType,
  type CreateTicketTypeRequest,
  type TicketTypeApiResponse,
  type UpdateTicketTypeRequest
} from "@/features/catalog/api/ticketTypesApi";
import {
  activateVehicleType,
  deactivateVehicleType,
  createVehicleType,
  getVehicleTypeDeactivationImpact,
  getVehicleTypes,
  updateVehicleType,
  type CreateVehicleTypeRequest,
  type UpdateVehicleTypeRequest,
  type VehicleTypeDeactivationImpact,
  type VehicleTypeApiResponse
} from "@/features/catalog/api/vehicleTypesApi";
import { getPriceRules, getPublicPricingVehicleTypes } from "@/features/pricing/api/pricingApi";

function matchesText(values: Array<string | number | undefined>, searchValue: string) {
  if (!searchValue.trim()) return true;

  const search = searchValue.trim().toLowerCase();
  return values.some((value) => String(value ?? "").toLowerCase().includes(search));
}

function getPageItems<T>(records: T[], currentPage: number, pageSize: number) {
  const totalPages = Math.max(1, Math.ceil(records.length / pageSize));
  const safeCurrentPage = Math.min(currentPage, totalPages);
  const startIndex = (safeCurrentPage - 1) * pageSize;

  return {
    endDisplayIndex: records.length === 0 ? 0 : startIndex + records.slice(startIndex, startIndex + pageSize).length,
    items: records.slice(startIndex, startIndex + pageSize),
    safeCurrentPage,
    startDisplayIndex: records.length === 0 ? 0 : startIndex + 1,
    totalPages
  };
}

const ticketTypeCodeOptions = [
  { label: "Vé lượt", value: "DAILY" },
  { label: "Vé tháng", value: "MONTHLY" },
  { label: "Vé quý", value: "QUARTERLY" },
  { label: "Vé năm", value: "YEARLY" },
  { label: "Miễn phí", value: "FREE" }
];

function formatDateTimeParts(value: string | null | undefined) {
  if (!value) {
    return { date: "-", time: "-" };
  }

  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    const [datePart, timePart] = value.split(" ");
    return {
      date: datePart ?? "-",
      time: timePart?.slice(0, 5) ?? "-"
    };
  }

  return {
    date: new Intl.DateTimeFormat("vi-VN", {
      day: "2-digit",
      month: "2-digit",
      year: "numeric",
      timeZone: getApplicationTimeZone()
    }).format(parsed),
    time: new Intl.DateTimeFormat("vi-VN", {
      hour: "2-digit",
      hour12: false,
      minute: "2-digit",
      timeZone: getApplicationTimeZone()
    }).format(parsed)
  };
}

function formatDuration(days: number | null | undefined) {
  if (!days) return "-";
  return `${new Intl.NumberFormat("vi-VN").format(days)} ngày`;
}

function getTicketTypeDisplayName(code: string) {
  return ticketTypeCodeOptions.find((option) => option.value === code)?.label ?? code;
}

function mapTicketType(row: TicketTypeApiResponse, priceRuleCounts: Map<string, number>): TicketCatalogRecord {
  const updated = formatDateTimeParts(row.updatedAt ?? row.createdAt);

  return {
    id: row.ticketTypeId,
    organizationId: row.organizationId,
    code: row.code,
    createdAt: row.createdAt ?? "",
    createdBy: row.createdBy,
    description: row.description ?? "",
    duration: formatDuration(row.durationDays),
    durationDays: row.durationDays,
    name: row.name || getTicketTypeDisplayName(row.code),
    priceRuleCount: priceRuleCounts.get(row.ticketTypeId) ?? 0,
    status: row.status === "DRAFT" ? "draft" : row.status === "INACTIVE" ? "inactive" : "active",
    updatedAt: updated.date,
    updatedBy: row.updatedBy,
    updatedTime: updated.time
  };
}

function buildTicketMetrics(records: TicketCatalogRecord[]): CatalogMetric[] {
  return [
    { label: "Tổng loại vé", value: String(records.length), delta: "Theo dữ liệu API", tone: "blue", icon: "ticket" },
    { label: "Đang hoạt động", value: String(records.filter((row) => row.status === "active").length), delta: "Có thể áp dụng", tone: "green", icon: "check" },
    { label: "Ngừng dùng", value: String(records.filter((row) => row.status === "inactive").length), delta: "Không dùng cho cấu hình mới", tone: "red", icon: "x" }
  ];
}

function escapeCsv(value: string) {
  return `"${value.replace(/"/g, '""')}"`;
}

function getVehicleIcon(code: string): VehicleCatalogRecord["icon"] {
  const normalizedCode = code.toUpperCase();

  if (normalizedCode.includes("MOTOR") || normalizedCode.includes("MOTO")) return "motorbike";
  if (normalizedCode.includes("BICYCLE") || normalizedCode.includes("BIKE")) return "bike";
  if (normalizedCode.includes("SCOOTER") || normalizedCode.includes("ELECTRIC")) return "scooter";
  if (normalizedCode.includes("HEAVY")) return "heavyTruck";
  if (normalizedCode.includes("TRUCK")) return "truck";
  return "car";
}

function mapVehicleType(row: VehicleTypeApiResponse, priceRuleCounts: Map<string, number>): VehicleCatalogRecord {
  const updated = formatDateTimeParts(row.updatedAt ?? row.createdAt);

  return {
    id: row.vehicleTypeId,
    canonicalVehicleTypeId: row.canonicalVehicleTypeId,
    organizationId: row.organizationId,
    code: row.code,
    createdAt: row.createdAt ?? "",
    createdBy: row.createdBy,
    description: row.description ?? "",
    icon: getVehicleIcon(row.code),
    isActive: row.isActive,
    linkedCount: 0,
    name: row.name,
    priceRuleCount: priceRuleCounts.get(row.vehicleTypeId) ?? 0,
    status: row.lifecycleStatus === "DRAFT" ? "draft" : row.isActive === false ? "inactive" : "active",
    updatedAt: updated.date,
    updatedBy: row.updatedBy,
    updatedTime: updated.time
  };
}

function buildVehicleMetrics(records: VehicleCatalogRecord[]): CatalogMetric[] {
  return [
    { label: "Tổng loại xe", value: String(records.length), delta: "Theo dữ liệu API", tone: "blue", icon: "vehicle" },
    { label: "Đang hoạt động", value: String(records.filter((row) => row.status === "active").length), delta: "Có thể áp dụng", tone: "green", icon: "check" },
    { label: "Ngừng dùng", value: String(records.filter((row) => row.status === "inactive").length), delta: "Không dùng cho cấu hình mới", tone: "red", icon: "x" }
  ];
}

const statusOptions = [
  { label: "Tất cả", value: "all" },
  { label: "Đang hoạt động", value: "active" },
  { label: "Nháp", value: "draft" },
  { label: "Ngừng dùng", value: "inactive" }
];

const priceRuleOptions = [
  { label: "Tất cả", value: "all" },
  { label: "Đã áp dụng giá", value: "has-price" },
  { label: "Chưa có giá", value: "no-price" }
];

function CatalogPageShell({ children }: { children: ReactNode }) {
  return (
    <div className="content-header tw-px-0 tw-pb-4 tw-pt-3">
      <section className="content tw-pb-8">
        <div className="container-fluid tw-max-w-[1480px]">
          <div className="tw-grid tw-min-w-0 tw-grid-cols-1 tw-gap-4 tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-4 tw-shadow-[0_16px_34px_rgba(15,23,42,0.04)]">{children}</div>
        </div>
      </section>
    </div>
  );
}

type TicketTypeFormDrawerProps = {
  isOpen: boolean;
  onClose: () => void;
  onCreate: (payload: CreateTicketTypeRequest) => Promise<void>;
  onUpdate: (id: string, payload: UpdateTicketTypeRequest) => Promise<void>;
  row: TicketCatalogRecord | null;
};

function TicketTypeFormDrawer({ isOpen, onClose, onCreate, onUpdate, row }: TicketTypeFormDrawerProps) {
  const [form, setForm] = useState({ code: "DAILY", description: "", name: "" });
  const [formError, setFormError] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const isEditMode = Boolean(row);

  useEffect(() => {
    if (!isOpen) return;

    setForm({
      code: row?.code ?? "DAILY",
      description: row?.description ?? "",
      name: row?.name ?? ""
    });
    setFormError("");
    setIsSubmitting(false);
  }, [isOpen, row]);

  const codeOptions = ticketTypeCodeOptions.some((option) => option.value === form.code)
    ? ticketTypeCodeOptions
    : [{ label: form.code, value: form.code }, ...ticketTypeCodeOptions];

  const updateField = (field: keyof typeof form, value: string) => {
    setForm((current) => ({ ...current, [field]: value }));
    setFormError("");
  };

  const validateForm = () => {
    if (!form.code.trim()) return "Vui lòng chọn mã loại vé.";
    if (!form.name.trim()) return "Vui lòng nhập tên loại vé.";
    return "";
  };

  const handleSubmit = async () => {
    const validationMessage = validateForm();
    if (validationMessage) {
      setFormError(validationMessage);
      return;
    }

    const payload = {
      code: form.code.trim().toUpperCase(),
      description: form.description.trim() || null,
      name: form.name.trim()
    };

    try {
      setIsSubmitting(true);
      setFormError("");

      if (row) {
        await onUpdate(row.id, payload);
      } else {
        await onCreate(payload);
      }

      onClose();
    } catch (error) {
      setFormError(error instanceof Error ? error.message : "Không thể lưu loại vé.");
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <Drawer
      open={isOpen}
      title={isEditMode ? "Cập nhật loại vé" : "Thêm loại vé"}
      description="Loại vé dùng cho bảng giá và luồng đăng ký vé."
      width="md"
      onClose={onClose}
      actions={
        <div className="tw-grid tw-grid-cols-2 tw-gap-3">
          <button className="tw-min-h-11 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-font-extrabold tw-text-vm-slate-700" type="button" onClick={onClose}>
            Hủy
          </button>
          <button className="tw-inline-flex tw-min-h-11 tw-items-center tw-justify-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-primary tw-bg-vm-primary tw-font-extrabold tw-text-white disabled:tw-cursor-not-allowed disabled:tw-opacity-60" type="button" disabled={isSubmitting} onClick={handleSubmit}>
            {isSubmitting ? <i className="fas fa-spinner fa-spin" /> : null}
            {isSubmitting ? "Đang lưu..." : isEditMode ? "Lưu thay đổi" : "Thêm loại vé"}
          </button>
        </div>
      }
    >
      <div className="tw-grid tw-gap-4">
        {formError ? (
          <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-red-100 tw-bg-red-50 tw-px-4 tw-py-3 tw-text-[0.88rem] tw-font-bold tw-text-red-600">
            {formError}
          </div>
        ) : null}
        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.86rem] tw-font-extrabold tw-text-vm-slate-700">Mã loại vé</span>
          <SelectMenu ariaLabel="Mã danh mục"
                  triggerClassName={"tw-min-h-12 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3 tw-font-bold tw-text-vm-slate-900 focus:tw-border-vm-primary focus:tw-outline-none focus:tw-shadow-vm-focus"}
                  value={form.code}
                  onChange={(selectedValue) => updateField("code", selectedValue)}
                  options={[...codeOptions.map((option) => ({ label: `${option.label} (${option.value})`, value: option.value }))]} portal clearValue="" />
          <span className="tw-text-[0.78rem] tw-font-semibold tw-text-vm-slate-500">Thời hạn được backend tự xác định theo mã loại vé.</span>
        </label>
        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.86rem] tw-font-extrabold tw-text-vm-slate-700">Tên loại vé</span>
          <input
            className="tw-min-h-12 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3 tw-font-bold tw-text-vm-slate-900 focus:tw-border-vm-primary focus:tw-outline-none focus:tw-shadow-vm-focus"
            value={form.name}
            onChange={(event) => updateField("name", event.target.value)}
          />
        </label>
        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.86rem] tw-font-extrabold tw-text-vm-slate-700">Mô tả</span>
          <textarea
            className="tw-min-h-[120px] tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3 tw-py-3 tw-font-bold tw-text-vm-slate-900 focus:tw-border-vm-primary focus:tw-outline-none focus:tw-shadow-vm-focus"
            value={form.description}
            onChange={(event) => updateField("description", event.target.value)}
          />
        </label>
      </div>
    </Drawer>
  );
}

type VehicleTypeFormDrawerProps = {
  isOpen: boolean;
  onClose: () => void;
  onCreate: (payload: CreateVehicleTypeRequest) => Promise<void>;
  onUpdate: (id: string, payload: UpdateVehicleTypeRequest) => Promise<void>;
  row: VehicleCatalogRecord | null;
};

function VehicleTypeFormDrawer({ isOpen, onClose, onCreate, onUpdate, row }: VehicleTypeFormDrawerProps) {
  const [form, setForm] = useState({ code: "", description: "", isActive: "false", name: "", canonicalVehicleTypeId: "" });
  const [formError, setFormError] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const isEditMode = Boolean(row);
  const [canonicalTypes, setCanonicalTypes] = useState<Array<{ vehicleTypeId: string; code: string; name: string }>>([]);

  useEffect(() => {
    if (!isOpen || row) return;
    let mounted = true;
    void getPublicPricingVehicleTypes().then((response) => {
      if (mounted) setCanonicalTypes(response.data);
    }).catch((error: unknown) => {
      if (mounted) setFormError(error instanceof Error ? error.message : "Không tải được phân loại xe chuẩn.");
    });
    return () => { mounted = false; };
  }, [isOpen, row]);

  useEffect(() => {
    if (!isOpen) return;

    setForm({
      canonicalVehicleTypeId: row?.canonicalVehicleTypeId ?? "",
      code: row?.code ?? "",
      description: row?.description ?? "",
      isActive: row?.status === "active" ? "true" : "false",
      name: row?.name ?? ""
    });
    setFormError("");
    setIsSubmitting(false);
  }, [isOpen, row]);

  const updateField = (field: keyof typeof form, value: string) => {
    setForm((current) => ({ ...current, [field]: value }));
    setFormError("");
  };

  const validateForm = () => {
    if (!isEditMode && !form.canonicalVehicleTypeId) return "Vui lòng chọn phân loại xe chuẩn.";
    if (!form.code.trim()) return "Vui lòng nhập mã loại xe.";
    if (!form.name.trim()) return "Vui lòng nhập tên loại xe.";
    return "";
  };

  const handleSubmit = async () => {
    const validationMessage = validateForm();
    if (validationMessage) {
      setFormError(validationMessage);
      return;
    }

    const payload = {
      canonicalVehicleTypeId: form.canonicalVehicleTypeId || null,
      code: form.code.trim().toUpperCase(),
      description: form.description.trim() || null,
      isActive: form.isActive === "true",
      name: form.name.trim()
    };

    try {
      setIsSubmitting(true);
      setFormError("");

      if (row) {
        await onUpdate(row.id, payload);
      } else {
        await onCreate(payload);
      }

      onClose();
    } catch (error) {
      setFormError(error instanceof Error ? error.message : "Không thể lưu loại phương tiện.");
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <Drawer
      open={isOpen}
      title={isEditMode ? "Cập nhật loại phương tiện" : "Thêm loại phương tiện"}
      description="Loại phương tiện dùng cho luồng vào ra, khu vực gửi xe và quy tắc giá."
      width="md"
      onClose={onClose}
      actions={
        <div className="tw-grid tw-grid-cols-2 tw-gap-3">
          <button className="tw-min-h-11 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-font-extrabold tw-text-vm-slate-700" type="button" onClick={onClose}>
            Hủy
          </button>
          <button className="tw-inline-flex tw-min-h-11 tw-items-center tw-justify-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-primary tw-bg-vm-primary tw-font-extrabold tw-text-white disabled:tw-cursor-not-allowed disabled:tw-opacity-60" type="button" disabled={isSubmitting} onClick={handleSubmit}>
            {isSubmitting ? <i className="fas fa-spinner fa-spin" /> : null}
            {isSubmitting ? "Đang lưu..." : isEditMode ? "Lưu thay đổi" : "Thêm loại xe"}
          </button>
        </div>
      }
    >
      <div className="tw-grid tw-gap-4">
        {formError ? (
          <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-red-100 tw-bg-red-50 tw-px-4 tw-py-3 tw-text-[0.88rem] tw-font-bold tw-text-red-600">
            {formError}
          </div>
        ) : null}
        {!isEditMode ? <label className="tw-grid tw-gap-2"><span className="tw-font-bold">Phân loại xe chuẩn</span><SelectMenu ariaLabel="Phân loại xe chuẩn" value={form.canonicalVehicleTypeId} options={[{ label: "Chọn phân loại", value: "" }, ...canonicalTypes.map((item) => ({ label: item.name, value: item.vehicleTypeId }))]} onChange={(value) => { const canonical = canonicalTypes.find((item) => item.vehicleTypeId === value); setForm((current) => ({ ...current, canonicalVehicleTypeId: value, code: current.code || canonical?.code || "", name: current.name || canonical?.name || "" })); }} /></label> : null}
        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.86rem] tw-font-extrabold tw-text-vm-slate-700">Mã loại xe</span>
          <input
            className="tw-min-h-12 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3 tw-font-bold tw-uppercase tw-text-vm-slate-900 focus:tw-border-vm-primary focus:tw-outline-none focus:tw-shadow-vm-focus"
            value={form.code}
            onChange={(event) => updateField("code", event.target.value)}
            placeholder="VD: MOTORBIKE"
          />
        </label>
        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.86rem] tw-font-extrabold tw-text-vm-slate-700">Tên loại xe</span>
          <input
            className="tw-min-h-12 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3 tw-font-bold tw-text-vm-slate-900 focus:tw-border-vm-primary focus:tw-outline-none focus:tw-shadow-vm-focus"
            value={form.name}
            onChange={(event) => updateField("name", event.target.value)}
          />
        </label>
        {isEditMode ? (
          <div className="tw-grid tw-gap-2">
            <span className="tw-text-[0.86rem] tw-font-extrabold tw-text-vm-slate-700">Trạng thái</span>
            <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-px-3 tw-py-3">
              <strong className={form.isActive === "true" ? "tw-text-green-700" : "tw-text-red-600"}>{row?.status === "draft" ? "Nháp" : form.isActive === "true" ? "Đang hoạt động" : "Ngừng dùng"}</strong>
              <small className="tw-mt-1 tw-block tw-font-semibold tw-text-vm-slate-500">Dùng thao tác Kích hoạt lại hoặc Ngừng dùng bên ngoài biểu mẫu để hệ thống kiểm tra dữ liệu liên quan.</small>
            </div>
          </div>
        ) : (
          <label className="tw-grid tw-gap-2">
            <span className="tw-text-[0.86rem] tw-font-extrabold tw-text-vm-slate-700">Trạng thái</span>
            <SelectMenu ariaLabel="Trạng thái danh mục"
                  triggerClassName={"tw-min-h-12 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3 tw-font-bold tw-text-vm-slate-900 focus:tw-border-vm-primary focus:tw-outline-none focus:tw-shadow-vm-focus"}
                  value={form.isActive}
                  onChange={(selectedValue) => updateField("isActive", selectedValue)}
                  options={[{ label: "Nháp — chưa áp dụng", value: "false" }]} portal clearValue="" />
          </label>
        )}
        <label className="tw-grid tw-gap-2">
          <span className="tw-text-[0.86rem] tw-font-extrabold tw-text-vm-slate-700">Mô tả</span>
          <textarea
            className="tw-min-h-[120px] tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3 tw-py-3 tw-font-bold tw-text-vm-slate-900 focus:tw-border-vm-primary focus:tw-outline-none focus:tw-shadow-vm-focus"
            value={form.description}
            onChange={(event) => updateField("description", event.target.value)}
          />
        </label>
      </div>
    </Drawer>
  );
}

export function TicketListPage() {
  const toast = useToast();
  const { confirm, confirmationDialog } = useConfirmDialog();
  const bulk = useBulkAction();
  const [bulkEditOpen, setBulkEditOpen] = useState(false);
  const { user } = useAuth();
  const canManagePartnerCatalog = hasAnyPermission(user, ["PARKING_SCOPE_PARTNER"]);
  const canCreate = canManagePartnerCatalog && hasAnyPermission(user, ["TICKET_TYPE_CREATE_ALL"]);
  const canUpdate = canManagePartnerCatalog && hasAnyPermission(user, ["TICKET_TYPE_UPDATE_ALL"]);
  const canDelete = canManagePartnerCatalog && hasAnyPermission(user, ["TICKET_TYPE_DELETE_ALL"]);
  const lotScope = useParkingLotCatalogScope();
  const [records, setRecords] = useState<TicketCatalogRecord[]>([]);
  const revisions = useCatalogRevisionList("TICKET_TYPE");
  const [activeStatus, setActiveStatus] = useState<CatalogStatusTabValue>("active");
  const [statusValue, setStatusValue] = useState("all");
  const [priceRuleValue, setPriceRuleValue] = useState("all");
  const [searchValue, setSearchValue] = useState("");
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [editingRecord, setEditingRecord] = useState<TicketCatalogRecord | null>(null);
  const [isFormOpen, setIsFormOpen] = useState(false);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState("");
  const [successMessage, setSuccessMessage] = useState("");
  const [currentPage, setCurrentPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);

  const ticketGuideEnabled = !isLoading && !lotScope.loading && Boolean(lotScope.selectedLot) && (canCreate || canUpdate);
  useUserGuideActivation("CATALOG_TICKET_TYPE_SETUP", ticketGuideEnabled);

  const sourceLotRecords = lotScope.selectedLot && lotScope.availability
    ? records.filter((row) => row.organizationId === lotScope.selectedLot?.organizationId)
      .map((row) => row.status !== "draft" && lotScope.availability?.excludedTicketTypeIds.includes(row.id)
        ? { ...row, status: "inactive" as const } : row)
    : canManagePartnerCatalog ? records.filter((row) => !lotScope.selectedLot || row.organizationId === lotScope.selectedLot.organizationId) : [];
  const lotRecords = withRevisionRows(sourceLotRecords, revisions.revisions, (source, item) => ({
    ...namedRevisionRow(source, item), isActive: false,
  }));
  const filteredRecords = lotRecords.filter((row) => {
    const matchesTab = activeStatus === "all" ? true : row.status === activeStatus;
    const matchesStatus = statusValue === "all" ? true : row.status === (statusValue as CatalogStatus);
    const matchesPrice =
      priceRuleValue === "all" ? true : priceRuleValue === "has-price" ? row.priceRuleCount > 0 : row.priceRuleCount === 0;

    return matchesTab && matchesStatus && matchesPrice && matchesText([row.code, row.name, row.duration, row.description], searchValue);
  });

  const page = getPageItems<TicketCatalogRecord>(filteredRecords, currentPage, pageSize);
  const canEditTicket = (row: TicketCatalogRecord) => {
    const master = records.find((item) => item.id === row.id);
    return canUpdate && master?.status === "draft";
  };
  const selection = useListSelection(filteredRecords.filter((row) => !row.revision).map((row) => row.id), page.items.filter((row) => !row.revision).map((row) => row.id), JSON.stringify([lotScope.selectedLotId, activeStatus, statusValue, priceRuleValue, searchValue]));
  const selectedTickets = filteredRecords.filter((row) => selection.selectedIds.has(row.id));
  const canEditSelectedTickets = selectedTickets.length > 0 && selectedTickets.every(canEditTicket);
  useEffect(() => { if (!canEditSelectedTickets) setBulkEditOpen(false); }, [canEditSelectedTickets]);
  const effectiveSelectedId = filteredRecords.some((row) => row.id === selectedId) ? selectedId : filteredRecords[0]?.id ?? null;
  const selectedRecord = filteredRecords.find((row) => row.id === effectiveSelectedId) ?? null;
  const selectedMasterRecord = selectedRecord?.revision ? null : selectedRecord;

  const loadTicketTypes = async () => {
    setIsLoading(true);
    setErrorMessage("");

    try {
      const [ticketResponse, priceRuleResponse] = await Promise.all([getTicketTypes(), getPriceRules()]);
      const priceRuleCounts = new Map<string, number>();

      priceRuleResponse.data.forEach((rule) => {
        if (!rule.ticketTypeId || rule.isActive === false) return;
        priceRuleCounts.set(rule.ticketTypeId, (priceRuleCounts.get(rule.ticketTypeId) ?? 0) + 1);
      });

      const mappedRecords = ticketResponse.data.map((ticketType) => mapTicketType(ticketType, priceRuleCounts));
      setRecords(mappedRecords);
      setSelectedId((currentId) => currentId ?? mappedRecords[0]?.id ?? null);
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : "Không thể tải danh sách loại vé.");
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (currentPage !== page.safeCurrentPage) {
      setCurrentPage(page.safeCurrentPage);
    }
  }, [currentPage, page.safeCurrentPage]);

  useEffect(() => {
    void loadTicketTypes();
  }, []);

  const resetFilters = () => {
    setActiveStatus("active");
    setStatusValue("all");
    setPriceRuleValue("all");
    setSearchValue("");
    setCurrentPage(1);
  };

  const upsertRecord = (record: TicketCatalogRecord) => {
    setRecords((currentRecords) => {
      const exists = currentRecords.some((currentRecord) => currentRecord.id === record.id);
      if (exists) {
        return currentRecords.map((currentRecord) => (currentRecord.id === record.id ? record : currentRecord));
      }

      return [record, ...currentRecords];
    });
    setSelectedId(record.id);
  };

  const mapSingleTicketType = (ticketType: TicketTypeApiResponse) => {
    const existingPriceRuleCounts = new Map(records.map((record) => [record.id, record.priceRuleCount]));
    return mapTicketType(ticketType, existingPriceRuleCounts);
  };

  const handleOpenCreate = () => {
    setEditingRecord(null);
    setIsFormOpen(true);
  };

  const handleOpenEdit = (row: TicketCatalogRecord) => {
    if (!canEditTicket(row)) return;
    setEditingRecord(row);
    setIsFormOpen(true);
  };

  const handleCreateTicketType = async (payload: CreateTicketTypeRequest) => {
    const response = await createTicketType(payload, lotScope.selectedLotId);
    upsertRecord(mapSingleTicketType(response.data));
    setActiveStatus("draft");
    setStatusValue("all");
    setSuccessMessage(response.message || "Đã lưu loại vé nháp.");
    setCurrentPage(1);
  };

  const handleUpdateTicketType = async (id: string, payload: UpdateTicketTypeRequest) => {
    const response = await updateTicketType(id, payload);
    upsertRecord(mapSingleTicketType(response.data));
    setSuccessMessage(response.message || "Cập nhật loại vé thành công.");
  };

  async function publishAndApplyTicket(row: TicketCatalogRecord) {
    const master = records.find((record) => record.id === row.id);
    if (master?.status !== "active") {
      const response = await activateTicketType(row.id);
      upsertRecord(mapSingleTicketType(response.data));
    }
    if (lotScope.selectedLotId) {
      try { await lotScope.updateAvailability("ticket", row.id, true); }
      catch (error) {
        await lotScope.refreshAvailability(lotScope.selectedLotId).catch(() => undefined);
        throw new Error(`Loại vé đã được công bố nhưng chưa áp dụng tại bãi: ${error instanceof Error ? error.message : "Hãy thử lại"}`);
      }
    }
  }

  const handleActivateTicketType = async (row: TicketCatalogRecord) => {
    if (!await confirm({ title: "Kích hoạt loại vé", message: lotScope.selectedLot ? `Công bố và áp dụng ${row.name} tại ${lotScope.selectedLot.name}?` : `Công bố ${row.name} cho Partner?` })) return;
    try {
      setErrorMessage("");
      await publishAndApplyTicket(row);
      setActiveStatus("all");
      setSuccessMessage(lotScope.selectedLot ? "Đã kích hoạt loại vé tại bãi đang chọn." : "Đã công bố loại vé cho Partner.");
    } catch (error) { setErrorMessage(error instanceof Error ? error.message : "Không thể kích hoạt loại vé."); }
  };

  async function activateSelectedTickets() {
    const targets = filteredRecords.filter((row) => selection.selectedIds.has(row.id));
    if (!await confirm({ title: "Kích hoạt các loại vé đã chọn", message: `Công bố và áp dụng ${targets.length} loại vé tại ${lotScope.selectedLot?.name ?? "Partner"}?` })) return;
    const results = await bulk.run(targets, (row) => row.name, publishAndApplyTicket);
    selection.setSelectedIds(results.filter((result) => !result.success).map((result) => result.id));
  }

  async function editSelectedTickets(_field: string, value: string) {
    if (!canEditSelectedTickets) { toast.error("Không thể sửa lựa chọn có cấu hình đang áp dụng hoặc không có quyền cập nhật."); setBulkEditOpen(false); return; }
    const targets = filteredRecords.filter((row) => selection.selectedIds.has(row.id));
    const results = await bulk.run(targets, (row) => row.name, async (row) => {
      const response = await updateTicketType(row.id, { code: row.code, name: row.name, description: value });
      upsertRecord(mapSingleTicketType(response.data));
    });
    selection.setSelectedIds(results.filter((result) => !result.success).map((result) => result.id));
    setBulkEditOpen(false);
  }

  const handleDeactivateTicketType = async (row: TicketCatalogRecord) => {
    try {
      setErrorMessage("");
      const response = await deactivateTicketType(row.id);
      upsertRecord({ ...row, status: "inactive" });
      setSuccessMessage(response.message || "Ngừng dùng loại vé thành công.");
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : "Không thể ngừng dùng loại vé.");
    }
  };

  return (
    <CatalogPageShell>
      <RevisionListNotice loading={revisions.loading} error={revisions.error} onRetry={() => void revisions.refresh()} />
      <CatalogRevisionDrawer kind="TICKET_TYPE" revisionId={revisions.openId} onClose={revisions.close} onChanged={(item) => { revisions.update(item); if (item.state === "PUBLISHED") { setActiveStatus("active"); setStatusValue("all"); setSelectedId(item.publishedId ?? item.sourceId); void loadTicketTypes(); } }} />
      <div {...userGuideAnchorProps("CATALOG_TICKET.HEADER")}>
        <CatalogHeader createLabel="Thêm loại vé" guideCode="CATALOG_TICKET_TYPE_SETUP" guideEnabled={ticketGuideEnabled} title="Loại vé" onCreateClick={canCreate ? handleOpenCreate : undefined} exportAction={<ListExportButton source={{ dataset: "ticket-types", contextFilters: [...exportEq("parkingLotId", lotScope.selectedLotId), ...exportEq("organizationId", lotScope.selectedLot?.organizationId)], pageKeys: page.items.filter(row => !row.revision).map(row => row.id), filters: [...exportSearch(["code", "name", "description"], searchValue), ...exportEq("status", statusValue === "all" ? "all" : statusValue.toUpperCase()), ...exportEq("status", activeStatus === "all" ? "all" : activeStatus.toUpperCase()), ...exportEq("hasPrice", priceRuleValue === "has-price" ? "true" : priceRuleValue === "all" ? "all" : "false")] }} />} />
      </div>
      <div {...userGuideAnchorProps("CATALOG_TICKET.LOT_SCOPE")}>
        <ParkingLotCatalogControls
        canConfigure={canUpdate}
        excludedIds={lotScope.availability?.excludedTicketTypeIds ?? []}
        items={records.filter((row) => row.organizationId === lotScope.selectedLot?.organizationId)}
        kind="ticket"
        lots={lotScope.lots}
        onLotChange={(id) => { lotScope.setSelectedLotId(id); setCurrentPage(1); setSelectedId(null); }}
        onSetEnabled={(id, enabled) => lotScope.updateAvailability("ticket", id, enabled)}
          selectedLot={lotScope.selectedLot}
        />
      </div>
      {lotScope.error ? <p className="tw-m-0 tw-rounded-vm-md tw-bg-red-50 tw-p-3 tw-text-red-700" role="alert">{lotScope.error}</p> : null}
      {!lotScope.loading && lotScope.lots.length === 0 ? <p className="tw-m-0 tw-text-vm-slate-600">Chưa có bãi xe nào trong phạm vi được cấp.</p> : null}
      {records.some((row) => !row.organizationId) ? <p className="tw-m-0 tw-rounded-vm-md tw-bg-amber-50 tw-p-3 tw-text-amber-800" role="alert">Backend chưa trả thông tin Partner của loại vé. Vui lòng khởi động lại backend phiên bản mới.</p> : null}
      {lotRecords.some((row) => row.status === "draft") ? <div role="status" className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3 tw-rounded-vm-md tw-bg-amber-50 tw-p-3 tw-text-amber-900">Có {lotRecords.filter((row) => row.status === "draft").length} loại vé nháp chưa áp dụng. <Button size="sm" variant="secondary" onClick={() => { setActiveStatus("draft"); setStatusValue("all"); setCurrentPage(1); }}>Xem nháp</Button></div> : null}
      <CatalogMetricGrid items={buildTicketMetrics(lotRecords)} />
      <CatalogStatusTabs activeValue={activeStatus} counts={getStatusCounts(lotRecords)} onChange={(value) => {
        setActiveStatus(value);
        setCurrentPage(1);
      }} />

      <div className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)_minmax(290px,0.34fr)] tw-items-start tw-gap-[0.9rem] max-[1360px]:tw-grid-cols-1">
        <main data-user-guide-anchor="CATALOG_TICKET.LIST" className="tw-min-w-0 tw-overflow-hidden tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-shadow-[0_14px_36px_rgba(15,23,42,0.05)]">
          <CatalogToolbar
            variant="ticket"
            searchPlaceholder="Tìm mã, tên loại vé..."
            searchValue={searchValue}
            onSearchChange={(value) => {
              setSearchValue(value);
              setCurrentPage(1);
            }}
            onReset={resetFilters}
          >
            <CatalogFilterSelect
              label="Trạng thái"
              options={statusOptions}
              value={statusValue}
              onChange={(value) => {
                setStatusValue(value);
                setCurrentPage(1);
              }}
            />
            <CatalogFilterSelect
              label="Áp dụng giá"
              options={priceRuleOptions}
              value={priceRuleValue}
              onChange={(value) => {
                setPriceRuleValue(value);
                setCurrentPage(1);
              }}
            />
          </CatalogToolbar>

          {successMessage ? (
            <div className="tw-m-4 tw-rounded-vm-md tw-border tw-border-solid tw-border-green-100 tw-bg-green-50 tw-px-4 tw-py-3 tw-text-[0.9rem] tw-font-bold tw-text-green-700">
              {successMessage}
            </div>
          ) : null}
          {errorMessage ? (
            <div className="tw-m-4 tw-rounded-vm-md tw-border tw-border-solid tw-border-red-100 tw-bg-red-50 tw-px-4 tw-py-3 tw-text-[0.9rem] tw-font-bold tw-text-red-600">
              {errorMessage}
            </div>
          ) : null}
          {isLoading ? (
            <div className="tw-px-4 tw-py-5 tw-text-[0.92rem] tw-font-bold tw-text-vm-slate-500">Đang tải dữ liệu loại vé...</div>
          ) : null}
          <TicketCatalogTable
            selection={selection}
            selectionBusy={bulk.busy}
            guideAnchorKey="CATALOG_TICKET.LIST"
            rows={page.items}
            selectedId={effectiveSelectedId}
            onSelect={(id) => { setSelectedId(id); if (isRevisionRowId(id)) revisions.open(id); }}
          />
          <BulkActionBar count={selection.selectedIds.size} busy={bulk.busy} onClear={selection.clear} actions={canUpdate ? [{ label: "Kích hoạt đã chọn", onClick: () => void activateSelectedTickets() }, ...(canEditSelectedTickets ? [{ label: "Sửa đã chọn", onClick: () => setBulkEditOpen(true) }] : [])] : []} />
          <CatalogPagination
            currentPage={page.safeCurrentPage}
            endIndex={page.endDisplayIndex}
            onPageChange={setCurrentPage}
            onPageSizeChange={(value) => {
              setPageSize(value);
              setCurrentPage(1);
            }}
            pageSize={pageSize}
            startIndex={page.startDisplayIndex}
            totalPages={page.totalPages}
            totalRecords={filteredRecords.length}
          />
        </main>

        <TicketDetailPanel
          revisionAction={selectedMasterRecord ? <CreateRevisionButton kind="TICKET_TYPE" sourceId={selectedMasterRecord.id} parkingLotId={lotScope.selectedLotId} active={records.find((record) => record.id === selectedMasterRecord.id)?.status === "active"} onCreated={(item) => { setActiveStatus("draft"); setStatusValue("all"); setCurrentPage(1); setSelectedId(revisionRowId(item)); revisions.created(item); }} /> : null}
          guideAnchorKey="CATALOG_TICKET.DETAIL"
          row={selectedMasterRecord}
          onEdit={selectedMasterRecord && canEditTicket(selectedMasterRecord) ? handleOpenEdit : undefined}
          onActivate={canUpdate ? handleActivateTicketType : undefined}
          onDeactivate={canDelete ? handleDeactivateTicketType : undefined}
        />
      </div>
      <TicketTypeFormDrawer
        isOpen={isFormOpen && (!editingRecord || canEditTicket(editingRecord))}
        row={editingRecord}
        onClose={() => setIsFormOpen(false)}
        onCreate={handleCreateTicketType}
        onUpdate={handleUpdateTicketType}
      />
      {confirmationDialog}
      <BulkEditDialog open={bulkEditOpen} count={selection.selectedIds.size} busy={bulk.busy} onClose={() => setBulkEditOpen(false)} onSave={editSelectedTickets} itemLabel="loại vé" fields={[{ id: "description", label: "Mô tả", type: "text", allowEmpty: true }]} />
    </CatalogPageShell>
  );
}

export function VehicleListPage() {
  const { confirm, confirmationDialog } = useConfirmDialog();
  const bulk = useBulkAction();
  const [bulkEditOpen, setBulkEditOpen] = useState(false);
  const { user } = useAuth();
  const toast = useToast();
  const canManagePartnerCatalog = hasAnyPermission(user, ["PARKING_SCOPE_PARTNER"]);
  const canCreate = canManagePartnerCatalog && hasAnyPermission(user, ["VEHICLE_TYPE_CREATE_ALL"]);
  const canUpdate = hasAnyPermission(user, ["VEHICLE_TYPE_UPDATE_ALL"]);
  const canStopVehicleService = hasAnyPermission(user, ["VEHICLE_TYPE_UPDATE_ALL"]);
  const canDiscardDraft = canManagePartnerCatalog && hasAnyPermission(user, ["VEHICLE_TYPE_DELETE_ALL"]);
  const lotScope = useParkingLotCatalogScope();
  const [records, setRecords] = useState<VehicleCatalogRecord[]>([]);
  const revisions = useCatalogRevisionList("VEHICLE_TYPE");
  const [statusValue, setStatusValue] = useState("active");
  const [searchValue, setSearchValue] = useState("");
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [editingRecord, setEditingRecord] = useState<VehicleCatalogRecord | null>(null);
  const [isFormOpen, setIsFormOpen] = useState(false);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState("");
  const [deactivationTarget, setDeactivationTarget] = useState<VehicleCatalogRecord | null>(null);
  const [deactivationImpact, setDeactivationImpact] = useState<VehicleTypeDeactivationImpact | null>(null);
  const [deactivationScope, setDeactivationScope] = useState("");
  const [isImpactLoading, setIsImpactLoading] = useState(false);
  const [isDeactivating, setIsDeactivating] = useState(false);
  const [currentPage, setCurrentPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);

  const vehicleGuideEnabled = !isLoading && !lotScope.loading && Boolean(lotScope.selectedLot) && (canCreate || canUpdate);
  useUserGuideActivation("CATALOG_VEHICLE_TYPE_SETUP", vehicleGuideEnabled);

  const sourceLotRecords = lotScope.selectedLot && lotScope.availability
    ? records
      .filter((row) => row.organizationId === lotScope.selectedLot?.organizationId)
      .map((row) => row.status !== "draft" && lotScope.availability?.excludedVehicleTypeIds.includes(row.id)
        ? { ...row, status: "inactive" as const }
        : row)
    : canManagePartnerCatalog ? records.filter((row) => !lotScope.selectedLot || row.organizationId === lotScope.selectedLot.organizationId) : [];
  const lotRecords = withRevisionRows(sourceLotRecords, revisions.revisions, (source, item) => ({
    ...namedRevisionRow(source, item), isActive: false,
  }));
  const filteredRecords = lotRecords.filter((row) => {
    const matchesStatus = statusValue === "all" ? true : row.status === (statusValue as CatalogStatus);

    return matchesStatus && matchesText([row.code, row.name, row.description], searchValue);
  });

  const page = getPageItems<VehicleCatalogRecord>(filteredRecords, currentPage, pageSize);
  const canEditVehicle = (row: VehicleCatalogRecord) => {
    const master = records.find((item) => item.id === row.id);
    return canUpdate && master !== undefined && master.status !== "active";
  };
  const selection = useListSelection(filteredRecords.filter((row) => !row.revision).map((row) => row.id), page.items.filter((row) => !row.revision).map((row) => row.id), JSON.stringify([lotScope.selectedLotId, statusValue, searchValue]));
  const selectedVehicles = filteredRecords.filter((row) => selection.selectedIds.has(row.id));
  const canEditSelectedVehicles = canManagePartnerCatalog && selectedVehicles.length > 0 && selectedVehicles.every(canEditVehicle);
  useEffect(() => { if (!canEditSelectedVehicles) setBulkEditOpen(false); }, [canEditSelectedVehicles]);
  const effectiveSelectedId = filteredRecords.some((row) => row.id === selectedId) ? selectedId : filteredRecords[0]?.id ?? null;
  const selectedRecord = filteredRecords.find((row) => row.id === effectiveSelectedId) ?? null;
  const selectedMasterRecord = selectedRecord?.revision ? null : selectedRecord;
  const canActivateSelectedRecord = Boolean(selectedRecord) && (
    selectedRecord?.isActive
      ? canStopVehicleService
      : canManagePartnerCatalog && canUpdate
  );

  const loadVehicleTypes = async () => {
    setIsLoading(true);
    setErrorMessage("");

    try {
      const [vehicleResponse, priceRuleResponse] = await Promise.all([getVehicleTypes(), getPriceRules()]);
      const priceRuleCounts = new Map<string, number>();

      priceRuleResponse.data.forEach((rule) => {
        if (!rule.vehicleTypeId || rule.isActive === false) return;
        priceRuleCounts.set(rule.vehicleTypeId, (priceRuleCounts.get(rule.vehicleTypeId) ?? 0) + 1);
      });

      const mappedRecords = vehicleResponse.data.map((vehicleType) => mapVehicleType(vehicleType, priceRuleCounts));
      setRecords(mappedRecords);
      setSelectedId((currentId) => currentId ?? mappedRecords[0]?.id ?? null);
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : "Không thể tải danh sách loại phương tiện.");
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (currentPage !== page.safeCurrentPage) {
      setCurrentPage(page.safeCurrentPage);
    }
  }, [currentPage, page.safeCurrentPage]);

  useEffect(() => {
    void loadVehicleTypes();
  }, []);

  const resetFilters = () => {
    setStatusValue("active");
    setSearchValue("");
    setCurrentPage(1);
  };

  const upsertRecord = (record: VehicleCatalogRecord) => {
    setRecords((currentRecords) => {
      const exists = currentRecords.some((currentRecord) => currentRecord.id === record.id);
      if (exists) {
        return currentRecords.map((currentRecord) => (currentRecord.id === record.id ? record : currentRecord));
      }

      return [record, ...currentRecords];
    });
    setSelectedId(record.id);
  };

  const mapSingleVehicleType = (vehicleType: VehicleTypeApiResponse) => {
    const existingPriceRuleCounts = new Map(records.map((record) => [record.id, record.priceRuleCount]));
    return mapVehicleType(vehicleType, existingPriceRuleCounts);
  };

  const handleOpenCreate = () => {
    setEditingRecord(null);
    setIsFormOpen(true);
  };

  const handleOpenEdit = (row: VehicleCatalogRecord) => {
    if (!canEditVehicle(row)) return;
    setEditingRecord(row);
    setIsFormOpen(true);
  };

  const handleCreateVehicleType = async (payload: CreateVehicleTypeRequest) => {
    const response = await createVehicleType(payload, lotScope.selectedLotId);
    upsertRecord(mapSingleVehicleType(response.data));
    setStatusValue("draft");
    toast.success(response.message || "Đã lưu loại phương tiện nháp.", "Lưu nháp thành công");
    setCurrentPage(1);
  };

  const handleUpdateVehicleType = async (id: string, payload: UpdateVehicleTypeRequest) => {
    const response = await updateVehicleType(id, payload, lotScope.selectedLotId);
    upsertRecord(mapSingleVehicleType(response.data));
    toast.success(response.message || "Cập nhật loại phương tiện thành công.", "Cập nhật thành công");
  };

  async function publishAndApplyVehicle(row: VehicleCatalogRecord) {
    const master = records.find((record) => record.id === row.id);
    if (!master?.isActive) {
      if (!canManagePartnerCatalog) throw new Error("Partner Admin cần công bố loại phương tiện trước khi áp dụng tại bãi");
      const response = await activateVehicleType(row.id);
      upsertRecord(mapSingleVehicleType(response.data));
    }
    if (lotScope.selectedLotId) {
      try { await lotScope.updateVehicleAvailabilityAtLot(lotScope.selectedLotId, row.id, true); }
      catch (error) {
        await lotScope.refreshAvailability(lotScope.selectedLotId).catch(() => undefined);
        throw new Error(`Loại phương tiện đã được công bố nhưng chưa áp dụng tại bãi: ${error instanceof Error ? error.message : "Hãy thử lại"}`);
      }
    }
  }

  const handleActivateVehicleType = async (row: VehicleCatalogRecord) => {
    if (!await confirm({ title: "Kích hoạt loại phương tiện", message: lotScope.selectedLot ? `Công bố và áp dụng ${row.name} tại ${lotScope.selectedLot.name}?` : `Công bố ${row.name} cho Partner?` })) return;
    try {
      setErrorMessage("");
      await publishAndApplyVehicle(row);
      setStatusValue("all");
      toast.success(lotScope.selectedLot ? `Đã kích hoạt ${row.name} tại ${lotScope.selectedLot.name}.` : "Đã công bố loại phương tiện cho Partner.", "Kích hoạt thành công");
    } catch (error) { setErrorMessage(error instanceof Error ? error.message : "Không thể kích hoạt loại phương tiện."); }
  };

  async function activateSelectedVehicles() {
    const targets = filteredRecords.filter((row) => selection.selectedIds.has(row.id));
    if (!await confirm({ title: "Kích hoạt các loại phương tiện đã chọn", message: `Công bố và áp dụng ${targets.length} loại phương tiện tại ${lotScope.selectedLot?.name ?? "Partner"}?` })) return;
    const results = await bulk.run(targets, (row) => row.name, publishAndApplyVehicle);
    selection.setSelectedIds(results.filter((result) => !result.success).map((result) => result.id));
  }

  async function editSelectedVehicles(_field: string, value: string) {
    if (!canEditSelectedVehicles) { toast.error("Không thể sửa lựa chọn có cấu hình đang áp dụng hoặc không có quyền cập nhật."); setBulkEditOpen(false); return; }
    const targets = filteredRecords.filter((row) => selection.selectedIds.has(row.id));
    const results = await bulk.run(targets, (row) => row.name, async (row) => {
      const response = await updateVehicleType(row.id, { canonicalVehicleTypeId: row.canonicalVehicleTypeId, code: row.code, name: row.name, description: value }, lotScope.selectedLotId);
      upsertRecord(mapSingleVehicleType(response.data));
    });
    selection.setSelectedIds(results.filter((result) => !result.success).map((result) => result.id));
    setBulkEditOpen(false);
  }

  const handleDeactivateVehicleType = async (row: VehicleCatalogRecord) => {
    if (row.status === "draft") {
      try {
        await deactivateVehicleType(row.id);
        upsertRecord({ ...row, status: "inactive", isActive: false });
        toast.success("Đã bỏ bản nháp loại phương tiện.");
      } catch (error) {
        setErrorMessage(error instanceof Error ? error.message : "Không thể bỏ bản nháp.");
      }
      return;
    }
    setDeactivationTarget(row);
    setDeactivationImpact(null);
    setDeactivationScope(
      canManagePartnerCatalog
        ? lotScope.selectedLotId || "all"
        : lotScope.lots.length === 1
          ? lotScope.lots[0].parkingLotId
          : "",
    );
    setIsImpactLoading(true);
    setErrorMessage("");
    try {
      const response = await getVehicleTypeDeactivationImpact(row.id);
      setDeactivationImpact(response.data);
    } catch (error) {
      setDeactivationTarget(null);
      setErrorMessage(error instanceof Error ? error.message : "Không thể ngừng dùng loại phương tiện.");
    } finally {
      setIsImpactLoading(false);
    }
  };

  const closeDeactivationDialog = () => {
    if (isDeactivating) return;
    setDeactivationTarget(null);
    setDeactivationImpact(null);
    setDeactivationScope("");
  };

  const confirmDeactivateVehicleType = async () => {
    if (!deactivationTarget || !deactivationImpact || !deactivationScope) return;

    setIsDeactivating(true);
    setErrorMessage("");
    try {
      if (deactivationScope === "all") {
        await lotScope.updateVehicleAvailabilityForAllLots(deactivationTarget.id, false);
      } else {
        await lotScope.updateVehicleAvailabilityAtLot(deactivationScope, deactivationTarget.id, false);
      }
      const scopeLabel = deactivationScope === "all"
        ? "tất cả bãi thuộc Partner"
        : lotScope.lots.find((lot) => lot.parkingLotId === deactivationScope)?.name ?? "bãi đã chọn";
      toast.success(
        `Đã ngừng phục vụ ${deactivationTarget.name} tại ${scopeLabel}. Vé còn hiệu lực và phiên đang gửi vẫn được phục vụ đến khi kết thúc.`,
        "Cập nhật thành công",
      );
      setDeactivationTarget(null);
      setDeactivationImpact(null);
      setDeactivationScope("");
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : "Không thể ngừng dùng loại phương tiện.");
    } finally {
      setIsDeactivating(false);
    }
  };

  return (
    <CatalogPageShell>
      <RevisionListNotice loading={revisions.loading} error={revisions.error} onRetry={() => void revisions.refresh()} />
      <CatalogRevisionDrawer kind="VEHICLE_TYPE" revisionId={revisions.openId} onClose={revisions.close} onChanged={(item) => { revisions.update(item); if (item.state === "PUBLISHED") { setStatusValue("active"); setSelectedId(item.publishedId ?? item.sourceId); void loadVehicleTypes(); } }} />
      <div {...userGuideAnchorProps("CATALOG_VEHICLE.HEADER")}>
        <CatalogHeader createLabel="Thêm loại xe" guideCode="CATALOG_VEHICLE_TYPE_SETUP" guideEnabled={vehicleGuideEnabled} title="Loại phương tiện" onCreateClick={canCreate ? handleOpenCreate : undefined} exportAction={<ListExportButton source={{ dataset: "vehicle-types", contextFilters: [...exportEq("parkingLotId", lotScope.selectedLotId), ...exportEq("organizationId", lotScope.selectedLot?.organizationId)], pageKeys: page.items.filter(row => !row.revision).map(row => row.id), filters: [...exportSearch(["code", "name", "description"], searchValue), ...exportEq("lifecycleStatus", statusValue === "all" ? "all" : statusValue.toUpperCase())] }} />} />
      </div>
      <div {...userGuideAnchorProps("CATALOG_VEHICLE.LOT_SCOPE")}>
        <ParkingLotCatalogControls
        canConfigure={false}
        drainingIds={lotScope.availability?.drainingVehicleTypeIds ?? []}
        excludedIds={lotScope.availability?.excludedVehicleTypeIds ?? []}
        items={records.filter((row) => row.organizationId === lotScope.selectedLot?.organizationId)}
        kind="vehicle"
        lots={lotScope.lots}
        onLotChange={(id) => { lotScope.setSelectedLotId(id); setCurrentPage(1); setSelectedId(null); }}
        onSetEnabled={(id, enabled) => lotScope.updateAvailability("vehicle", id, enabled)}
          selectedLot={lotScope.selectedLot}
        />
      </div>
      {lotScope.error ? <p className="tw-m-0 tw-rounded-vm-md tw-bg-red-50 tw-p-3 tw-text-red-700" role="alert">{lotScope.error}</p> : null}
      {!lotScope.loading && lotScope.lots.length === 0 ? <p className="tw-m-0 tw-text-vm-slate-600">Chưa có bãi xe nào trong phạm vi được cấp.</p> : null}
      {records.some((row) => !row.organizationId) ? <p className="tw-m-0 tw-rounded-vm-md tw-bg-amber-50 tw-p-3 tw-text-amber-800" role="alert">Backend chưa trả thông tin Partner của loại xe. Vui lòng khởi động lại backend phiên bản mới.</p> : null}
      {lotRecords.some((row) => row.status === "draft") ? <div role="status" className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3 tw-rounded-vm-md tw-bg-amber-50 tw-p-3 tw-text-amber-900">Có {lotRecords.filter((row) => row.status === "draft").length} loại phương tiện nháp chưa áp dụng. <Button size="sm" variant="secondary" onClick={() => { setStatusValue("draft"); setCurrentPage(1); }}>Xem nháp</Button></div> : null}
      <CatalogMetricGrid items={buildVehicleMetrics(lotRecords)} />

      <div className="tw-grid tw-grid-cols-[minmax(0,1fr)_minmax(300px,0.32fr)] tw-items-start tw-gap-[0.9rem] max-[1360px]:tw-grid-cols-1">
        <main className="tw-min-w-0 tw-overflow-hidden tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-shadow-[0_14px_36px_rgba(15,23,42,0.05)]" {...userGuideAnchorProps("CATALOG_VEHICLE.LIST")}>
          <CatalogToolbar
            variant="vehicle"
            searchPlaceholder="Tìm mã, tên loại xe..."
            searchValue={searchValue}
            onSearchChange={(value) => {
              setSearchValue(value);
              setCurrentPage(1);
            }}
            onReset={resetFilters}
          >
            <CatalogFilterSelect
              label="Trạng thái"
              options={statusOptions}
              value={statusValue}
              onChange={(value) => {
                setStatusValue(value);
                setCurrentPage(1);
              }}
            />
          </CatalogToolbar>

          {errorMessage ? (
            <div className="tw-m-4 tw-rounded-vm-md tw-border tw-border-solid tw-border-red-100 tw-bg-red-50 tw-px-4 tw-py-3 tw-text-[0.9rem] tw-font-bold tw-text-red-600">
              {errorMessage}
            </div>
          ) : null}
          {isLoading ? (
            <div className="tw-px-4 tw-py-5 tw-text-[0.92rem] tw-font-bold tw-text-vm-slate-500">Đang tải dữ liệu loại phương tiện...</div>
          ) : null}
          <div className="tw-flex tw-items-center tw-gap-2 tw-px-4 tw-pt-3"><SelectionCheckbox label="Chọn tất cả loại phương tiện trong trang" checked={selection.allOnPage} indeterminate={selection.someOnPage} onChange={selection.togglePage} disabled={bulk.busy} /><span className="tw-text-sm tw-font-semibold">Chọn tất cả trong trang</span></div>
          <BulkActionBar count={selection.selectedIds.size} busy={bulk.busy} onClear={selection.clear} actions={canUpdate ? [{ label: "Kích hoạt đã chọn", onClick: () => void activateSelectedVehicles() }, ...(canEditSelectedVehicles ? [{ label: "Sửa đã chọn", onClick: () => setBulkEditOpen(true) }] : [])] : []} />
          <VehicleCatalogGrid rows={page.items} selectedId={effectiveSelectedId} onSelect={(id) => { setSelectedId(id); if (isRevisionRowId(id)) revisions.open(id); }} selection={selection} selectionBusy={bulk.busy} />
          <CatalogPagination
            currentPage={page.safeCurrentPage}
            endIndex={page.endDisplayIndex}
            onPageChange={setCurrentPage}
            onPageSizeChange={(value) => {
              setPageSize(value);
              setCurrentPage(1);
            }}
            pageSize={pageSize}
            startIndex={page.startDisplayIndex}
            totalPages={page.totalPages}
            totalRecords={filteredRecords.length}
          />
        </main>

        <div {...userGuideAnchorProps("CATALOG_VEHICLE.DETAIL")}>
          <VehicleDetailPanel revisionAction={selectedMasterRecord ? <CreateRevisionButton kind="VEHICLE_TYPE" sourceId={selectedMasterRecord.id} parkingLotId={lotScope.selectedLotId} active={records.find((record) => record.id === selectedMasterRecord.id)?.status === "active"} onCreated={(item) => { setStatusValue("draft"); setCurrentPage(1); setSelectedId(revisionRowId(item)); revisions.created(item); }} /> : null} row={selectedMasterRecord} onEdit={selectedMasterRecord && canEditVehicle(selectedMasterRecord) ? handleOpenEdit : undefined} onActivate={canActivateSelectedRecord ? handleActivateVehicleType : undefined} onDeactivate={(selectedMasterRecord?.status === "draft" ? canDiscardDraft : canStopVehicleService) ? handleDeactivateVehicleType : undefined} />
        </div>
      </div>
      <VehicleTypeFormDrawer
        isOpen={isFormOpen && (!editingRecord || canEditVehicle(editingRecord))}
        row={editingRecord}
        onClose={() => setIsFormOpen(false)}
        onCreate={handleCreateVehicleType}
        onUpdate={handleUpdateVehicleType}
      />
      <Modal
        actions={(
          <div className="tw-flex tw-flex-wrap tw-justify-end tw-gap-2">
            <Button disabled={isDeactivating} onClick={closeDeactivationDialog} variant="secondary">Đóng</Button>
            <Button
              disabled={isImpactLoading || !deactivationImpact || !deactivationScope}
              loading={isDeactivating}
              onClick={() => void confirmDeactivateVehicleType()}
              variant="danger"
            >
              Xác nhận ngừng dùng
            </Button>
          </div>
        )}
        description="Chọn phạm vi bãi áp dụng và kiểm tra ảnh hưởng trước khi ngừng phục vụ loại phương tiện. Dữ liệu và lịch sử cũ được giữ nguyên."
        onClose={closeDeactivationDialog}
        open={Boolean(deactivationTarget)}
        title={`Ngừng dùng ${deactivationTarget?.name ?? "loại phương tiện"}`}
        width="md"
      >
        {isImpactLoading ? (
          <div className="tw-flex tw-min-h-40 tw-items-center tw-justify-center tw-gap-3 tw-font-bold tw-text-vm-slate-500">
            <i className="fas fa-spinner fa-spin tw-text-vm-primary" />Đang kiểm tra dữ liệu liên quan...
          </div>
        ) : deactivationImpact ? (
          <div className="tw-grid tw-gap-4">
            <label className="tw-grid tw-gap-1.5">
              <span className="tw-text-[0.82rem] tw-font-extrabold tw-text-vm-slate-700">Phạm vi áp dụng</span>
              <SelectMenu ariaLabel="Bãi áp dụng"
                  triggerClassName={"tw-min-h-11 tw-w-full tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-200 tw-bg-white tw-px-3 tw-font-bold tw-text-vm-slate-800 focus:tw-border-vm-primary focus:tw-outline-none"}
                  disabled={!canManagePartnerCatalog && lotScope.lots.length === 1}
                  onChange={(selectedValue) => setDeactivationScope(selectedValue)}
                  value={deactivationScope}
                  options={[...(!canManagePartnerCatalog && lotScope.lots.length > 1 ? [{ label: "Chọn bãi áp dụng", value: "" }] : []), ...(canManagePartnerCatalog ? [{ label: "Tất cả bãi thuộc Partner", value: "all" }] : []), ...lotScope.lots.map((lot) => ({ label: `${lot.name} · ${lot.code}`, value: lot.parkingLotId }))]} portal clearValue="" />
              <small className="tw-font-semibold tw-leading-5 tw-text-vm-slate-500">
                {canManagePartnerCatalog
                  ? "Partner Admin có thể ngừng tại một bãi cụ thể hoặc toàn bộ bãi thuộc Partner."
                  : lotScope.lots.length === 1
                    ? "Manager chỉ được áp dụng tại bãi đang được phân công."
                    : "Manager phải chọn một trong các bãi đang được phân công; không thể áp dụng cho tất cả bãi."}
              </small>
            </label>
            <div className="tw-grid tw-grid-cols-2 tw-gap-3 max-[480px]:tw-grid-cols-1">
              {[
                ["Quy tắc giá đang dùng", deactivationImpact.activePriceRuleCount, "fas fa-tags"],
                ["Phương tiện khách hàng", deactivationImpact.activeCustomerVehicleCount, "fas fa-car"],
                ["Vé còn nghĩa vụ phục vụ", deactivationImpact.activeSubscriptionCount, "fas fa-ticket-alt"],
                ["Phiên gửi xe chưa đóng", deactivationImpact.openParkingSessionCount, "fas fa-parking"],
                ["Khu vực đang phục vụ", deactivationImpact.assignedZoneCount, "fas fa-vector-square"],
              ].map(([label, value, icon]) => (
                <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-p-3" key={String(label)}>
                  <span className="tw-block tw-text-[0.75rem] tw-font-bold tw-text-vm-slate-500"><i className={`${icon} tw-mr-2 tw-text-vm-primary`} />{label}</span>
                  <strong className="tw-mt-1 tw-block tw-text-xl tw-font-black tw-text-vm-slate-900">{value}</strong>
                </div>
              ))}
            </div>

            <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-p-4 tw-text-[0.84rem] tw-font-semibold tw-leading-6 tw-text-amber-800">
              Không có bản ghi nào bị xóa. Đăng ký mới và lượt xe vãng lai của loại xe này sẽ bị chặn trong phạm vi đã chọn.
              {deactivationImpact.openParkingSessionCount > 0 ? <span className="tw-mt-1 tw-block">• {deactivationImpact.openParkingSessionCount} phiên gửi xe đang mở vẫn được phép checkout.</span> : null}
              {deactivationImpact.activeSubscriptionCount > 0 ? <span className="tw-mt-1 tw-block">• {deactivationImpact.activeSubscriptionCount} vé đã kích hoạt/đã thanh toán vẫn được phục vụ đến khi hết nghĩa vụ.</span> : null}
              {deactivationImpact.assignedZoneCount > 0 ? <span className="tw-mt-1 tw-block">• Sau khi hết nghĩa vụ, loại xe được gỡ khỏi khu vực liên quan; khu vực không còn loại xe nào sẽ chuyển sang bảo trì.</span> : null}
              {deactivationImpact.activeCustomerVehicleCount > 0 ? <span className="tw-mt-1 tw-block">• {deactivationImpact.activeCustomerVehicleCount} phương tiện khách hàng hiện có được giữ lại để bảo toàn lịch sử.</span> : null}
            </div>
          </div>
        ) : null}
      </Modal>
      {confirmationDialog}
      <BulkEditDialog open={bulkEditOpen} count={selection.selectedIds.size} busy={bulk.busy} onClose={() => setBulkEditOpen(false)} onSave={editSelectedVehicles} itemLabel="loại phương tiện" fields={[{ id: "description", label: "Mô tả", type: "text", allowEmpty: true }]} />
    </CatalogPageShell>
  );
}
