import { ListExportButton } from "@/shared/export/ListExportButton";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link, Navigate, useNavigate, useSearchParams } from "react-router-dom";

import { Button, Card, ConfirmDialog, useToast } from "@/components/ui";
import { canAccessAdminRoute } from "@/app/routePermissions";
import { useAuth } from "@/core/auth/useAuth";
import {
  getLevelsByLot,
  getLotSpaceSummary,
  type ParkingLevelApi,
  type SpaceSummaryApi,
} from "@/features/parking/api/parkingLayoutApi";
import {
  activateParkingLot,
  closeParkingLot,
  deleteParkingLot,
  getParkingLots,
  getParkingLotResponsibility,
  getParkingLotActivationReadiness,
  type ParkingLotActivationReadiness,
  type ParkingLotResponsibility,
  markParkingLotMaintenance,
  type ParkingLotApiResponse,
} from "@/features/parking/api/parkingLotsApi";
import {
  getGates,
  getLanes,
  getZones,
  type GateApiResponse,
  type LaneApiResponse,
  type ZoneApiResponse,
} from "@/features/parking/api/parkingTopologyApi";
import { ParkingLocationMap } from "@/features/parking/components/ParkingLocationMap";
import { ParkingLotActionsMenu, type ParkingLotActionItem } from "@/features/parking/components/ParkingLotActionsMenu";
import { ParkingLotEditModal } from "@/features/parking/components/ParkingLotEditModal";
import { ParkingManagerAssignmentModal } from "@/features/parking/components/ParkingManagerAssignmentModal";
import {
  ParkingLotWorkspaceHeader,
  parkingWorkspaceHref,
} from "@/features/parking/components/ParkingLotWorkspaceHeader";
import { cn } from "@/lib/cn";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { usePlatformMonitoringScope } from "@/shared/monitoring/PlatformMonitoringScope";
import { userGuideAnchorProps, useUserGuideActivation } from "@/features/user-guide";

type OverviewData = {
  activationReadiness: ParkingLotActivationReadiness | null;
  assignedManagerCount: number;
  gates: GateApiResponse[];
  lanes: LaneApiResponse[];
  levels: ParkingLevelApi[];
  managers: ParkingLotResponsibility["managers"];
  managerAssignmentsLoaded: boolean;
  organization: { name: string } | null;
  summary: SpaceSummaryApi | null;
  zones: ZoneApiResponse[];
};

type LifecycleAction = "close" | "delete" | "maintenance";

const EMPTY_DATA: OverviewData = {
  activationReadiness: null,
  assignedManagerCount: 0,
  gates: [],
  lanes: [],
  levels: [],
  managers: [],
  managerAssignmentsLoaded: false,
  organization: null,
  summary: null,
  zones: [],
};

function MetricCard({ icon, label, value }: { icon: string; label: string; value: number | string }) {
  return (
    <Card className="tw-flex tw-h-[82px] tw-items-center tw-gap-4 tw-px-5 tw-shadow-none">
      <span className="tw-flex tw-size-[50px] tw-flex-none tw-items-center tw-justify-center tw-rounded-vm-lg tw-bg-blue-50 tw-text-xl tw-text-vm-primary">
        <i className={icon} aria-hidden="true" />
      </span>
      <div>
        <span className="tw-block tw-text-[0.76rem] tw-font-medium tw-text-vm-slate-500">{label}</span>
        <strong className="tw-mt-1 tw-block tw-text-[1.55rem] tw-font-extrabold tw-leading-none tw-text-vm-slate-900">{value}</strong>
      </div>
    </Card>
  );
}

function ChecklistRow({ complete, index, label, note, link }: {
  complete: boolean;
  index: number;
  label: string;
  note: string;
  link?: string;
}) {
  const content = (
    <div className="tw-flex tw-min-h-10 tw-items-center tw-gap-3 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 last:tw-border-b-0">
      <span className={cn(
        "tw-flex tw-size-6 tw-flex-none tw-items-center tw-justify-center tw-rounded-full tw-text-[0.7rem] tw-text-white",
        complete ? "tw-bg-emerald-500" : "tw-bg-amber-400",
      )}>
        <i className={complete ? "fas fa-check" : "fas fa-exclamation"} aria-hidden="true" />
      </span>
      <span className="tw-w-5 tw-flex-none tw-text-[0.8rem] tw-font-bold tw-text-vm-slate-700">{index}.</span>
      <span className="tw-min-w-0 tw-flex-1 tw-text-[0.82rem] tw-font-semibold tw-text-vm-slate-700">{label}</span>
      <span className={cn("tw-text-right tw-text-[0.72rem] tw-font-bold", complete ? "tw-text-emerald-600" : "tw-text-amber-600")}>{note}</span>
      {link ? <i className="fas fa-chevron-right tw-text-[0.68rem] tw-text-vm-slate-500" aria-hidden="true" /> : null}
    </div>
  );

  return link ? <Link to={link} className="tw-block hover:tw-no-underline">{content}</Link> : content;
}

function OperationRow({ icon, label, value, valueClassName }: {
  icon: string;
  label: string;
  value: string;
  valueClassName?: string;
}) {
  return (
    <div className="tw-flex tw-h-[47px] tw-items-center tw-gap-3 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 last:tw-border-b-0">
      <span className="tw-flex tw-w-6 tw-justify-center tw-text-[0.95rem] tw-text-vm-slate-700"><i className={icon} aria-hidden="true" /></span>
      <span className="tw-flex-1 tw-text-[0.8rem] tw-font-medium tw-text-vm-slate-500">{label}</span>
      <strong className={cn("tw-text-[0.82rem] tw-font-extrabold tw-text-vm-slate-900", valueClassName)}>{value}</strong>
    </div>
  );
}

function QuickLink({ description, icon, label, to }: { description: string; icon: string; label: string; to: string }) {
  return (
    <Link to={to} className="tw-flex tw-h-[60px] tw-items-center tw-gap-4 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-4 tw-text-vm-slate-900 tw-transition hover:tw-border-blue-200 hover:tw-bg-blue-50 hover:tw-text-vm-primary hover:tw-no-underline">
      <span className="tw-flex tw-size-10 tw-flex-none tw-items-center tw-justify-center tw-rounded-vm-md tw-bg-blue-50 tw-text-lg tw-text-vm-primary"><i className={icon} aria-hidden="true" /></span>
      <span className="tw-min-w-0 tw-flex-1">
        <strong className="tw-block tw-text-[0.84rem] tw-font-extrabold">{label}</strong>
        <span className="tw-mt-0.5 tw-block tw-truncate tw-text-[0.7rem] tw-font-medium tw-text-vm-slate-500">{description}</span>
      </span>
      <i className="fas fa-chevron-right tw-text-[0.7rem] tw-text-vm-slate-500" aria-hidden="true" />
    </Link>
  );
}

export function ParkingLotOverviewPage() {
  const navigate = useNavigate();
  const toast = useToast();
  const { user } = useAuth();
  const { permittedLotIds } = usePlatformMonitoringScope();
  const [searchParams, setSearchParams] = useSearchParams();
  const [lots, setLots] = useState<ParkingLotApiResponse[]>([]);
  const [selectedLotId, setSelectedLotId] = useState(searchParams.get("lotId") ?? searchParams.get("lot") ?? "");
  const [data, setData] = useState<OverviewData>(EMPTY_DATA);
  const [loading, setLoading] = useState(true);
  const [topologyReady, setTopologyReady] = useState(false);
  const overviewRequest = useRef(0);
  const canReadTopology = hasAnyPermission(user, ["PARKING_SPACE_READ_ALL"]);
  const [error, setError] = useState("");
  const [activationOpen, setActivationOpen] = useState(false);
  const [activationSaving, setActivationSaving] = useState(false);
  const [lotEditOpen, setLotEditOpen] = useState(false);
  const [managerAssignmentOpen, setManagerAssignmentOpen] = useState(false);
  const [lifecycleAction, setLifecycleAction] = useState<LifecycleAction | null>(null);
  const [lifecycleSaving, setLifecycleSaving] = useState(false);

  const canManageLots = hasAnyPermission(user, ["PARKING_LOT_UPDATE_ALL"])
    && hasAnyPermission(user, ["PARKING_SCOPE_PARTNER"]);
  const canCreateLots = hasAnyPermission(user, ["PARKING_LOT_CREATE_ALL"]);
  const canManageAssignments = hasAnyPermission(user, ["ORGANIZATION_MEMBERSHIP_MANAGE_ALL"]);
  const requestedAction = searchParams.get("action");
  const canActivateAssignedSetup = hasAnyPermission(user, ["PARKING_SCOPE_ASSIGNED"])
    && hasAnyPermission(user, ["PARKING_TOPOLOGY_CONFIGURE_ALL"]);
  const selectedLot = useMemo(
    () => lots.find((lot) => lot.parkingLotId === selectedLotId) ?? lots[0] ?? null,
    [lots, selectedLotId],
  );
  const canDirectlyActivate = canManageLots || (selectedLot?.status === "SETUP" && canActivateAssignedSetup);
  const activationGuideEnabled = Boolean(selectedLot && !loading);
  useUserGuideActivation("PARKING_LOT_ACTIVATION", activationGuideEnabled);

  const loadLots = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const response = await getParkingLots();
      const visibleLots = (response.data ?? []).filter((lot) => !permittedLotIds || permittedLotIds.has(lot.parkingLotId));
      setLots(visibleLots);
      setSelectedLotId((current) => visibleLots.some((lot) => lot.parkingLotId === current) ? current : visibleLots[0]?.parkingLotId ?? "");
    } catch (requestError) {
      setLots([]);
      setSelectedLotId("");
      setError(requestError instanceof Error ? requestError.message : "Không tải được dữ liệu bãi xe.");
    } finally {
      setLoading(false);
    }
  }, [permittedLotIds]);

  useEffect(() => { void loadLots(); }, [loadLots]);

  useEffect(() => {
    if (!selectedLotId) return;
    setSearchParams((current) => {
      const next = new URLSearchParams(current);
      next.set("lotId", selectedLotId);
      next.delete("lot");
      return next;
    }, { replace: true });
  }, [selectedLotId, setSearchParams]);

  const loadOverview = useCallback(async (lot: ParkingLotApiResponse) => {
    const request = ++overviewRequest.current;
    setLoading(true);
    setTopologyReady(false);
    setError("");
    setData(EMPTY_DATA);
    try {
      const [levelResult, zoneResult, summaryResult, responsibilityResult, readinessResult] = await Promise.allSettled([
        hasAnyPermission(user, ["PARKING_SPACE_READ_ALL"]) ? getLevelsByLot(lot.parkingLotId) : Promise.resolve({ data: [] }),
        hasAnyPermission(user, ["PARKING_SPACE_READ_ALL"]) ? getZones({ parkingLotId: lot.parkingLotId }) : Promise.resolve({ data: [] }),
        hasAnyPermission(user, ["PARKING_SPACE_READ_ALL"]) ? getLotSpaceSummary(lot.parkingLotId) : Promise.resolve({ data: null }),
        getParkingLotResponsibility(lot.parkingLotId),
        getParkingLotActivationReadiness(lot.parkingLotId),
      ]);
      const zones = zoneResult.status === "fulfilled" ? zoneResult.value.data ?? [] : [];
      const gateResults = await Promise.allSettled(hasAnyPermission(user, ["PARKING_SPACE_READ_ALL"]) ? zones.map((zone) => getGates({ zoneId: zone.zoneId })) : []);
      const gates = gateResults.flatMap((result) => result.status === "fulfilled" ? result.value.data ?? [] : []);
      const laneResults = await Promise.allSettled(hasAnyPermission(user, ["PARKING_SPACE_READ_ALL"]) ? gates.map((gate) => getLanes({ gateId: gate.gateId })) : []);
      const lanes = laneResults.flatMap((result) => result.status === "fulfilled" ? result.value.data ?? [] : []);
      const responsibility = responsibilityResult.status === "fulfilled" ? responsibilityResult.value.data : null;

      if (request !== overviewRequest.current) return;
      setData({
        activationReadiness: readinessResult.status === "fulfilled" ? readinessResult.value.data : null,
        assignedManagerCount: responsibility?.managers.length ?? 0,
        gates,
        lanes,
        levels: levelResult.status === "fulfilled" ? levelResult.value.data ?? [] : [],
        managers: responsibility?.managers ?? [],
        managerAssignmentsLoaded: responsibility != null,
        organization: responsibility?.organizationName ? { name: responsibility.organizationName } : null,
        summary: summaryResult.status === "fulfilled" ? summaryResult.value.data : null,
        zones,
      });

      const coreFailures = [levelResult, zoneResult, summaryResult, ...gateResults, ...laneResults].filter((result) => result.status === "rejected");
      setTopologyReady(readinessResult.status === "fulfilled");
      if (readinessResult.status === "rejected") setError("Không tải được điều kiện kích hoạt từ hệ thống. Hãy làm mới để thử lại.");
      if (responsibilityResult.status === "rejected") setError("Không tải được thông tin người phụ trách và đơn vị quản lý. Hãy làm mới để thử lại.");
      if (coreFailures.length > 0) setError("Một số số liệu cấu hình chưa tải được. Hãy thử làm mới.");
    } catch (requestError) {
      if (request !== overviewRequest.current) return;
      setData(EMPTY_DATA);
      setError(requestError instanceof Error ? requestError.message : "Không tải được tổng quan bãi xe.");
    } finally {
      if (request === overviewRequest.current) setLoading(false);
    }
  }, [user, canReadTopology]);

  useEffect(() => {
    if (selectedLot) void loadOverview(selectedLot);
    else setData(EMPTY_DATA);
    return () => { overviewRequest.current += 1; };
  }, [loadOverview, selectedLot]);

  useEffect(() => {
    if (!selectedLot || !canManageAssignments || requestedAction !== "manage-assignments") return;
    setManagerAssignmentOpen(true);
    setSearchParams((current) => {
      const next = new URLSearchParams(current);
      next.delete("action");
      return next;
    }, { replace: true });
  }, [canManageAssignments, requestedAction, selectedLot, setSearchParams]);

  const activeLevels = data.levels.filter((level) => level.status === "ACTIVE").length;
  const activeGates = data.gates.filter((gate) => gate.status === "ACTIVE").length;
  const activeLanes = data.lanes.filter((lane) => lane.status === "ACTIVE").length;
  const activeSpaceZones = data.zones.filter((zone) => zone.status === "ACTIVE" && zone.trackingMode === "SPACE");
  const publishedSpaceZoneCount = activeSpaceZones.filter((zone) => zone.layoutStatus === "PUBLISHED").length;
  const informationComplete = Boolean(selectedLot?.name && selectedLot.code && selectedLot.addressDisplay && selectedLot.totalCapacity);
  const structureComplete = Boolean(data.activationReadiness?.activeZoneReady);
  const trafficFlowComplete = Boolean(data.activationReadiness?.activeGateReady && data.activationReadiness.activeInLaneReady && data.activationReadiness.activeOutLaneReady);
  const layoutComplete = Boolean(data.activationReadiness?.publishedSpaceLayoutsReady);
  const vehicleTypesComplete = Boolean(data.activationReadiness?.vehicleTypesReady);
  const ticketTypesComplete = Boolean(data.activationReadiness?.ticketTypesReady);
  const pricingComplete = Boolean(data.activationReadiness?.catalogAndPricingReady);
  const hasAssignedManager = data.managerAssignmentsLoaded && data.assignedManagerCount > 0;
  const partnerAdminDirectlyResponsible = data.managerAssignmentsLoaded && Boolean(data.organization) && !hasAssignedManager && selectedLot?.managementState === "PARTNER_SUPERVISED";
  const responsibilityComplete = hasAssignedManager || partnerAdminDirectlyResponsible;
  const applicableCompletionItems = [
    informationComplete,
    structureComplete,
    trafficFlowComplete,
    ...(activeSpaceZones.length > 0 ? [layoutComplete] : []),
    responsibilityComplete,
    vehicleTypesComplete,
    ticketTypesComplete,
    pricingComplete,
    Boolean(data.activationReadiness?.locationReady),
  ];
  const completedCount = applicableCompletionItems.filter(Boolean).length;
  const applicableItemCount = applicableCompletionItems.length;
  const completionPercent = applicableItemCount === 0
    ? 0
    : Math.round((completedCount / applicableItemCount) * 100);
  const maintenanceGate = data.gates.find((gate) => gate.status === "MAINTENANCE");
  const totalCapacity = Number(data.summary?.total ?? selectedLot?.totalCapacity ?? 0);
  const hasVerifiedLocation = Boolean(
    selectedLot?.addressDisplay
    && selectedLot.currentWardCode
    && selectedLot.latitude !== null
    && selectedLot.longitude !== null
    && (selectedLot.geocodingStatus === "RESOLVED" || selectedLot.geocodingStatus === "MANUAL_CONFIRMED"),
  );
  const activationMissingItems = [...new Set([
    ...(data.activationReadiness?.missingItems ?? ["Chưa tải được kết quả kiểm tra điều kiện kích hoạt"]),
    ...(!vehicleTypesComplete ? ["Công bố và bật ít nhất một loại phương tiện phục vụ tại bãi"] : []),
    ...(!ticketTypesComplete ? ["Công bố và bật ít nhất một loại vé phục vụ tại bãi"] : []),
  ])];

  function beginActivation() {
    if (!canDirectlyActivate) return;
    if (loading || !topologyReady) {
      toast.warning("Cần tải đầy đủ số liệu cấu hình trước khi kích hoạt bãi.");
      return;
    }
    if (activationMissingItems.length > 0) {
      toast.warning(
        `Cần hoàn tất: ${activationMissingItems.join(", ")}.`,
        "Bãi xe chưa đủ điều kiện hoạt động",
      );
      return;
    }
    setActivationOpen(true);
  }

  async function handleActivation() {
    if (!selectedLot || !activationOpen || !canDirectlyActivate || activationSaving) return;
    setActivationSaving(true);
    try {
      const response = await activateParkingLot(selectedLot.parkingLotId);
      setLots((current) => current.map((lot) => lot.parkingLotId === selectedLot.parkingLotId ? response.data : lot));
      void loadOverview(response.data);
      toast.success(
        response.message || "Bãi xe đã được kích hoạt.",
        "Kích hoạt thành công",
      );
      setActivationOpen(false);
    } catch (requestError) {
      setActivationOpen(false);
      void loadOverview(selectedLot);
      toast.warning(
        requestError instanceof Error ? requestError.message : "Hãy hoàn tất cấu hình bãi xe trước khi kích hoạt.",
        "Chưa thể kích hoạt bãi xe",
      );
    } finally {
      setActivationSaving(false);
    }
  }

  async function handleLifecycleAction() {
    if (!selectedLot || !lifecycleAction) return;
    setLifecycleSaving(true);
    try {
      if (lifecycleAction === "delete") {
        await deleteParkingLot(selectedLot.parkingLotId);
        toast.success("Bãi xe đã được xóa khỏi hoạt động.", "Đã xóa bãi xe");
        setLifecycleAction(null);
        await loadLots();
        return;
      }

      const response = lifecycleAction === "maintenance"
        ? await markParkingLotMaintenance(selectedLot.parkingLotId)
        : await closeParkingLot(selectedLot.parkingLotId);
      setLots((current) => current.map((lot) => lot.parkingLotId === selectedLot.parkingLotId ? response.data : lot));
      toast.success(
        response.message || (lifecycleAction === "maintenance" ? "Bãi xe đã chuyển sang bảo trì." : "Bãi xe đã được đóng."),
        lifecycleAction === "maintenance" ? "Đã chuyển sang bảo trì" : "Đã đóng bãi xe",
      );
      setLifecycleAction(null);
    } catch (requestError) {
      toast.error(
        requestError instanceof Error ? requestError.message : "Không thể cập nhật trạng thái bãi xe.",
        "Thao tác không thành công",
      );
    } finally {
      setLifecycleSaving(false);
    }
  }

  const parkingLotActions = useMemo<ParkingLotActionItem[]>(() => {
    if (!selectedLot) return [];
    const actions: ParkingLotActionItem[] = [];
    if (canManageLots && selectedLot.status !== "CLOSED") {
      actions.push({
        description: "Cập nhật tên, sức chứa, địa chỉ và tọa độ.",
        icon: "fas fa-pencil-alt",
        id: "edit",
        label: "Sửa bãi",
        onSelect: () => setLotEditOpen(true),
      });
    }
    if (canManageAssignments && selectedLot.status !== "CLOSED") {
      actions.push({
        description: "Gán hoặc gỡ Parking Manager phụ trách bãi.",
        icon: "fas fa-users-cog",
        id: "manager",
        label: "Phân công Manager",
        onSelect: () => setManagerAssignmentOpen(true),
      });
    }
    if (canDirectlyActivate && (selectedLot.status === "SETUP" || selectedLot.status === "MAINTENANCE")) {
      actions.push({
        description: selectedLot.status === "MAINTENANCE" ? "Đưa bãi hoạt động trở lại." : "Đưa bãi vào hoạt động khi đã cấu hình đủ.",
        icon: "fas fa-play",
        id: "activate",
        label: selectedLot.status === "MAINTENANCE" ? "Kích hoạt lại" : "Kích hoạt bãi",
        onSelect: () => beginActivation(),
      });
    }
    if (canManageLots && selectedLot.status === "ACTIVE") {
      actions.push({
        description: "Tạm ngừng vận hành bãi để kiểm tra hoặc sửa chữa.",
        icon: "fas fa-tools",
        id: "maintenance",
        label: "Chuyển sang bảo trì",
        onSelect: () => setLifecycleAction("maintenance"),
      });
    }
    if (canManageLots && (selectedLot.status === "ACTIVE" || selectedLot.status === "MAINTENANCE")) {
      actions.push({
        danger: true,
        description: "Đóng bãi sau khi không còn khu vực đang hoạt động.",
        icon: "fas fa-ban",
        id: "close",
        label: "Đóng bãi",
        onSelect: () => setLifecycleAction("close"),
      });
    }
    if (canManageLots && selectedLot.status === "SETUP") {
      actions.push({
        danger: true,
        description: "Loại bãi đang thiết lập khỏi hoạt động; cần đóng các khu vực trước.",
        icon: "far fa-trash-alt",
        id: "delete",
        label: "Xóa bãi",
        onSelect: () => setLifecycleAction("delete"),
      });
    }

    return actions;
  }, [canDirectlyActivate, canManageAssignments, canManageLots, navigate, selectedLot]);

  if (loading && !selectedLot) {
    return <div className="tw-flex tw-min-h-[420px] tw-items-center tw-justify-center tw-text-sm tw-font-semibold tw-text-vm-slate-500"><i className="fas fa-spinner fa-spin tw-mr-2" />Đang tải bãi xe…</div>;
  }

  if (!selectedLot) {
    // Dùng chung workspace cấu trúc khi chưa có bãi. Trang này đã có wizard
    // tạo bãi và sẽ hiển thị các thao tác còn lại ở trạng thái bị khóa.
    // Nhờ vậy Partner Admin biết toàn bộ quy trình nhưng chỉ có thể bắt đầu
    // đúng từ bước tạo bãi xe đầu tiên.
    if (!error && canAccessAdminRoute(user, "/admin/parking-structure")) return <Navigate to="/admin/parking-structure" replace />;

    return (
      <div className="tw-px-5 tw-py-6">
        <Card className="tw-mx-auto tw-max-w-[780px] tw-p-10 tw-text-center">
          <i className="fas fa-parking tw-text-4xl tw-text-vm-primary" />
          <h1 className="tw-m-0 tw-mt-4 tw-text-xl tw-font-extrabold tw-text-vm-slate-900">Chưa có bãi xe trong phạm vi quản lý</h1>

          <p className="tw-m-0 tw-mt-2 tw-text-sm tw-font-medium tw-text-vm-slate-500">Tạo bãi xe hoặc yêu cầu Partner Admin phân công bãi trước khi cấu hình sơ đồ.</p>
        </Card>
      </div>
    );
  }

  return (
    <main className="tw-px-5 tw-pb-6 tw-pt-3">
      <section className="tw-mx-auto tw-w-full tw-max-w-[1480px]">
        <div className="tw-mb-1 tw-flex tw-h-7 tw-items-center tw-gap-3 tw-text-[0.78rem] tw-font-semibold tw-text-vm-slate-500">
          <span>Bãi xe</span><span>/</span><strong className="tw-text-vm-slate-900">{selectedLot.name}</strong>
        </div>

        <ParkingLotWorkspaceHeader
          activeTab="overview"
          guideCode="PARKING_LOT_ACTIVATION"
          guideEnabled={activationGuideEnabled}
          parkingLot={selectedLot}
          parkingLots={lots}
          onParkingLotChange={setSelectedLotId}
          secondaryActions={(
            <>
              <ListExportButton source={{ dataset: "parking-lots", pageKeys: selectedLot ? [selectedLot.parkingLotId] : [] }} />
              <ParkingLotActionsMenu items={parkingLotActions} />
              <Button onClick={() => navigate(parkingWorkspaceHref("live", selectedLot.parkingLotId))}><i className="fas fa-desktop" />Xem trực tiếp</Button>
              {canCreateLots ? (
                <div className="tw-flex tw-justify-end">
                  <Button onClick={() => navigate(`/admin/parking-structure?lot=${encodeURIComponent(selectedLot.parkingLotId)}&action=create`)}>
                    <i className="fas fa-plus" aria-hidden="true" />
                    Thêm bãi
                  </Button>
                </div>
              ) : null}
            </>
          )}
        />

        {error ? <div className="tw-mt-3 tw-flex tw-items-center tw-justify-between tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-px-4 tw-py-2 tw-text-[0.76rem] tw-font-semibold tw-text-amber-800" role="alert"><span><i className="fas fa-exclamation-triangle tw-mr-2" />{error}</span><button className="tw-border-0 tw-bg-transparent tw-font-extrabold tw-text-amber-900" onClick={() => void loadOverview(selectedLot)}>Thử lại</button></div> : null}
        {selectedLot.managementState === "PARTNER_SUPERVISED" ? (
          <div className="tw-mt-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-blue-200 tw-bg-blue-50 tw-px-4 tw-py-3 tw-text-sm tw-font-semibold tw-text-blue-800" role="status">
            <i className="fas fa-user-shield tw-mr-2" />Bãi đang do Partner trực tiếp giám sát. Nhân viên vẫn vận hành theo phân công bãi và ca hợp lệ; chức năng quản trị Manager tạm thời không khả dụng.
          </div>
        ) : null}
        {selectedLot.managementState === "HANDOVER" ? (
          <div className="tw-mt-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-px-4 tw-py-3 tw-text-sm tw-font-semibold tw-text-amber-800" role="status">
            <i className="fas fa-people-arrows tw-mr-2" />Bãi đang trong quá trình bàn giao Manager. Dữ liệu nhân viên, ca trực và công việc hiện có được giữ nguyên.
          </div>
        ) : null}
        {selectedLot.managementState === "OPERATION_SUSPENDED" ? (
          <div className="tw-mt-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-red-200 tw-bg-red-50 tw-px-4 tw-py-3 tw-text-sm tw-font-semibold tw-text-red-800" role="alert">
            <i className="fas fa-ban tw-mr-2" />Hoạt động tại bãi đang bị đình chỉ. Không thể tạo nghiệp vụ vận hành mới cho đến khi Partner mở lại.
          </div>
        ) : null}

        <div className="tw-mt-3 tw-grid tw-grid-cols-4 tw-gap-3 max-[950px]:tw-grid-cols-2 max-[560px]:tw-grid-cols-1">
          <MetricCard icon="fas fa-car" label="Sức chứa" value={totalCapacity.toLocaleString("vi-VN")} />
          <MetricCard icon="fas fa-layer-group" label="Tầng" value={topologyReady ? data.levels.length : "—"} />
          <MetricCard icon="fas fa-th-large" label="Khu vực" value={topologyReady ? data.zones.length : "—"} />
          <MetricCard
            icon="fas fa-user-friends"
            label="Manager được phân công"
            value={data.managerAssignmentsLoaded ? data.assignedManagerCount : "—"}
          />
        </div>

        {topologyReady ? <div className="tw-mt-3 tw-grid tw-grid-cols-[minmax(0,1.72fr)_minmax(340px,1fr)] tw-gap-3 max-[1050px]:tw-grid-cols-1">
          <Card className="tw-min-h-[318px] tw-px-5 tw-py-4 tw-shadow-none" {...userGuideAnchorProps("PARKING_SETUP.READINESS")}>
            <h2 className="tw-m-0 tw-text-[1rem] tw-font-extrabold tw-text-vm-slate-900">Mức độ hoàn thiện cấu hình</h2>
            <div className="tw-mt-4 tw-grid tw-grid-cols-[210px_minmax(0,1fr)] tw-items-center tw-gap-5 max-[680px]:tw-grid-cols-1">
              <div className="tw-flex tw-flex-col tw-items-center">
                <div className="tw-relative tw-flex tw-size-[158px] tw-items-center tw-justify-center tw-rounded-full" style={{ background: `conic-gradient(#2563eb 0 ${completionPercent}%, #e9eef5 ${completionPercent}% 100%)` }}>
                  <div className="tw-flex tw-size-[126px] tw-items-center tw-justify-center tw-rounded-full tw-bg-white tw-text-[1.8rem] tw-font-extrabold tw-text-vm-slate-900">{completionPercent}%</div>
                </div>
                <span className="tw-mt-3 tw-text-[0.76rem] tw-font-medium tw-text-vm-slate-500">Đã hoàn thành</span>
                <span className="tw-mt-1 tw-text-[0.76rem] tw-font-bold tw-text-vm-slate-500">{completedCount} / {applicableItemCount} hạng mục áp dụng</span>
              </div>
              <div {...userGuideAnchorProps("PARKING_SETUP.ACTIVATION_MISSING")}>
                <ChecklistRow complete={informationComplete} index={1} label="Thông tin bãi xe" note={informationComplete ? "Đã hoàn thành" : "Cần bổ sung"} />
                <ChecklistRow complete={structureComplete} index={2} label="Tầng và khu vực" note={structureComplete ? "Đã hoàn thành" : "Chưa cấu hình"} link={canAccessAdminRoute(user, "/admin/parking-structure") ? parkingWorkspaceHref("structure", selectedLot.parkingLotId) : undefined} />
                <ChecklistRow complete={trafficFlowComplete} index={3} label="Cổng và làn xe" note={trafficFlowComplete ? "Đã hoàn thành" : "Chưa cấu hình"} link={canAccessAdminRoute(user, "/admin/parking-structure") ? parkingWorkspaceHref("structure", selectedLot.parkingLotId) : undefined} />
                <ChecklistRow
                  complete={layoutComplete}
                  index={4}
                  label="Sơ đồ khu theo từng ô"
                  note={activeSpaceZones.length === 0
                    ? "Không áp dụng"
                    : layoutComplete
                      ? "Đã hoàn thành"
                      : `${activeSpaceZones.length - publishedSpaceZoneCount} khu chưa xuất bản`}
                  link={activeSpaceZones.length > 0 ? parkingWorkspaceHref("layout", selectedLot.parkingLotId) : undefined}
                />
                <ChecklistRow
                  complete={responsibilityComplete}
                  index={5}
                  label="Người phụ trách"
                  note={hasAssignedManager
                    ? "Đã phân công Manager"
                    : partnerAdminDirectlyResponsible
                      ? "Partner Admin trực tiếp phụ trách"
                      : responsibilityComplete
                      ? "Đã phân công"
                      : data.managerAssignmentsLoaded ? "Chưa xác định" : "Chưa tải được"}
                />
                <ChecklistRow complete={vehicleTypesComplete} index={6} label="Loại phương tiện" note={vehicleTypesComplete ? "Đã công bố và áp dụng" : "Cần công bố/áp dụng tại bãi"} link={canAccessAdminRoute(user, "/admin/vehicle") ? `/admin/vehicle?parkingLotId=${encodeURIComponent(selectedLot.parkingLotId)}` : undefined} />
                <ChecklistRow complete={ticketTypesComplete} index={7} label="Loại vé" note={ticketTypesComplete ? "Đã công bố và áp dụng" : "Cần công bố/áp dụng tại bãi"} link={canAccessAdminRoute(user, "/admin/ticket") ? `/admin/ticket?parkingLotId=${encodeURIComponent(selectedLot.parkingLotId)}` : undefined} />
                <ChecklistRow complete={pricingComplete} index={8} label="Dịch vụ và bảng giá" note={pricingComplete ? "Đủ giá đang hiệu lực" : "Cần xuất bản/áp dụng giá"} link={canAccessAdminRoute(user, "/admin/price-rules") ? `/admin/price-rules?parkingLotId=${encodeURIComponent(selectedLot.parkingLotId)}` : undefined} />
                <ChecklistRow complete={Boolean(data.activationReadiness?.locationReady)} index={9} label="Địa chỉ và tọa độ" note={data.activationReadiness?.locationReady ? "Đã xác nhận" : "Cần xác nhận vị trí"} />
                {data.activationReadiness && !data.activationReadiness.ready ? <ul className="tw-my-3 tw-space-y-1 tw-pl-5 tw-text-xs tw-text-amber-800">{activationMissingItems.map((item) => <li key={item}>{item}</li>)}</ul> : null}
                <div
                  className={cn(
                    "tw-mt-3 tw-flex tw-items-center tw-justify-between tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-px-3 tw-py-2.5 max-[620px]:tw-flex-col max-[620px]:tw-items-stretch",
                    selectedLot.status !== "SETUP"
                      ? "tw-border-blue-200 tw-bg-blue-50"
                      : activationMissingItems.length === 0
                        ? "tw-border-emerald-200 tw-bg-emerald-50"
                        : "tw-border-amber-200 tw-bg-amber-50",
                  )}
                  {...userGuideAnchorProps("PARKING_SETUP.ACTIVATE")}
                >
                  <span className={cn(
                    "tw-text-[0.76rem] tw-font-semibold",
                    selectedLot.status !== "SETUP"
                      ? "tw-text-blue-800"
                      : activationMissingItems.length === 0
                        ? "tw-text-emerald-800"
                        : "tw-text-amber-800",
                  )}>
                    <i
                      className={cn(
                        "tw-mr-2",
                        selectedLot.status !== "SETUP"
                          ? "fas fa-info-circle"
                          : activationMissingItems.length === 0
                            ? "fas fa-check-circle"
                            : "fas fa-exclamation-circle",
                      )}
                      aria-hidden="true"
                    />
                    {selectedLot.status !== "SETUP"
                      ? "Bãi không còn ở trạng thái thiết lập nên không cần thực hiện kích hoạt ban đầu."
                      : activationMissingItems.length === 0
                        ? "Đã đủ điều kiện kích hoạt. Bãi vẫn ở trạng thái thiết lập cho đến khi bạn xác nhận."
                        : `Còn ${activationMissingItems.length} điều kiện cần hoàn tất trước khi có thể kích hoạt bãi.`}
                  </span>
                  <div
                    className="tw-flex tw-flex-none tw-items-center tw-justify-end"
                    {...userGuideAnchorProps("PARKING_SETUP.REQUEST_ACTIVATION")}
                  >
                    {selectedLot.status === "SETUP" && activationMissingItems.length === 0 && canDirectlyActivate ? (
                      <Button size="sm" className="tw-whitespace-nowrap" loading={activationSaving} onClick={() => beginActivation()}>
                        <i className="fas fa-play" aria-hidden="true" /> Kích hoạt bãi
                      </Button>
                    ) : (
                      <span className="tw-whitespace-nowrap tw-text-[0.72rem] tw-font-bold tw-text-vm-slate-500">
                        {selectedLot.status !== "SETUP"
                          ? "Đã xử lý"
                          : activationMissingItems.length > 0
                            ? "Chưa thể kích hoạt"
                            : "Không có quyền thực hiện"}
                      </span>
                    )}
                  </div>
                </div>
                {activeSpaceZones.length > 0 && !layoutComplete ? (
                  <Button className="tw-mt-2 tw-h-11 tw-px-5" onClick={() => navigate(parkingWorkspaceHref("layout", selectedLot.parkingLotId))}>Tiếp tục thiết kế sơ đồ<i className="fas fa-chevron-right tw-text-[0.7rem]" /></Button>
                ) : null}
              </div>
            </div>
          </Card>

          <Card className="tw-min-h-[318px] tw-px-4 tw-py-4 tw-shadow-none">
            <h2 className="tw-m-0 tw-text-[1rem] tw-font-extrabold tw-text-vm-slate-900">Trạng thái vận hành</h2>
            <div className="tw-mt-2">
              <OperationRow icon="far fa-play-circle" label="Bãi xe" value={selectedLot.status === "ACTIVE" ? "Đang hoạt động" : selectedLot.status === "MAINTENANCE" ? "Bảo trì" : selectedLot.status === "SETUP" ? "Đang thiết lập" : "Đã đóng"} valueClassName={selectedLot.status === "ACTIVE" ? "tw-rounded-full tw-bg-emerald-50 tw-px-3 tw-py-1 tw-text-emerald-700" : undefined} />
              <OperationRow icon="fas fa-layer-group" label="Tầng hoạt động" value={`${activeLevels} / ${data.levels.length}`} />
              <OperationRow icon="fas fa-door-open" label="Cổng hoạt động" value={`${activeGates} / ${data.gates.length}`} />
              <OperationRow icon="fas fa-road" label="Làn hoạt động" value={`${activeLanes} / ${data.lanes.length}`} />
            </div>
            {maintenanceGate ? (
              <div className="tw-mt-3 tw-flex tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-px-4 tw-py-3">
                <i className="fas fa-exclamation-triangle tw-mt-0.5 tw-text-lg tw-text-amber-500" />
                <div><strong className="tw-block tw-text-[0.8rem] tw-font-extrabold tw-text-amber-700">{maintenanceGate.name} đang bảo trì</strong><span className="tw-mt-1 tw-block tw-text-[0.7rem] tw-font-medium tw-text-vm-slate-500">Tạm ngưng hoạt động cho đến khi được kích hoạt lại.</span></div>
              </div>
            ) : null}
          </Card>
        </div> : <div role="status" className="tw-mt-3 tw-rounded-lg tw-bg-slate-50 tw-p-4">{loading ? "Đang tải số liệu cấu hình…" : canReadTopology ? "Chưa tải được đầy đủ số liệu cấu hình. Vui lòng làm mới để thử lại." : "Số liệu cấu hình không thuộc phạm vi truy cập của tài khoản."}</div>}

        <div className="tw-mt-3 tw-grid tw-grid-cols-[minmax(0,1.72fr)_minmax(340px,1fr)] tw-gap-3 max-[1050px]:tw-grid-cols-1">
          <Card className="tw-min-h-[258px] tw-px-5 tw-py-4 tw-shadow-none">
            <h2 className="tw-m-0 tw-text-[1rem] tw-font-extrabold tw-text-vm-slate-900">Thông tin bãi xe</h2>
            <div className="tw-mt-3 tw-grid tw-grid-cols-[300px_minmax(0,1fr)] tw-gap-5 max-[720px]:tw-grid-cols-1">
              <dl className="tw-m-0 tw-grid tw-content-start tw-grid-cols-[128px_1fr] tw-gap-y-3 tw-text-[0.78rem]">
                <dt className="tw-font-medium tw-text-vm-slate-500">Mã bãi</dt><dd className="tw-m-0 tw-font-extrabold tw-text-vm-slate-900">{selectedLot.code}</dd>
                <dt className="tw-font-medium tw-text-vm-slate-500">Đơn vị quản lý</dt><dd className="tw-m-0 tw-truncate tw-font-extrabold tw-text-vm-slate-900">{data.organization?.name ?? (data.managerAssignmentsLoaded ? "Chưa xác định" : "Chưa tải được thông tin")}</dd>
                <dt className="tw-font-medium tw-text-vm-slate-500">Giờ hoạt động</dt><dd className="tw-m-0 tw-font-extrabold tw-text-vm-slate-900">24/7</dd>
                <dt className="tw-font-medium tw-text-vm-slate-500">Trạng thái vị trí</dt><dd className="tw-m-0"><span className="tw-inline-flex tw-items-center tw-gap-1.5 tw-rounded-full tw-bg-emerald-50 tw-px-2.5 tw-py-1 tw-text-[0.7rem] tw-font-bold tw-text-emerald-700"><i className="fas fa-check-circle" />{selectedLot.latitude !== null && selectedLot.longitude !== null ? "Đã xác nhận" : "Chưa xác nhận"}</span></dd>
                <dt className="tw-font-medium tw-text-vm-slate-500">Tọa độ</dt><dd className="tw-m-0 tw-font-medium tw-text-vm-slate-700">{selectedLot.latitude !== null && selectedLot.longitude !== null ? `${Number(selectedLot.latitude).toFixed(4)}, ${Number(selectedLot.longitude).toFixed(4)}` : "—"}</dd>
              </dl>
              {selectedLot.latitude !== null && selectedLot.longitude !== null ? (
                <ParkingLocationMap className="!tw-h-[194px]" interactive={false} latitude={Number(selectedLot.latitude)} longitude={Number(selectedLot.longitude)} />
              ) : (
                <div className="tw-flex tw-h-[194px] tw-items-center tw-justify-center tw-rounded-vm-md tw-border tw-border-dashed tw-border-vm-slate-200 tw-bg-vm-slate-25 tw-text-center tw-text-[0.76rem] tw-font-semibold tw-text-vm-slate-500"><span><i className="fas fa-map-marked-alt tw-mb-2 tw-block tw-text-2xl tw-text-vm-primary" />Chưa có tọa độ để hiển thị bản đồ</span></div>
              )}
            </div>
          </Card>

          <Card className="tw-min-h-[258px] tw-px-4 tw-py-4 tw-shadow-none" {...userGuideAnchorProps("PARKING_SETUP.MANAGER_ASSIGNMENT")}>
            <h2 className="tw-m-0 tw-text-[1rem] tw-font-extrabold tw-text-vm-slate-900">Người phụ trách</h2>
            <p className="tw-m-0 tw-mt-1 tw-text-[0.68rem] tw-font-medium tw-text-vm-slate-500">Manager đang được phân công vào bãi này</p>
            <div className="tw-mt-2">
              {data.managers.slice(0, 2).map((manager, index) => (
                <div key={manager.accountId} className="tw-flex tw-h-[62px] tw-items-center tw-gap-3 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 last:tw-border-b-0">
                  <span className={cn("tw-flex tw-size-11 tw-flex-none tw-items-center tw-justify-center tw-rounded-full tw-text-sm tw-font-extrabold tw-text-white", index % 2 === 0 ? "tw-bg-gradient-to-br tw-from-slate-500 tw-to-blue-600" : "tw-bg-gradient-to-br tw-from-purple-500 tw-to-pink-500")}>{manager.displayName.slice(0, 2).toUpperCase()}</span>
                  <div className="tw-min-w-0 tw-flex-1"><strong className="tw-block tw-truncate tw-text-[0.8rem] tw-font-extrabold tw-text-vm-slate-900">{manager.displayName}</strong><span className="tw-mt-1 tw-block tw-truncate tw-text-[0.7rem] tw-font-medium tw-text-vm-slate-500">Parking Manager</span></div>
                  <i className="fas fa-ellipsis-v tw-text-vm-slate-500" />
                </div>
              ))}
              {partnerAdminDirectlyResponsible && data.managers.length === 0 ? <div className="tw-flex tw-h-[124px] tw-items-center tw-justify-center tw-rounded-vm-md tw-bg-blue-50 tw-px-4 tw-text-center tw-text-[0.76rem] tw-font-semibold tw-text-blue-700"><span><i className="fas fa-user-shield tw-mb-2 tw-block tw-text-xl" />Partner Admin đang trực tiếp phụ trách bãi xe này. Bạn vẫn có thể phân công thêm Parking Manager chuyên trách.</span></div> : null}
              {!partnerAdminDirectlyResponsible && data.managers.length === 0 ? <div className="tw-flex tw-h-[124px] tw-items-center tw-justify-center tw-text-center tw-text-[0.76rem] tw-font-semibold tw-text-vm-slate-500">{data.managerAssignmentsLoaded ? "Bãi xe chưa xác định được người phụ trách." : "Chưa tải được thông tin người phụ trách. Hãy làm mới để thử lại."}</div> : null}
            </div>
            {canManageAssignments ? <Button variant="secondary" className="tw-mt-2 tw-w-full" onClick={() => setManagerAssignmentOpen(true)}><i className="fas fa-users-cog" />Quản lý phân công</Button> : null}
          </Card>
        </div>

        <Card className="tw-mt-3 tw-px-5 tw-py-3 tw-shadow-none">
          <h2 className="tw-m-0 tw-text-[1rem] tw-font-extrabold tw-text-vm-slate-900">Đi nhanh</h2>
          <div className="tw-mt-2 tw-grid tw-grid-cols-3 tw-gap-4 max-[820px]:tw-grid-cols-1">
            {canAccessAdminRoute(user, "/admin/parking-structure") ? <QuickLink icon="fas fa-layer-group" label="Cấu trúc" description="Quản lý tầng, khu, cổng và làn" to={parkingWorkspaceHref("structure", selectedLot.parkingLotId)} /> : null}
            {canAccessAdminRoute(user, "/admin/parking-layouts") ? <QuickLink icon="far fa-map" label="Thiết kế sơ đồ" description="Chỉnh bố cục và xuất bản" to={parkingWorkspaceHref("layout", selectedLot.parkingLotId)} /> : null}
            {canAccessAdminRoute(user, "/admin/parking-live") ? <QuickLink icon="fas fa-desktop" label="Sơ đồ trực tiếp" description="Theo dõi trạng thái từng ô" to={parkingWorkspaceHref("live", selectedLot.parkingLotId)} /> : null}
          </div>
        </Card>
      </section>
      <ParkingLotEditModal
        lot={selectedLot}
        open={lotEditOpen}
        onClose={() => setLotEditOpen(false)}
        onCompleted={(updatedLot) => {
          setLots((current) => current.map((lot) => lot.parkingLotId === updatedLot.parkingLotId ? updatedLot : lot));
          setLotEditOpen(false);
          toast.success("Đã cập nhật thông tin bãi xe.");
        }}
      />

      <ParkingManagerAssignmentModal
        lot={selectedLot}
        open={managerAssignmentOpen}
        onClose={() => setManagerAssignmentOpen(false)}
        onChanged={(message) => {
          toast.success(message);
          void loadOverview(selectedLot);
        }}
      />
      <ConfirmDialog
        open={activationOpen}
        title="Kích hoạt bãi xe"
        description="Hệ thống kiểm tra lại toàn bộ điều kiện trước khi đưa bãi xe vào hoạt động."
        message={`Xác nhận kích hoạt ${selectedLot.name}? Bãi xe sẽ xuất hiện trong các chức năng vận hành và tìm kiếm công khai.`}
        confirmLabel="Kích hoạt"
        loading={activationSaving}
        onCancel={() => { if (!activationSaving) setActivationOpen(false); }}
        onConfirm={() => void handleActivation()}
      />
      <ConfirmDialog
        open={lifecycleAction !== null}
        title={lifecycleAction === "maintenance" ? "Chuyển bãi sang bảo trì" : lifecycleAction === "close" ? "Đóng bãi xe" : "Xóa bãi xe"}
        description={lifecycleAction === "maintenance"
          ? "Bãi sẽ tạm ngừng nhận các lượt xe mới cho đến khi được kích hoạt lại."
          : "Backend chỉ cho phép thực hiện khi bãi không còn khu vực đang hoạt động."}
        message={lifecycleAction === "maintenance"
          ? `Xác nhận chuyển ${selectedLot.name} sang trạng thái bảo trì?`
          : lifecycleAction === "close"
            ? `Xác nhận đóng ${selectedLot.name}?`
            : `Xác nhận xóa ${selectedLot.name} khỏi hoạt động?`}
        confirmLabel={lifecycleAction === "maintenance" ? "Chuyển bảo trì" : lifecycleAction === "close" ? "Đóng bãi" : "Xóa bãi"}
        loading={lifecycleSaving}
        tone={lifecycleAction === "close" || lifecycleAction === "delete" ? "danger" : "default"}
        onCancel={() => { if (!lifecycleSaving) setLifecycleAction(null); }}
        onConfirm={() => void handleLifecycleAction()}
      />
    </main>
  );
}
