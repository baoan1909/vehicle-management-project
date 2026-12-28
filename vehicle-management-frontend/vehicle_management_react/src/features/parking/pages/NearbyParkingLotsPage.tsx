import { Component, useCallback, useEffect, useMemo, useRef, useState, type ErrorInfo, type ReactNode } from "react";
import { Link, useSearchParams } from "react-router-dom";

import {
  getNearbyParkingLots,
  getParkingMapFeatures,
  getPublicParkingLots,
  reversePublicParkingLocation,
  recordGeolocationOutcome,
  searchPublicParkingLocations,
  type NearbyParkingLot,
  type ParkingMapFeatureStatus,
  type PublicParkingLotOption,
} from "@/features/parking/api/publicParkingApi";
import {
  NearbyParkingMap,
  type FocusedParkingLot,
  type MapPoint,
} from "@/features/parking/components/NearbyParkingMap";
import type { ParkingAddressValue } from "@/features/parking/components/ParkingAddressPicker";
import { ParkingAddressSearchDropdown } from "@/features/parking/components/ParkingAddressSearchDropdown";
import { lookupParkingByPlate, type ParkingPlateLookup } from "@/features/parking/api/customerReservationApi";
import { CustomerReservationPage } from "@/features/parking/pages/CustomerReservationPage";
import { ParkingPrepaymentPanel } from "@/features/parking/components/ParkingPrepaymentPanel";
import { UnderlineTabs } from "@/shared/components/ui/UnderlineTabs";
import { SelectMenu } from "@/shared/components/ui/SelectMenu";
import { Modal } from "@/shared/components/ui/Modal";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { UserGuideHelpButton } from "@/features/user-guide/components/UserGuideHelpButton";
import { useUserGuide } from "@/features/user-guide/context/UserGuideContext";
import { useUserGuideActivation } from "@/features/user-guide/hooks/useUserGuideActivation";

const RADIUS_OPTIONS = [1, 3, 5] as const;
const LOW_ACCURACY_THRESHOLD_METERS = 500;
const PARKING_LOT_STATUS_META = {
  ACTIVE: {
    label: "Đang hoạt động",
    badgeClass: "tw-bg-emerald-100 tw-text-emerald-800",
    numberClass: "tw-bg-teal-700",
  },
  SETUP: {
    label: "Đang thiết lập",
    badgeClass: "tw-bg-amber-100 tw-text-amber-900",
    numberClass: "tw-bg-amber-600",
  },
  MAINTENANCE: {
    label: "Đang bảo trì",
    badgeClass: "tw-bg-slate-200 tw-text-slate-800",
    numberClass: "tw-bg-slate-600",
  },
  CLOSED: {
    label: "Đã đóng",
    badgeClass: "tw-bg-red-100 tw-text-red-800",
    numberClass: "tw-bg-red-700",
  },
} satisfies Record<NearbyParkingLot["status"], {
  label: string;
  badgeClass: string;
  numberClass: string;
}>;

type MapErrorBoundaryProps = {
  children: ReactNode;
  onError: () => void;
};

class MapErrorBoundary extends Component<MapErrorBoundaryProps, { hasError: boolean }> {
  state = { hasError: false };

  static getDerivedStateFromError() {
    return { hasError: true };
  }

  componentDidCatch(_error: Error, _info: ErrorInfo) {
    this.props.onError();
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="tw-grid tw-h-full tw-min-h-[360px] tw-place-items-center tw-bg-slate-50 tw-p-8 tw-text-center">
          <div>
            <i className="fas fa-map-marked-alt tw-mb-3 tw-text-3xl tw-text-slate-400" aria-hidden="true" />
            <p className="tw-m-0 tw-font-extrabold tw-text-slate-800">Bản đồ chưa thể tải</p>
            <p className="tw-mt-2 tw-text-sm tw-text-slate-600">Bạn vẫn có thể chọn bãi trong danh sách và mở chỉ đường.</p>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}

function formatDistance(lot: NearbyParkingLot) {
  if (lot.distanceMeters < 1000) return `${Math.round(lot.distanceMeters)} m`;
  return `${Number(lot.distanceKm).toFixed(2)} km`;
}

function formatLookupDate(value: string) {
  return new Date(value).toLocaleString("vi-VN", { timeZone: "Asia/Ho_Chi_Minh" });
}

function formatLookupLocation(level: string | null, zone: string | null, space: string | null) {
  return `${level ?? "Chưa phân tầng"} · ${zone ?? "Chưa rõ khu"} · ${space ? `Ô ${space}` : "Vị trí bố trí khi đến"}`;
}

function formatLookupRemaining(milliseconds: number) {
  const seconds = Math.max(0, Math.ceil(milliseconds / 1000));
  return `${String(Math.floor(seconds / 60)).padStart(2, "0")}:${String(seconds % 60).padStart(2, "0")}`;
}

function lookupRemainingPercent(paidAt: string, deadline: string, now: number) {
  const startTime = new Date(paidAt).getTime();
  const deadlineTime = new Date(deadline).getTime();
  if (!Number.isFinite(startTime) || !Number.isFinite(deadlineTime) || deadlineTime <= startTime) return 0;
  return Math.max(0, Math.min(100, (deadlineTime - now) / (deadlineTime - startTime) * 100));
}

function createDirectionsUrl(origin: MapPoint | null, destination: Pick<NearbyParkingLot, "latitude" | "longitude">) {
  const url = new URL("https://www.google.com/maps/dir/");
  const query = new URLSearchParams({
    api: "1",
    ...(origin ? { origin: `${origin.latitude},${origin.longitude}` } : {}),
    destination: `${destination.latitude},${destination.longitude}`,
    travelmode: "driving",
  });
  url.search = query.toString();
  return url.toString();
}

function createLocationUrl(destination: NearbyParkingLot) {
  const url = new URL("https://www.google.com/maps/search/");
  url.search = new URLSearchParams({
    api: "1",
    query: `${destination.latitude},${destination.longitude}`,
  }).toString();
  return url.toString();
}

export function NearbyParkingLotsPage() {
  const { user } = useAuth();
  const { activeGuide, currentStep } = useUserGuide();
  const [searchParams, setSearchParams] = useSearchParams();
  const modalReservationId = searchParams.get("reservationId");
  const requestedTab = searchParams.get("tab");
  const [featureStatus, setFeatureStatus] = useState<ParkingMapFeatureStatus | null>(null);
  const [featureStatusError, setFeatureStatusError] = useState(false);
  const [radiusKm, setRadiusKm] = useState(5);
  const [radiusInput, setRadiusInput] = useState("5");
  const [radiusError, setRadiusError] = useState("");
  const [userLocation, setUserLocation] = useState<MapPoint | null>(null);
  const [locationLabel, setLocationLabel] = useState("");
  const [lots, setLots] = useState<NearbyParkingLot[]>([]);
  const [hasSearched, setHasSearched] = useState(false);
  const [selectedLotId, setSelectedLotId] = useState<string | null>(null);
  const [focusedLot, setFocusedLot] = useState<FocusedParkingLot | null>(null);
  const [bookingLotId, setBookingLotId] = useState<string | null>(null);
  const [reservationListOpen, setReservationListOpen] = useState(false);
  const [selectedReservation, setSelectedReservation] = useState<{ id: string; owned: boolean } | null>(null);
  const [resultsTab, setResultsTab] = useState<"nearby" | "lookup" | "prepayment">(
    () => requestedTab === "lookup" ? "lookup" : "nearby",
  );
  const [lookupPlate, setLookupPlate] = useState("");
  const [lookupParkingLotId, setLookupParkingLotId] = useState("");
  const [lookupLots, setLookupLots] = useState<PublicParkingLotOption[]>([]);
  const [lookupLotsBusy, setLookupLotsBusy] = useState(false);
  const [lookupLotsError, setLookupLotsError] = useState("");
  const [lookupLotsRetry, setLookupLotsRetry] = useState(0);
  const [lookupResult, setLookupResult] = useState<ParkingPlateLookup | null>(null);
  const [lookupBusy, setLookupBusy] = useState(false);
  const [lookupError, setLookupError] = useState("");
  const [lookupNow, setLookupNow] = useState(() => Date.now());
  const [isLocating, setIsLocating] = useState(false);
  const [isSearching, setIsSearching] = useState(false);
  const [isGeocoding, setIsGeocoding] = useState(false);
  const [showFallback, setShowFallback] = useState(false);
  const [pickingEnabled, setPickingEnabled] = useState(false);
  const [mapFailed, setMapFailed] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [address, setAddress] = useState<ParkingAddressValue>({
    addressDisplay: "",
    addressInputScheme: "CURRENT",
    currentWardCode: null,
    legacyWardCode: null,
  });
  const searchSequence = useRef(0);
  const geolocationInFlightRef = useRef(false);
  const autoLocateAttemptedRef = useRef(false);
  const manualLocationSelectedRef = useRef(false);
  const lookupSequence = useRef(0);
  const mapContainerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (requestedTab !== "lookup") return;
    setResultsTab("lookup");
    setBookingLotId(null);
  }, [requestedTab]);

  const closeReservationModal = useCallback(() => {
    setBookingLotId(null);
    setReservationListOpen(false);
    setSelectedReservation(null);
    if (modalReservationId) setSearchParams((previous) => {
      const next = new URLSearchParams(previous);
      next.delete("reservationId");
      return next;
    }, { replace: true });
  }, [modalReservationId, setSearchParams]);
  const activeLookupReservations = useMemo(() => lookupResult?.reservations.filter((reservation) =>
    new Date(reservation.checkInDeadline).getTime() > lookupNow) ?? [], [lookupResult, lookupNow]);
  const nearbyGuideEnabled = user?.roleCode === "CUSTOMER"
    && Boolean(featureStatus?.customerParkingMapEnabled && featureStatus.publicNearbySearchEnabled);

  useUserGuideActivation("CUSTOMER_NEARBY_PARKING_DISCOVERY", nearbyGuideEnabled);

  useEffect(() => {
    if (activeGuide?.code !== "CUSTOMER_NEARBY_PARKING_DISCOVERY") return;
    setResultsTab(currentStep?.anchorKey === "CUSTOMER.NEARBY.PLATE_LOOKUP" ? "lookup" : "nearby");
  }, [activeGuide?.code, currentStep?.anchorKey]);

  useEffect(() => {
    if (resultsTab !== "lookup" || !lookupResult?.reservations.length) return;
    const timer = window.setInterval(() => setLookupNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [resultsTab, lookupResult]);

  const clearPlateLookup = useCallback(() => {
    lookupSequence.current += 1;
    setLookupResult(null);
    setLookupError("");
    setLookupBusy(false);
    setFocusedLot(null);
  }, []);

  useEffect(() => {
    if (resultsTab !== "lookup") return;
    let active = true;
    const controller = new AbortController();
    setLookupLotsBusy(true);
    setLookupLotsError("");
    void getPublicParkingLots({ signal: controller.signal })
      .then((response) => {
        if (!active) return;
        setLookupLots(response.data);
      })
      .catch(() => {
        if (active && !controller.signal.aborted) {
          setLookupLotsError("Không tải được danh sách bãi xe. Vui lòng thử lại.");
        }
      })
      .finally(() => { if (active) setLookupLotsBusy(false); });
    return () => { active = false; controller.abort(); };
  }, [resultsTab, lookupLotsRetry]);

  useEffect(() => {
    if (!lookupLotsBusy && !lookupLotsError && lookupParkingLotId
      && !lookupLots.some((lot) => lot.parkingLotId === lookupParkingLotId)) {
      clearPlateLookup();
      setLookupParkingLotId("");
    }
  }, [clearPlateLookup, lookupLots, lookupLotsBusy, lookupLotsError, lookupParkingLotId]);

  const lookupLotOptions = useMemo(() => [
    { value: "", label: lookupLotsBusy ? "Đang tải bãi xe..." : "Chọn bãi xe" },
    ...[...lookupLots].sort((a, b) => a.name.localeCompare(b.name, "vi")).map((lot) => ({
      value: lot.parkingLotId,
      label: `${lot.name}${lot.addressDisplay ? ` — ${lot.addressDisplay}` : ""}`,
    })),
  ], [lookupLots, lookupLotsBusy]);

  async function submitPlateLookup() {
    if (!lookupParkingLotId || !lookupPlate.trim() || lookupLotsBusy || lookupLotsError) return;
    const sequence = ++lookupSequence.current;
    setLookupBusy(true);
    setLookupError("");
    setLookupResult(null);
    try {
      const response = await lookupParkingByPlate(lookupPlate.trim(), lookupParkingLotId);
      if (sequence === lookupSequence.current) {
        setLookupNow(Date.now());
        setLookupResult(response.data);
      }
    } catch (cause) {
      if (sequence === lookupSequence.current) {
        setLookupError(cause instanceof Error ? cause.message : "Không thể tra cứu. Vui lòng thử lại.");
      }
    } finally {
      if (sequence === lookupSequence.current) setLookupBusy(false);
    }
  }

  useEffect(() => {
    let active = true;
    void getParkingMapFeatures()
      .then((response) => {
        if (active) setFeatureStatus(response.data);
      })
      .catch(() => {
        if (active) setFeatureStatusError(true);
      });
    return () => {
      active = false;
    };
  }, []);
  const selectedLot = useMemo(
    () => lots.find((lot) => lot.parkingLotId === selectedLotId) ?? null,
    [lots, selectedLotId],
  );

  const searchNearby = useCallback(async (point: MapPoint, nextRadiusKm = radiusKm) => {
    const sequence = ++searchSequence.current;
    setHasSearched(true);
    setIsSearching(true);
    setError(null);
    setFocusedLot(null);
    try {
      const response = await getNearbyParkingLots(point.latitude, point.longitude, nextRadiusKm, 50);
      if (sequence !== searchSequence.current) return;
      setLots(response.data);
      setSelectedLotId(null);
    } catch (caught) {
      if (sequence !== searchSequence.current) return;
      setLots([]);
      setSelectedLotId(null);
      setError(caught instanceof Error ? caught.message : "Không thể tìm bãi xe lúc này. Vui lòng thử lại.");
    } finally {
      if (sequence === searchSequence.current) setIsSearching(false);
    }
  }, [radiusKm]);

  function locateAndSearch(isManualRetry = false) {
    if (geolocationInFlightRef.current) return;
    if (!featureStatus?.customerParkingMapEnabled || !featureStatus.publicNearbySearchEnabled) {
      setError("Bản đồ tìm bãi hiện chưa được bật.");
      return;
    }
    if (isManualRetry) {
      setNotice(null);
      setError(null);
      setShowFallback(false);
      setPickingEnabled(false);
      setResultsTab("nearby");
    }

    if (import.meta.env.PROD && !window.isSecureContext) {
      void recordGeolocationOutcome("INSECURE_CONTEXT").catch(() => undefined);
      setError("Định vị trên production chỉ hoạt động qua HTTPS. Hãy dùng Tìm địa chỉ để chọn khu vực.");
      if (isManualRetry) setShowFallback(true);
      return;
    }
    if (!("geolocation" in navigator)) {
      void recordGeolocationOutcome("UNSUPPORTED").catch(() => undefined);
      setError("Trình duyệt này không hỗ trợ định vị. Hãy dùng Tìm địa chỉ để chọn khu vực.");
      if (isManualRetry) setShowFallback(true);
      return;
    }

    setIsLocating(true);
    geolocationInFlightRef.current = true;
    navigator.geolocation.getCurrentPosition(
      (position) => {
        geolocationInFlightRef.current = false;
        const point: MapPoint = {
          latitude: position.coords.latitude,
          longitude: position.coords.longitude,
          accuracy: position.coords.accuracy,
        };
        setIsLocating(false);
        void recordGeolocationOutcome("GRANTED").catch(() => undefined);
        if (!isManualRetry && manualLocationSelectedRef.current) return;
        setUserLocation(point);
        setLocationLabel("Vị trí hiện tại của bạn");
        if (position.coords.accuracy > LOW_ACCURACY_THRESHOLD_METERS) {
          void recordGeolocationOutcome("LOW_ACCURACY").catch(() => undefined);
          setNotice(`Vị trí có độ chính xác thấp (khoảng ${Math.round(position.coords.accuracy)} m). Bạn có thể dùng Tìm địa chỉ để chọn lại khu vực.`);
        }
        void searchNearby(point);
      },
      (geolocationError) => {
        geolocationInFlightRef.current = false;
        setIsLocating(false);
        if (!isManualRetry && manualLocationSelectedRef.current) return;
        if (isManualRetry) setShowFallback(true);
        if (geolocationError.code === geolocationError.PERMISSION_DENIED) {
          void recordGeolocationOutcome("DENIED").catch(() => undefined);
          setError("Bạn đã từ chối quyền vị trí. Hãy cho phép GPS trong trình duyệt hoặc dùng Tìm địa chỉ.");
        } else if (geolocationError.code === geolocationError.TIMEOUT) {
          void recordGeolocationOutcome("TIMEOUT").catch(() => undefined);
          setError("Yêu cầu lấy vị trí đã hết thời gian. Hãy thử lại hoặc chọn địa chỉ.");
        } else {
          void recordGeolocationOutcome("UNAVAILABLE").catch(() => undefined);
          setError("Không lấy được vị trí. GPS có thể đang tắt hoặc tín hiệu chưa sẵn sàng.");
        }
      },
      { enableHighAccuracy: true, maximumAge: 0, timeout: 12_000 },
    );
  }

  useEffect(() => {
    if (!featureStatus?.customerParkingMapEnabled || !featureStatus.publicNearbySearchEnabled
      || autoLocateAttemptedRef.current) return;
    autoLocateAttemptedRef.current = true;
    locateAndSearch();
  }, [featureStatus]);

  async function handleAddressSearch(nextAddress: ParkingAddressValue): Promise<boolean> {
    if (!featureStatus?.geocodingProviderEnabled) {
      setError("Tra cứu tọa độ theo địa chỉ đang tạm dừng. Bạn có thể dùng GPS để tìm bãi gần mình.");
      return false;
    }
    if (nextAddress.addressDisplay.trim().length < 3) {
      setError("Hãy chọn khu vực hoặc nhập địa chỉ có ít nhất 3 ký tự.");
      return false;
    }
    setIsGeocoding(true);
    setError(null);
    setNotice(null);
    try {
      const response = await searchPublicParkingLocations(nextAddress.addressDisplay);
      const location = response.data[0];
      if (!location) {
        setError("Không tìm thấy tọa độ cho địa chỉ này. Hãy kiểm tra lại khu vực hoặc bổ sung số nhà, tên đường.");
        return false;
      }
      const point = { latitude: location.latitude, longitude: location.longitude };
      manualLocationSelectedRef.current = true;
      setUserLocation(point);
      setLocationLabel(location.displayName);
      setAddress(nextAddress);
      setPickingEnabled(false);
      setResultsTab("nearby");
      await searchNearby(point);
      return true;
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Không thể tìm tọa độ cho địa chỉ này.");
      return false;
    } finally {
      setIsGeocoding(false);
    }
  }

  function handlePickLocation(point: MapPoint) {
    manualLocationSelectedRef.current = true;
    setUserLocation(point);
    setLocationLabel("Điểm bạn chọn trên bản đồ");
    setPickingEnabled(false);
    setError(null);
    setNotice("Đã chọn điểm trên bản đồ và đang tìm bãi xe gần đó.");
    setResultsTab("nearby");
    void searchNearby(point);
    if (featureStatus?.geocodingProviderEnabled) {
      void reversePublicParkingLocation(point.latitude, point.longitude)
        .then((response) => {
          if (response.data[0]) setLocationLabel(response.data[0].displayName);
        })
        .catch(() => undefined);
    }
  }

  function handleAddressDropdownOpen(open: boolean) {
    setShowFallback(open);
    if (open) { setPickingEnabled(false); setNotice(null); }
  }

  function selectResultsTab(tab: "nearby" | "lookup" | "prepayment") {
    if (tab === resultsTab) return;
    lookupSequence.current += 1;
    setLookupBusy(false);
    setLookupNow(Date.now());
    setResultsTab(tab);
    if (tab !== "lookup") setFocusedLot(null);
  }

  function handleRadiusChange(nextRadius: number) {
    if (geolocationInFlightRef.current || isSearching) return;
    if (!Number.isInteger(nextRadius) || nextRadius < 1 || nextRadius > 50) {
      setRadiusError("Nhập bán kính là số nguyên từ 1 đến 50 km.");
      return;
    }
    setRadiusError("");
    setRadiusInput(String(nextRadius));
    setRadiusKm(nextRadius);
    setSelectedLotId(null);
    if (hasSearched && userLocation) void searchNearby(userLocation, nextRadius);
  }

  function openLookupDirections(record: {
    parkingLotId: string;
    parkingLotName: string | null;
    latitude: number | null;
    longitude: number | null;
  }) {
    if (record.latitude == null || record.longitude == null
      || !Number.isFinite(record.latitude) || !Number.isFinite(record.longitude)) {
      setLookupError("Bãi xe này chưa có tọa độ để mở chỉ đường.");
      return;
    }
    setLookupError("");
    setSelectedLotId(record.parkingLotId);
    setFocusedLot({ parkingLotId: record.parkingLotId, name: record.parkingLotName ?? "Bãi xe đã tra cứu",
      latitude: record.latitude, longitude: record.longitude });
    window.open(createDirectionsUrl(null, { latitude: record.latitude, longitude: record.longitude }),
      "_blank", "noopener,noreferrer");
  }

  const activeReservationId = selectedReservation?.id ?? modalReservationId;
  const reservationModal = bookingLotId || modalReservationId || reservationListOpen ? (
    <Modal open onClose={closeReservationModal} width={bookingLotId ? "xl" : "lg"}
      title={bookingLotId ? "Đặt chỗ trước" : activeReservationId ? "Chi tiết đặt chỗ" : "Đặt chỗ của tôi"}
      headerExtra={selectedReservation ? (
        <button type="button" onClick={() => setSelectedReservation(null)}
          className="tw-border-0 tw-bg-transparent tw-p-0 tw-text-sm tw-font-bold tw-text-blue-700">
          <i className="fas fa-arrow-left tw-mr-2" aria-hidden="true" />Danh sách đặt chỗ
        </button>
      ) : undefined}>
      <CustomerReservationPage key={activeReservationId ?? bookingLotId ?? "list"} embedded
        modalParkingLotId={bookingLotId ?? undefined} modalReservationId={activeReservationId ?? undefined}
        modalReservationOwned={selectedReservation?.owned} onClose={closeReservationModal}
        onSelectReservation={(id, owned) => setSelectedReservation({ id, owned })}
        onLookup={() => {
          closeReservationModal();
          setResultsTab("lookup");
          requestAnimationFrame(() => document.getElementById("parking-plate-lookup")?.focus());
        }} />
    </Modal>
  ) : null;
  const myReservationsLink = (
    <Link to={hasAnyPermission(user, ["PAYMENT_CREATE_OWN"]) ? "/customer/reservations" : "/reservations"}
      onClick={(event) => {
        if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        event.preventDefault();
        setBookingLotId(null);
        setSelectedReservation(null);
        setReservationListOpen(true);
      }}
      className="tw-inline-flex tw-shrink-0 tw-items-center tw-gap-1.5 tw-text-xs tw-font-semibold tw-text-blue-700 tw-no-underline hover:tw-underline focus-visible:tw-outline-blue-600 sm:tw-text-sm">
      Đặt chỗ của tôi<i className="fas fa-arrow-right" aria-hidden="true" />
    </Link>
  );

  if (!featureStatus && !featureStatusError) {
    return (
      <>
      <main className="tw-grid tw-min-h-[calc(100vh-72px)] tw-place-items-center tw-bg-slate-50 tw-p-6" role="status">
        <p className="tw-font-extrabold tw-text-slate-700">Đang kiểm tra trạng thái bản đồ...</p>
      </main>
      {reservationModal}
      </>
    );
  }

  if (
    featureStatusError ||
    !featureStatus?.customerParkingMapEnabled ||
    !featureStatus.publicNearbySearchEnabled
  ) {
    return (
      <>
      <main className="tw-grid tw-min-h-[calc(100vh-72px)] tw-place-items-center tw-bg-slate-50 tw-p-6">
        <section className="tw-max-w-xl tw-rounded-vm-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-8 tw-text-center tw-shadow-sm" role="status">
          <i className="fas fa-map-marked-alt tw-text-4xl tw-text-slate-300" aria-hidden="true" />
          <h1 className="tw-mb-2 tw-mt-4 tw-text-2xl tw-font-black tw-text-slate-950">Bản đồ tìm bãi hiện chưa được bật</h1>
          <p className="tw-m-0 tw-text-slate-600">Hệ thống đang triển khai theo từng giai đoạn. Vui lòng quay lại sau.</p>
        </section>
      </main>
      {reservationModal}
      </>
    );
  }
  return (
    <>
    <main className="tw-min-h-[calc(100vh-72px)] tw-bg-slate-50 tw-px-4 tw-py-8 sm:tw-px-6 lg:tw-px-8">
      <div className="tw-mx-auto tw-max-w-[1440px]">
        <section
          className="tw-relative tw-isolate tw-overflow-hidden tw-rounded-[28px] tw-bg-[#020617] tw-p-6 tw-text-white tw-shadow-xl sm:tw-p-9"
        >
          <img
            alt=""
            aria-hidden="true"
            className="tw-absolute tw-inset-0 tw-h-full tw-w-full tw-object-cover tw-object-center max-[640px]:tw-opacity-45"
            src="/assets/customer/portal/nearby-parking-hero-v1.png"
            decoding="async"
            fetchPriority="low"
          />
          <div
            aria-hidden="true"
            className="tw-absolute tw-inset-0 tw-bg-[linear-gradient(90deg,rgba(2,6,23,.98)_0%,rgba(2,6,23,.9)_42%,rgba(23,37,84,.44)_68%,rgba(29,78,216,.12)_100%)] max-[640px]:tw-bg-[linear-gradient(90deg,rgba(2,6,23,.96),rgba(2,6,23,.78))]"
          />
          <div className="tw-relative tw-z-[1] tw-max-w-3xl">
            <span className="tw-inline-flex tw-items-center tw-gap-2 tw-rounded-full tw-bg-white/10 tw-px-3 tw-py-1 tw-text-xs tw-font-extrabold tw-uppercase tw-tracking-wider">
              <i className="fas fa-location-arrow" aria-hidden="true" /> Tìm bãi xe
            </span>
            <h1 className="tw-mb-3 tw-mt-4 tw-text-3xl tw-font-black tw-leading-tight sm:tw-text-5xl">Tìm bãi xe gần bạn trong vài giây</h1>
            <p data-user-guide-anchor="CUSTOMER.NEARBY.LOCATION_MODE" className="tw-mb-4 tw-max-w-2xl tw-text-sm tw-leading-6 tw-text-blue-100 sm:tw-text-base">
              Khi bạn cho phép truy cập vị trí, trang tự hiển thị bản đồ và các bãi trong bán kính đã chọn. Bạn cũng có thể tìm theo địa chỉ hoặc chọn điểm trên bản đồ. Vị trí không được lưu vào trình duyệt.
            </p>
            <UserGuideHelpButton className="!tw-text-white hover:!tw-text-blue-100" enabled={nearbyGuideEnabled} guideCode="CUSTOMER_NEARBY_PARKING_DISCOVERY" />
          </div>
        </section>

        <section className="tw-mt-5 tw-grid tw-gap-4" aria-label="Thiết lập tìm kiếm">
          <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3 tw-rounded-vm-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-4 tw-shadow-sm">
            <div className="tw-w-full tw-min-w-0 sm:tw-w-[520px] sm:tw-max-w-full">
              <p className="tw-m-0 tw-text-xs tw-font-extrabold tw-uppercase tw-tracking-wide tw-text-slate-500">Bán kính tìm kiếm</p>
              <form data-user-guide-anchor="CUSTOMER.NEARBY.RADIUS" noValidate className="tw-mt-2 tw-flex tw-w-full tw-items-center tw-gap-2" aria-label="Nhập bán kính tìm kiếm"
                onSubmit={(event) => { event.preventDefault(); handleRadiusChange(Number(radiusInput)); }}>
                <SelectMenu ariaLabel="Bán kính tùy chỉnh (km)" value={radiusInput} portal searchable={false}
                  className="tw-min-w-0 tw-flex-1" triggerClassName="!tw-h-[50px] !tw-rounded-full"
                  editable={{ inputMode: "numeric", suffix: "km", describedBy: "parking-radius-hint", invalid: Boolean(radiusError), placeholder: "Nhập bán kính" }}
                  options={RADIUS_OPTIONS.map((option) => ({ label: `${option} km`, value: String(option) }))}
                  onChange={(value) => { if (/^\d*$/.test(value)) { setRadiusInput(value); setRadiusError(""); } }} />
                <button data-user-guide-anchor="CUSTOMER.NEARBY.SEARCH_ACTION" type="submit" disabled={isLocating || isSearching} aria-busy={isLocating || isSearching}
                  className="tw-h-[50px] tw-shrink-0 tw-rounded-full tw-border-0 tw-bg-vm-primary tw-px-4 tw-text-sm tw-font-extrabold tw-text-white hover:tw-bg-vm-primary-hover disabled:tw-cursor-wait disabled:tw-opacity-70">
                  {isLocating ? <><i className="fas fa-spinner fa-spin tw-mr-2" aria-hidden="true" />Đang lấy vị trí...</> : isSearching ? "Đang tìm..." : "Áp dụng"}
                </button>
              </form>
              <p id="parking-radius-hint" className={`tw-mb-0 tw-mt-2 tw-text-xs ${radiusError ? "tw-font-bold tw-text-red-700" : "tw-text-slate-500"}`}
                role={radiusError ? "alert" : undefined}>{radiusError || "Nhập số nguyên từ 1 đến 50 km."}</p>
            </div>
            <div className="tw-flex tw-w-full tw-flex-col tw-gap-3 sm:tw-w-auto sm:tw-flex-row sm:tw-items-center">
              <button type="button" aria-pressed={pickingEnabled}
                className={`tw-inline-flex tw-min-h-[54px] tw-shrink-0 tw-items-center tw-justify-center tw-gap-2 tw-rounded-xl tw-border tw-border-solid tw-px-4 tw-text-sm tw-font-extrabold tw-transition ${pickingEnabled ? "tw-border-vm-primary tw-bg-brand-50 tw-text-vm-primary" : "tw-border-slate-200 tw-bg-white tw-text-slate-700 hover:tw-border-brand-200 hover:tw-bg-brand-50"}`}
                onClick={() => {
                  setPickingEnabled((current) => !current);
                  setShowFallback(false);
                  setError(null);
                  setNotice(pickingEnabled ? null : "Hãy chạm hoặc nhấp vào vị trí mong muốn trên bản đồ.");
                  if (!pickingEnabled) mapContainerRef.current?.scrollIntoView({ behavior: "smooth", block: "center" });
                }}>
                <i className="fas fa-map-pin" aria-hidden="true" />
                {pickingEnabled ? "Đang chờ chọn điểm" : "Chọn điểm trên bản đồ"}
              </button>
              <ParkingAddressSearchDropdown value={address} open={showFallback} onOpenChange={handleAddressDropdownOpen}
                onApply={handleAddressSearch} searching={isGeocoding} enabled={featureStatus.geocodingProviderEnabled} error={error} />
            </div>
          </div>
        </section>

        <div className="tw-mt-4" aria-live="polite" aria-atomic="true">
          {error && !showFallback ? (
            <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-red-200 tw-bg-red-50 tw-p-4 tw-font-bold tw-text-red-800" role="alert">
              <i className="fas fa-exclamation-circle tw-mr-2" aria-hidden="true" />{error}
            </div>
          ) : notice ? (
            <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-p-4 tw-font-bold tw-text-amber-900">
              <i className="fas fa-info-circle tw-mr-2" aria-hidden="true" />{notice}
            </div>
          ) : null}
        </div>

        <section className="tw-mt-4 tw-grid tw-gap-4 lg:tw-grid-cols-[minmax(0,1.45fr)_minmax(340px,.75fr)]" aria-label="Kết quả tìm bãi xe">
          <div data-user-guide-anchor="CUSTOMER.NEARBY.MAP" ref={mapContainerRef} className="tw-relative tw-min-h-[360px] tw-overflow-hidden tw-rounded-vm-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-shadow-sm lg:tw-sticky lg:tw-top-[88px] lg:tw-h-[calc(100vh-112px)] lg:tw-min-h-[540px]">
            <MapErrorBoundary onError={() => setMapFailed(true)}>
              {userLocation || pickingEnabled ? <NearbyParkingMap
                focusedLot={focusedLot}
                lots={lots}
                onMapError={() => setMapFailed(true)}
                onPickLocation={handlePickLocation}
                onSelectLot={(parkingLotId) => { setFocusedLot(null); setSelectedLotId(parkingLotId); }}
                pickingEnabled={pickingEnabled}
                radiusKm={radiusKm}
                selectedLotId={selectedLotId}
                userLocation={userLocation}
              /> : (
                <div className="tw-grid tw-h-full tw-min-h-[360px] tw-place-items-center tw-bg-slate-50 tw-p-8 tw-text-center" role="status">
                  <div>
                    <i className={`fas ${isLocating ? "fa-spinner fa-spin" : "fa-map-marker-alt"} tw-mb-3 tw-text-3xl tw-text-blue-600`} aria-hidden="true" />
                    <p className="tw-m-0 tw-font-extrabold tw-text-slate-800">
                      {isLocating ? "Đang xác định vị trí của bạn..." : "Chưa có vị trí để hiển thị bản đồ"}
                    </p>
                    {!isLocating ? (
                      <>
                        <p className="tw-mt-2 tw-text-sm tw-text-slate-600">Bạn có thể thử định vị lại, tìm địa chỉ hoặc chọn điểm trên bản đồ.</p>
                        <button type="button" onClick={() => locateAndSearch(true)}
                          className="tw-mt-3 tw-rounded-full tw-border-0 tw-bg-vm-primary tw-px-5 tw-py-2 tw-font-bold tw-text-white hover:tw-bg-vm-primary-hover">
                          Thử lại định vị
                        </button>
                      </>
                    ) : null}
                  </div>
                </div>
              )}
            </MapErrorBoundary>
            {pickingEnabled ? (
              <div className="tw-pointer-events-none tw-absolute tw-left-3 tw-right-3 tw-top-3 tw-z-[500] tw-rounded-full tw-bg-brand-50/95 tw-px-4 tw-py-2 tw-text-center tw-text-sm tw-font-black tw-text-vm-primary tw-shadow">
                Chạm vào bản đồ để đặt vị trí tìm kiếm
              </div>
            ) : null}
          </div>

          <div className="tw-min-w-0">
            <UnderlineTabs value={resultsTab} onChange={(tab) => selectResultsTab(tab as "nearby" | "lookup" | "prepayment")}
              tabs={[{ label: "Kết quả gần nhất", value: "nearby" }, { label: "Tra cứu vị trí đỗ xe", value: "lookup" }, { label: "Thanh toán trước", value: "prepayment" }]}
              ariaLabel="Kết quả và tra cứu bãi xe" idPrefix="parking" className="tw-mb-4" />

              <section data-user-guide-anchor="CUSTOMER.NEARBY.PLATE_LOOKUP" id="parking-lookup-panel" role="tabpanel" aria-labelledby="parking-lookup-tab" hidden={resultsTab !== "lookup"} tabIndex={0} className="tw-space-y-3">
                <div className="tw-flex tw-items-center tw-justify-between tw-gap-3">
                  <h2 className="tw-m-0 tw-text-xl tw-font-black tw-text-slate-950 sm:tw-text-2xl">Tra cứu vị trí đỗ xe</h2>
                  {myReservationsLink}
                </div>
                <form onSubmit={(event) => { event.preventDefault(); void submitPlateLookup(); }}
                  className="tw-flex tw-flex-wrap tw-gap-2 tw-rounded-vm-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-3 tw-shadow-sm">
                  <div className="tw-w-full tw-min-w-0 tw-space-y-2">
                    <p className="tw-m-0 tw-text-sm tw-font-bold tw-text-slate-800">Bãi xe <span className="tw-text-red-600">*</span></p>
                    <SelectMenu ariaLabel="Bãi xe tra cứu" name="lookupParkingLotId"
                      value={lookupParkingLotId} options={lookupLotOptions} clearValue=""
                      searchable searchPlaceholder="Tìm tên hoặc địa chỉ bãi xe..." truncateTriggerLabel
                      disabled={lookupLotsBusy || Boolean(lookupLotsError) || lookupLots.length === 0}
                      className="tw-w-full tw-min-w-0" triggerClassName="!tw-h-11 !tw-min-w-0"
                      onChange={(value) => { clearPlateLookup(); setLookupParkingLotId(value); }} />
                    {lookupLotsError ? <div role="alert" className="tw-text-sm tw-text-red-700">
                      {lookupLotsError}{" "}
                      <button type="button" onClick={() => setLookupLotsRetry((value) => value + 1)}
                        className="tw-border-0 tw-bg-transparent tw-font-bold tw-text-blue-700 tw-underline">Thử lại</button>
                    </div> : !lookupLotsBusy && lookupLots.length === 0 ? (
                      <p role="status" className="tw-m-0 tw-text-sm tw-text-slate-600">Chưa có bãi xe để tra cứu.</p>
                    ) : null}
                  </div>
                  <label htmlFor="parking-plate-lookup" className="tw-w-full tw-text-sm tw-font-bold tw-text-slate-800">Biển số xe <span className="tw-text-red-600">*</span></label>
                  <input id="parking-plate-lookup" value={lookupPlate} maxLength={20}
                    aria-label="Biển số xe" required disabled={!lookupParkingLotId}
                    onChange={(event) => {
                      clearPlateLookup();
                      setLookupPlate(event.target.value);
                    }}
                    placeholder="Ví dụ: 60A-999.99"
                    className="tw-min-h-10 tw-min-w-0 tw-flex-1 tw-rounded-lg tw-border tw-border-solid tw-border-slate-300 tw-px-3" />
                  <button type="submit" disabled={lookupBusy || !lookupParkingLotId || !lookupPlate.trim() || lookupLotsBusy || Boolean(lookupLotsError)}
                    className="tw-min-h-10 tw-rounded-lg tw-border-0 tw-bg-blue-700 tw-px-4 tw-font-bold tw-text-white disabled:tw-opacity-50">
                    {lookupBusy ? "Đang tìm..." : "Tra cứu"}
                  </button>
                </form>
                {lookupError ? <p role="alert" className="tw-rounded-lg tw-bg-red-50 tw-p-3 tw-text-sm tw-text-red-800">{lookupError}</p> : null}
                {lookupResult && lookupResult.sessions.length > 1 ? (
                  <p role="status" className="tw-rounded-lg tw-bg-amber-50 tw-p-3 tw-text-sm tw-text-amber-900">
                    Có nhiều phiên đang mở cho biển số này tại bãi đã chọn. Vui lòng liên hệ nhân viên để kiểm tra; các phiên cũ vẫn được giữ nguyên.
                  </p>
                ) : null}
                {lookupResult && lookupResult.sessions.length === 0 && activeLookupReservations.length === 0 ? (
                  <p role="status" className="tw-rounded-vm-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-4 tw-text-sm">
                    Không tìm thấy xe đang gửi hoặc đặt chỗ còn hiệu lực tại bãi đã chọn.
                  </p>
                ) : null}
                {lookupResult?.sessions.map((session, index) => (
                  <article key={`${session.parkingLotName}-${session.checkInTime}-${index}`}
                    role="button" tabIndex={0} onClick={() => openLookupDirections(session)}
                    onKeyDown={(event) => { if (event.key === "Enter" || event.key === " ") { event.preventDefault(); openLookupDirections(session); } }}
                    aria-label={`Mở Google Maps chỉ đường đến ${session.parkingLotName ?? "bãi xe"}`}
                    className="tw-cursor-pointer tw-rounded-vm-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-4 tw-shadow-sm tw-transition hover:tw-border-blue-500 hover:tw-shadow-md focus-visible:tw-outline focus-visible:tw-outline-2 focus-visible:tw-outline-blue-600">
                    <h3 className="tw-mt-0 tw-text-base tw-font-black tw-text-slate-950">Phiên gửi xe đang diễn ra</h3>
                    <p className="tw-mb-1 tw-text-sm">Biển số: <strong>{session.licensePlate}</strong> · Loại xe: <strong>{session.vehicleTypeName ?? "Chưa rõ"}</strong></p>
                    <p className="tw-mb-1 tw-text-sm">Check-in: <strong>{formatLookupDate(session.checkInTime)}</strong></p>
                    <p className="tw-mb-1 tw-text-sm">Bãi xe: <strong>{session.parkingLotName ?? "Chưa rõ"}</strong></p>
                    <p className="tw-mb-0 tw-text-sm">Vị trí: <strong>{formatLookupLocation(session.parkingLevelName, session.zoneName, session.parkingSpaceCode)}</strong></p>
                    <p className="tw-mb-0 tw-mt-2 tw-text-xs tw-font-bold tw-text-blue-700">Nhấn để mở chỉ đường trên Google Maps</p>
                  </article>
                ))}
                {activeLookupReservations.map((reservation, index) => {
                  const remainingPercent = lookupRemainingPercent(reservation.paidAt, reservation.checkInDeadline, lookupNow);
                  return (
                    <article key={`${reservation.parkingLotName}-${reservation.checkInDeadline}-${index}`}
                      role="button" tabIndex={0} onClick={() => openLookupDirections(reservation)}
                      onKeyDown={(event) => { if (event.key === "Enter" || event.key === " ") { event.preventDefault(); openLookupDirections(reservation); } }}
                      aria-label={`Mở Google Maps chỉ đường đến ${reservation.parkingLotName ?? "bãi xe"}`}
                      className="tw-cursor-pointer tw-rounded-vm-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-4 tw-shadow-sm tw-transition hover:tw-border-blue-500 hover:tw-shadow-md focus-visible:tw-outline focus-visible:tw-outline-2 focus-visible:tw-outline-blue-600">
                      <h3 className="tw-mt-0 tw-text-base tw-font-black tw-text-slate-950">Đặt chỗ còn hiệu lực</h3>
                      <p className="tw-mb-1 tw-text-sm">Biển số: <strong>{reservation.licensePlate}</strong> · Đã trả trước: <strong>{new Intl.NumberFormat("vi-VN").format(reservation.prepaidAmount)}đ</strong></p>
                      <p className="tw-mb-1 tw-text-sm">Thanh toán: <strong>{formatLookupDate(reservation.paidAt)}</strong></p>
                      <p className="tw-mb-1 tw-text-sm">Hạn check-in: <strong>{formatLookupDate(reservation.checkInDeadline)}</strong></p>
                      <p className="tw-mb-1 tw-text-sm">Bãi xe: <strong>{reservation.parkingLotName ?? "Chưa rõ"}</strong></p>
                      <p className="tw-mb-0 tw-text-sm">Vị trí: <strong>{formatLookupLocation(reservation.parkingLevelName, reservation.zoneName, reservation.parkingSpaceCode)}</strong></p>
                      <div className="tw-mt-3 tw-flex tw-justify-between tw-text-xs tw-font-bold">
                        <span>Thời gian còn lại để check-in</span>
                        <span>{formatLookupRemaining(new Date(reservation.checkInDeadline).getTime() - lookupNow)}</span>
                      </div>
                      <div className="tw-mt-1 tw-h-2 tw-overflow-hidden tw-rounded-full tw-bg-slate-200" role="progressbar"
                        aria-label="Thời gian giữ chỗ còn lại" aria-valuemin={0} aria-valuemax={100}
                        aria-valuenow={Math.round(remainingPercent)}>
                        <div className="tw-h-full tw-rounded-full tw-bg-blue-600 tw-transition-[width] tw-duration-1000"
                          style={{ width: `${remainingPercent}%` }} />
                      </div>
                      <p className="tw-mb-0 tw-mt-2 tw-text-xs tw-font-bold tw-text-blue-700">Nhấn để mở chỉ đường trên Google Maps</p>
                    </article>
                  );
                })}
              </section>

            <section id="parking-prepayment-panel" role="tabpanel" aria-labelledby="parking-prepayment-tab"
              hidden={resultsTab !== "prepayment"} tabIndex={0}>
              <ParkingPrepaymentPanel />
            </section>

            <section data-user-guide-anchor="CUSTOMER.NEARBY.RESULT_LIST" id="parking-nearby-panel" role="tabpanel" aria-labelledby="parking-nearby-tab" hidden={resultsTab !== "nearby"} tabIndex={0}>
              <div data-user-guide-anchor="CUSTOMER.NEARBY.LOT_ACTIONS" className="tw-mb-3 tw-flex tw-items-end tw-justify-between tw-gap-3">
                <div>
                  <h2 className="tw-m-0 tw-text-xl tw-font-black tw-text-slate-950 sm:tw-text-2xl">Bãi xe trong {radiusKm} km</h2>
                  {hasSearched && userLocation && !isSearching ? <span className="tw-text-sm tw-font-bold tw-text-slate-500">{lots.length} bãi</span> : null}
                </div>
                {myReservationsLink}
              </div>
            {locationLabel ? (
              <p className="tw-rounded-vm-md tw-bg-blue-50 tw-p-3 tw-text-sm tw-font-bold tw-text-blue-900">
                <i className="fas fa-location-arrow tw-mr-2" aria-hidden="true" />{locationLabel}
              </p>
            ) : null}
            {mapFailed ? (
              <p className="tw-rounded-vm-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-p-3 tw-text-sm tw-font-bold tw-text-amber-900" role="status">
                Bản đồ hoặc tile đang lỗi. Danh sách và nút chỉ đường vẫn hoạt động bình thường.
              </p>
            ) : null}

            {isSearching ? (
              <div className="tw-grid tw-min-h-48 tw-place-items-center tw-rounded-vm-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-8 tw-text-center" role="status">
                <div><i className="fas fa-spinner fa-spin tw-text-3xl tw-text-blue-600" aria-hidden="true" /><p className="tw-mb-0 tw-mt-3 tw-font-extrabold">Đang tìm bãi xe...</p></div>
              </div>
            ) : !userLocation ? (
              <div className="tw-rounded-vm-lg tw-border tw-border-dashed tw-border-slate-300 tw-bg-white tw-p-8 tw-text-center">
                <i className="fas fa-route tw-text-4xl tw-text-slate-300" aria-hidden="true" />
                <p className="tw-mb-1 tw-mt-4 tw-font-black tw-text-slate-900">{isLocating ? "Đang xác định vị trí của bạn" : "Chưa có vị trí tìm kiếm"}</p>
                <p className="tw-m-0 tw-text-sm tw-text-slate-600">{isLocating ? "Danh sách bãi sẽ xuất hiện sau khi định vị xong." : "Bạn có thể thử định vị lại hoặc chọn khu vực thủ công."}</p>
              </div>
            ) : !hasSearched ? (
              <div className="tw-rounded-vm-lg tw-border tw-border-dashed tw-border-slate-300 tw-bg-white tw-p-8 tw-text-center" role="status">
                <i className="fas fa-search-location tw-text-4xl tw-text-slate-300" aria-hidden="true" />
                <p className="tw-mb-1 tw-mt-4 tw-font-black tw-text-slate-900">Đang chuẩn bị tìm bãi xe...</p>
              </div>
            ) : !error && lots.length === 0 ? (
              <div className="tw-rounded-vm-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-8 tw-text-center" role="status">
                <i className="fas fa-parking tw-text-4xl tw-text-slate-300" aria-hidden="true" />
                <p className="tw-mb-1 tw-mt-4 tw-font-black tw-text-slate-900">Không có bãi trong {radiusKm} km</p>
                <p className="tw-m-0 tw-text-sm tw-text-slate-600">Hãy thử tăng bán kính hoặc chọn một điểm khác.</p>
              </div>
            ) : (
              <ol className="tw-m-0 tw-grid tw-list-none tw-gap-3 tw-p-0" aria-label="Danh sách bãi xe theo khoảng cách tăng dần">
                {lots.map((lot, index) => {
                  const selected = lot.parkingLotId === selectedLotId;
                  const statusMeta = PARKING_LOT_STATUS_META[lot.status];
                  return (
                    <li key={lot.parkingLotId}>
                      <article className={`tw-rounded-vm-lg tw-border tw-border-solid tw-bg-white tw-p-4 tw-shadow-sm tw-transition ${selected ? "tw-border-blue-500 tw-ring-2 tw-ring-blue-100" : "tw-border-slate-200"}`}>
                        <button
                          className="tw-w-full tw-border-0 tw-bg-transparent tw-p-0 tw-text-left"
                          type="button"
                          aria-expanded={selected}
                          onClick={() => { setFocusedLot(null); setSelectedLotId(lot.parkingLotId); }}
                        >
                          <div className="tw-flex tw-items-start tw-gap-3">
                            <span className={`tw-grid tw-h-9 tw-w-9 tw-flex-none tw-place-items-center tw-rounded-full tw-font-black tw-text-white ${statusMeta.numberClass}`} aria-hidden="true">{index + 1}</span>
                            <span className="tw-min-w-0 tw-flex-1">
                              <span className="tw-flex tw-flex-wrap tw-items-center tw-gap-2">
                                <strong className="tw-text-base tw-font-black tw-text-slate-950">{lot.name}</strong>
                                <span className={`tw-rounded-full tw-px-2.5 tw-py-1 tw-text-xs tw-font-black ${statusMeta.badgeClass}`}>
                                  {statusMeta.label}
                                </span>
                              </span>
                              <span className="tw-mt-1 tw-block tw-text-sm tw-leading-5 tw-text-slate-600">{lot.addressDisplay || "Địa chỉ đang cập nhật"}</span>
                            </span>
                            <span className="tw-whitespace-nowrap tw-rounded-full tw-bg-blue-50 tw-px-3 tw-py-1 tw-text-sm tw-font-black tw-text-blue-800">{formatDistance(lot)}</span>
                          </div>
                        </button>
                        {selected && userLocation ? (
                          <div className="tw-mt-4 tw-border-0 tw-border-t tw-border-solid tw-border-slate-100 tw-pt-4">
                            {lot.status !== "ACTIVE" ? (
                              <p className="tw-mb-3 tw-mt-0 tw-rounded-vm-md tw-bg-amber-50 tw-p-3 tw-text-sm tw-font-bold tw-text-amber-900">
                                Bãi xe {statusMeta.label.toLocaleLowerCase("vi-VN")} và chưa nhận xe. Bạn có thể xem vị trí để tham khảo cho lần sau.
                              </p>
                            ) : null}
                            <div className="tw-flex tw-gap-2">
                              <a
                                className={`tw-inline-flex tw-min-h-11 tw-min-w-0 tw-items-center tw-justify-center tw-gap-2 tw-rounded-full tw-bg-slate-950 tw-px-2 tw-text-sm tw-font-black tw-text-white hover:tw-bg-blue-700 hover:tw-text-white hover:tw-no-underline ${lot.status === "ACTIVE" ? "tw-flex-1" : "tw-w-full"}`}
                                href={lot.status === "ACTIVE" ? createDirectionsUrl(userLocation, lot) : createLocationUrl(lot)}
                                target="_blank"
                                rel="noopener noreferrer"
                                aria-label={lot.status === "ACTIVE" ? `Mở Google Maps chỉ đường đến ${lot.name}` : `Xem vị trí ${lot.name} trên Google Maps`}
                              >
                                <i className={`fas ${lot.status === "ACTIVE" ? "fa-directions" : "fa-map-marker-alt"}`} aria-hidden="true" />
                                {lot.status === "ACTIVE" ? "Chỉ đường" : "Xem vị trí trên Google Maps"}
                              </a>
                              {lot.status === "ACTIVE" ? (
                                <button type="button" onClick={() => setBookingLotId(lot.parkingLotId)}
                                  className="tw-inline-flex tw-min-h-11 tw-min-w-0 tw-flex-1 tw-items-center tw-justify-center tw-rounded-full tw-bg-blue-700 tw-px-2 tw-text-sm tw-font-bold tw-text-white hover:tw-bg-blue-800 hover:tw-text-white hover:tw-no-underline">
                                  <i className="fas fa-calendar-check tw-mr-2" aria-hidden="true" />Đặt chỗ trước
                                </button>
                              ) : null}
                            </div>
                            {lot.status === "ACTIVE" ? (
                              <Link to={`/pricing/${encodeURIComponent(lot.parkingLotId)}`}
                                className="tw-mt-2 tw-inline-flex tw-min-h-[44px] tw-w-full tw-items-center tw-justify-center tw-gap-2 tw-rounded-full tw-border tw-border-solid tw-border-brand-200 tw-bg-brand-50 tw-text-sm tw-font-extrabold tw-text-vm-primary hover:tw-bg-brand-100 hover:tw-text-vm-primary hover:tw-no-underline">
                                <i className="fas fa-ticket-alt" aria-hidden="true" />Đăng ký vé
                              </Link>
                            ) : null}
                          </div>
                        ) : null}
                      </article>
                    </li>
                  );
                })}
              </ol>
            )}

            {selectedLot && userLocation ? (
              <p className="tw-mb-0 tw-mt-4 tw-text-center tw-text-xs tw-leading-5 tw-text-slate-500">
                {selectedLot.status === "ACTIVE"
                  ? "Google Maps sẽ mở ở tab mới với chế độ lái xe. Liên kết chỉ đường không cần API key."
                  : "Bãi chưa hoạt động chỉ được hiển thị để tham khảo vị trí và khoảng cách."}
              </p>
            ) : null}
            </section>
          </div>
        </section>
      </div>
    </main>
    {reservationModal}
    </>
  );
}
