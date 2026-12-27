import { forwardRef, useEffect, useImperativeHandle, useRef, useState, type ChangeEvent, type DragEvent } from "react";

import { Card, CardContent, CardHeader } from "@/components/ui";
import { cn } from "@/lib/cn";

type CaptureResult = {
  file: File;
  url: string;
};

type OcrStatus = "idle" | "recognizing" | "success" | "review" | "error";
type CameraStatus = "ACTIVE" | "OFFLINE" | "MAINTENANCE" | "RETIRED";
type CaptureScene = "lane" | "driver" | "vehicle";

const LANE_IMAGE_MAX_EDGE = 1280;
const LANE_IMAGE_JPEG_QUALITY = 0.86;

type CameraCaptureBoxProps = {
  compact?: boolean;
  label: string;
  onCaptureChange?: (capture: CaptureResult | null) => void;
  restoredImageUrl?: string;
  scene: CaptureScene;
};

export type CameraCaptureBoxHandle = {
  captureFrame: () => Promise<boolean>;
  clear: (restartCamera?: boolean) => void;
  startCamera: () => Promise<void>;
  stopCamera: () => void;
  uploadFile: (file: File) => void;
};

function CameraLoadingScene({ compact }: { compact?: boolean }) {
  return (
    <div className="tw-relative tw-flex tw-h-full tw-w-full tw-items-center tw-justify-center tw-overflow-hidden tw-bg-[linear-gradient(135deg,#0f5fd8_0%,#2563eb_48%,#0ea5e9_100%)]">
      <div className="tw-absolute tw-inset-0 tw-bg-[radial-gradient(circle_at_28%_18%,rgba(255,255,255,0.26),transparent_32%),radial-gradient(circle_at_74%_70%,rgba(14,165,233,0.42),transparent_34%)]" />
      <div className="tw-absolute tw-inset-0 tw-bg-[linear-gradient(90deg,rgba(255,255,255,0.08)_1px,transparent_1px),linear-gradient(0deg,rgba(255,255,255,0.08)_1px,transparent_1px)] tw-bg-[length:34px_34px]" />
      <div className={cn("tw-relative tw-flex tw-items-center tw-justify-center", compact ? "tw-h-[58px] tw-w-[58px]" : "tw-h-[76px] tw-w-[76px]")}>
        <span className="tw-absolute tw-inset-0 tw-animate-spin tw-rounded-full tw-border-[4px] tw-border-solid tw-border-white/30 tw-border-t-white" />
        <span className="tw-absolute tw-inset-[9px] tw-rounded-full tw-bg-white/15 tw-shadow-[inset_0_0_0_1px_rgba(255,255,255,0.22)]" />
        <span className={cn("tw-relative tw-inline-flex tw-items-center tw-justify-center tw-rounded-full tw-bg-white tw-text-vm-primary tw-shadow-[0_16px_34px_rgba(15,23,42,0.18)]", compact ? "tw-h-8 tw-w-8" : "tw-h-10 tw-w-10")}>
          <i className={cn(sceneIconClass(compact), "fas fa-video")} />
        </span>
      </div>
    </div>
  );
}

function sceneIconClass(compact?: boolean) {
  return compact ? "tw-text-[0.9rem]" : "tw-text-[1.08rem]";
}

const CameraCaptureBox = forwardRef<CameraCaptureBoxHandle, CameraCaptureBoxProps>(function CameraCaptureBox(
  { compact, label, onCaptureChange, restoredImageUrl, scene },
  ref,
) {
  const [capture, setCapture] = useState<CaptureResult | null>(null);
  const [isCapturing, setIsCapturing] = useState(false);
  const [stream, setStream] = useState<MediaStream | null>(null);
  const [cameraError, setCameraError] = useState("");
  const [restoredImageDismissed, setRestoredImageDismissed] = useState(false);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const isStartingCameraRef = useRef(false);
  const captureGenerationRef = useRef(0);

  useEffect(() => {
    setRestoredImageDismissed(false);
  }, [restoredImageUrl]);

  useEffect(() => {
    if (videoRef.current && stream) {
      videoRef.current.srcObject = stream;
    }
  }, [stream]);

  useEffect(() => {
    return () => {
      stream?.getTracks().forEach((track) => track.stop());
      if (capture?.url) URL.revokeObjectURL(capture.url);
    };
  }, [capture?.url, stream]);

  async function startCamera(force = false) {
    if (!force && restoredImageUrl && !restoredImageDismissed) return;
    if (stream || isCapturing || isStartingCameraRef.current) return;
    isStartingCameraRef.current = true;
    try {
      setCameraError("");
      const mediaStream = await navigator.mediaDevices.getUserMedia({
        video: {
          width: { ideal: 1280 },
          height: { ideal: 720 },
          facingMode: scene === "driver" ? "user" : "environment",
        },
      });
      setStream(mediaStream);
      setIsCapturing(true);
    } catch {
      setCameraError("Không thể mở camera");
      setIsCapturing(false);
    } finally {
      isStartingCameraRef.current = false;
    }
  }

  function stopCamera() {
    stream?.getTracks().forEach((track) => track.stop());
    setStream(null);
    setIsCapturing(false);
  }

  function clearCapture(restartCamera = true) {
    captureGenerationRef.current += 1;
    if (capture?.url) URL.revokeObjectURL(capture.url);
    setCapture(null);
    setRestoredImageDismissed(true);
    onCaptureChange?.(null);
    setCameraError("");
    if (restartCamera) void startCamera(true);
  }

  function uploadFile(file: File) {
    captureGenerationRef.current += 1;
    if (capture?.url) URL.revokeObjectURL(capture.url);
    const nextCapture = { file, url: URL.createObjectURL(file) };
    setCapture(nextCapture);
    onCaptureChange?.(nextCapture);
    stopCamera();
    setCameraError("");
  }

  useImperativeHandle(ref, () => ({
    captureFrame,
    clear: clearCapture,
    startCamera,
    stopCamera,
    uploadFile,
  }));

  async function captureFrame() {
    const video = videoRef.current;
    const canvas = canvasRef.current;
    const context = canvas?.getContext("2d");
    if (!video || !canvas || !context || !video.videoWidth || !video.videoHeight) return false;

    const captureGeneration = ++captureGenerationRef.current;
    canvas.width = video.videoWidth;
    canvas.height = video.videoHeight;
    context.drawImage(video, 0, 0);
    const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, "image/jpeg", 0.86));
    if (!blob || captureGeneration !== captureGenerationRef.current) return false;
    if (capture?.url) URL.revokeObjectURL(capture.url);
    const url = URL.createObjectURL(blob);
    const file = new File([blob], `${scene}_${Date.now()}.jpg`, { type: blob.type });
    const nextCapture = { file, url };
    setCapture(nextCapture);
    onCaptureChange?.(nextCapture);
    stopCamera();
    return true;
  }

  const visibleRestoredImageUrl = restoredImageDismissed ? "" : restoredImageUrl;
  const hasVisualCapture = capture || visibleRestoredImageUrl;
  const captureStatusLabel = isCapturing
    ? "Trực tiếp"
    : capture
      ? "Đã chụp"
      : visibleRestoredImageUrl
        ? "Đã lưu"
        : "Chưa chụp";

  return (
    <div className={cn("tw-relative tw-overflow-hidden tw-rounded-vm-md tw-border tw-border-solid tw-bg-slate-950", compact ? "tw-h-[180px]" : "tw-h-[286px]", hasVisualCapture ? "tw-border-vm-slate-100" : "tw-border-vm-slate-200")}>
      {isCapturing ? (
        <video ref={videoRef} autoPlay playsInline muted className="tw-h-full tw-w-full tw-bg-slate-900 tw-object-cover" />
      ) : capture ? (
        <img src={capture.url} alt={label} className="tw-h-full tw-w-full tw-object-contain tw-object-center" />
      ) : visibleRestoredImageUrl ? (
        <img src={visibleRestoredImageUrl} alt={label} className="tw-h-full tw-w-full tw-object-contain tw-object-center" />
      ) : (
        <CameraLoadingScene compact={compact} />
      )}

      <canvas ref={canvasRef} className="tw-hidden" />

      {scene === "lane" ? (
        <>
          <span className="tw-absolute tw-left-3 tw-top-3 tw-inline-flex tw-items-center tw-gap-1.5 tw-rounded-vm-sm tw-border tw-border-solid tw-border-white/40 tw-bg-slate-900/70 tw-px-2 tw-py-1 tw-text-[0.72rem] tw-font-black tw-text-white">
            <span className="tw-h-2 tw-w-2 tw-rounded-full tw-bg-emerald-400" />
            LIVE
          </span>
          <button className="tw-absolute tw-right-3 tw-top-3 tw-inline-flex tw-h-9 tw-w-9 tw-items-center tw-justify-center tw-rounded-vm-sm tw-border tw-border-solid tw-border-white/40 tw-bg-slate-900/50 tw-text-white" type="button" aria-label="Phóng to camera">
            <i className="fas fa-expand" />
          </button>
        </>
      ) : null}

      {compact ? (
        <span className="tw-absolute tw-left-2 tw-top-2 tw-rounded-full tw-bg-emerald-50 tw-px-2 tw-py-1 tw-text-[0.68rem] tw-font-extrabold tw-text-emerald-700">
          {captureStatusLabel}
        </span>
      ) : null}

      {cameraError ? (
        <span className="tw-absolute tw-bottom-3 tw-left-3 tw-right-3 tw-rounded-vm-sm tw-bg-red-50 tw-px-3 tw-py-2 tw-text-center tw-text-[0.76rem] tw-font-bold tw-text-red-600">
          {cameraError}
        </span>
      ) : null}

    </div>
  );
});

function CameraAction({ icon, label, onClick }: { icon: string; label: string; onClick?: () => void }) {
  return (
    <button
      type="button"
      className="tw-flex tw-h-9 tw-items-center tw-justify-center tw-gap-2.5 tw-border-0 tw-border-r tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-text-[0.82rem] tw-font-bold tw-text-vm-slate-700 tw-transition last:tw-border-r-0 hover:tw-bg-brand-50 hover:tw-text-vm-primary"
      onClick={onClick}
    >
      <i className={cn(icon, "tw-text-vm-primary")} />
      {label}
    </button>
  );
}

function loadImage(url: string) {
  return new Promise<HTMLImageElement>((resolve, reject) => {
    const image = new Image();
    image.onload = () => resolve(image);
    image.onerror = reject;
    image.src = url;
  });
}

async function normalizeLaneImageFile(file: File) {
  if (!file.type.startsWith("image/")) return file;

  const objectUrl = URL.createObjectURL(file);
  try {
    const image = await loadImage(objectUrl);
    const maxEdge = Math.max(image.naturalWidth, image.naturalHeight);
    const scale = maxEdge > LANE_IMAGE_MAX_EDGE ? LANE_IMAGE_MAX_EDGE / maxEdge : 1;
    const width = Math.max(1, Math.round(image.naturalWidth * scale));
    const height = Math.max(1, Math.round(image.naturalHeight * scale));
    const canvas = document.createElement("canvas");
    const context = canvas.getContext("2d");
    if (!context) return file;

    canvas.width = width;
    canvas.height = height;
    context.drawImage(image, 0, 0, width, height);

    const blob = await new Promise<Blob | null>((resolve) => {
      canvas.toBlob(resolve, "image/jpeg", LANE_IMAGE_JPEG_QUALITY);
    });
    if (!blob) return file;

    return new File([blob], `lane_${Date.now()}.jpg`, { type: "image/jpeg" });
  } catch {
    return file;
  } finally {
    URL.revokeObjectURL(objectUrl);
  }
}

type ParkingCameraPanelProps = {
  autoCaptureKey?: number;
  autoStartLaneCamera?: boolean;
  canCaptureMedia?: boolean;
  cameraLabel?: string;
  cameraStatus?: CameraStatus;
  licensePlateImageError?: string;
  mode: "check-in" | "check-out";
  ocrMessage?: string;
  ocrStatus?: OcrStatus;
  personImageError?: string;
  vehicleImageError?: string;
  resetKey?: number;
  restoredLicensePlateImageUrl?: string;
  restoredPersonImageUrl?: string;
  restoredVehicleImageUrl?: string;
  onAutoCaptureFailed?: (missingScenes: CaptureScene[]) => void;
  onLicensePlateImageChange: (file: File | null) => void;
  onPersonImageChange: (file: File | null) => void;
  onVehicleImageChange: (file: File | null) => void;
  onRequireCardBeforeCapture?: () => void;
};

function getCameraBadgeTone(status?: CameraStatus) {
  if (status === "ACTIVE") return "tw-border-emerald-200 tw-bg-emerald-50 tw-text-emerald-700";
  if (status === "MAINTENANCE") return "tw-border-amber-200 tw-bg-amber-50 tw-text-amber-700";
  if (status === "OFFLINE") return "tw-border-red-200 tw-bg-red-50 tw-text-red-600";
  return "tw-border-vm-slate-200 tw-bg-vm-slate-25 tw-text-vm-slate-500";
}

function getCameraBadgeDot(status?: CameraStatus) {
  if (status === "ACTIVE") return "tw-bg-emerald-500";
  if (status === "MAINTENANCE") return "tw-bg-amber-500";
  if (status === "OFFLINE") return "tw-bg-red-500";
  return "tw-bg-vm-slate-400";
}

function CaptureFieldError({ message }: { message?: string }) {
  if (!message) return null;

  return (
    <div className="tw-mt-2 tw-flex tw-items-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-red-200 tw-bg-red-50 tw-px-3 tw-py-2 tw-text-[0.78rem] tw-font-bold tw-leading-snug tw-text-red-600">
      <i className="fas fa-exclamation-circle tw-text-[0.76rem]" />
      <span>{message}</span>
    </div>
  );
}

function OcrCameraStatus({ message, status }: { message?: string; status: OcrStatus }) {
  if (status === "idle" || !message) return null;

  const toneClassName =
    status === "success"
      ? "tw-border-emerald-100 tw-bg-emerald-50 tw-text-emerald-700"
      : status === "recognizing"
        ? "tw-border-brand-100 tw-bg-brand-50 tw-text-vm-primary"
        : status === "review"
          ? "tw-border-amber-100 tw-bg-amber-50 tw-text-amber-700"
          : "tw-border-red-100 tw-bg-red-50 tw-text-red-600";
  const icon =
    status === "success"
      ? "fas fa-check-circle"
      : status === "recognizing"
        ? "fas fa-spinner fa-spin"
        : status === "review"
          ? "fas fa-exclamation-triangle"
          : "fas fa-info-circle";

  return (
    <div className={cn("tw-mx-3 tw-mt-2 tw-flex tw-min-h-9 tw-items-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-px-3 tw-py-2 tw-text-[0.78rem] tw-font-extrabold", toneClassName)}>
      <i className={cn(icon, "tw-w-4 tw-text-center")} />
      <span className="tw-min-w-0 tw-flex-1">{message}</span>
    </div>
  );
}

export function ParkingCameraPanel({
  autoCaptureKey = 0,
  autoStartLaneCamera = false,
  canCaptureMedia = true,
  cameraLabel = "Chưa chọn camera",
  cameraStatus,
  licensePlateImageError,
  mode,
  ocrMessage,
  ocrStatus = "idle",
  personImageError,
  vehicleImageError,
  resetKey = 0,
  restoredLicensePlateImageUrl,
  restoredPersonImageUrl,
  restoredVehicleImageUrl,
  onAutoCaptureFailed,
  onLicensePlateImageChange,
  onPersonImageChange,
  onVehicleImageChange,
  onRequireCardBeforeCapture,
}: ParkingCameraPanelProps) {
  const laneCameraRef = useRef<CameraCaptureBoxHandle | null>(null);
  const vehicleCameraRef = useRef<CameraCaptureBoxHandle | null>(null);
  const driverCameraRef = useRef<CameraCaptureBoxHandle | null>(null);
  const laneUploadRef = useRef<HTMLInputElement | null>(null);
  const vehicleUploadRef = useRef<HTMLInputElement | null>(null);
  const uploadGenerationRef = useRef(0);

  useEffect(() => {
    if (!autoStartLaneCamera) return;
    void laneCameraRef.current?.startCamera();
    void vehicleCameraRef.current?.startCamera();
    void driverCameraRef.current?.startCamera();
  }, [autoStartLaneCamera]);

  useEffect(() => {
    uploadGenerationRef.current += 1;
    if (resetKey) {
      laneCameraRef.current?.clear(true);
      vehicleCameraRef.current?.clear(true);
      driverCameraRef.current?.clear(true);
    }
    return () => { uploadGenerationRef.current += 1; };
  }, [resetKey]);

  useEffect(() => {
    if (!autoCaptureKey || !canCaptureMedia) return undefined;

    let cancelled = false;
    let attempt = 0;
    let timeoutId: number | undefined;
    const pendingScenes = new Set<CaptureScene>(["lane", "vehicle", "driver"]);
    const cameras = [
      { scene: "lane", camera: laneCameraRef },
      { scene: "vehicle", camera: vehicleCameraRef },
      { scene: "driver", camera: driverCameraRef },
    ] as const;

    const tryCapture = async () => {
      if (cancelled) return;
      const results = await Promise.all(cameras.filter(({ scene }) => pendingScenes.has(scene))
        .map(async ({ scene, camera }) => ({ scene, captured: await camera.current?.captureFrame() ?? false })));
      if (cancelled) return;
      results.forEach(({ scene, captured }) => { if (captured) pendingScenes.delete(scene); });
      if (pendingScenes.size === 0) return;
      if (attempt >= 8) {
        onAutoCaptureFailed?.([...pendingScenes]);
        return;
      }
      attempt += 1;
      void Promise.all(cameras.filter(({ scene }) => pendingScenes.has(scene))
        .map(({ camera }) => camera.current?.startCamera()));
      timeoutId = window.setTimeout(() => void tryCapture(), 250);
    };

    void Promise.all(cameras.map(({ camera }) => camera.current?.startCamera())).then(() => {
      if (cancelled) return;
      timeoutId = window.setTimeout(() => void tryCapture(), 300);
    });

    return () => {
      cancelled = true;
      if (timeoutId) window.clearTimeout(timeoutId);
    };
  }, [autoCaptureKey, canCaptureMedia, onAutoCaptureFailed]);

  function handleReloadLaneCamera() {
    laneCameraRef.current?.clear();
  }

  function ensureCanCaptureMedia() {
    if (canCaptureMedia) return true;
    onRequireCardBeforeCapture?.();
    return false;
  }

  function handleCaptureLanePhoto() {
    if (!ensureCanCaptureMedia()) return;

    vehicleCameraRef.current?.stopCamera();
    let attempt = 0;
    const tryCapture = async () => {
      const captured = await laneCameraRef.current?.captureFrame() ?? false;
      if (captured) return;
      if (attempt >= 8) {
        onAutoCaptureFailed?.(["lane"]);
        return;
      }
      attempt += 1;
      window.setTimeout(() => void tryCapture(), 250);
    };

    void laneCameraRef.current?.startCamera().finally(() => {
      window.setTimeout(() => void tryCapture(), 120);
    });
  }

  function handleCaptureDriverPhoto() {
    if (!ensureCanCaptureMedia()) return;

    let attempt = 0;
    const tryCapture = async () => {
      const captured = await driverCameraRef.current?.captureFrame() ?? false;
      if (captured || attempt >= 8) return;
      attempt += 1;
      window.setTimeout(() => void tryCapture(), 250);
    };

    void driverCameraRef.current?.startCamera().finally(() => {
      window.setTimeout(() => void tryCapture(), 120);
    });
  }

  function handleCaptureVehiclePhoto() {
    if (!ensureCanCaptureMedia()) return;

    laneCameraRef.current?.stopCamera();
    let attempt = 0;
    const tryCapture = async () => {
      const captured = await vehicleCameraRef.current?.captureFrame() ?? false;
      if (captured || attempt >= 8) return;
      attempt += 1;
      window.setTimeout(() => void tryCapture(), 250);
    };

    void vehicleCameraRef.current?.startCamera().finally(() => {
      window.setTimeout(() => void tryCapture(), 120);
    });
  }

  function handleReloadVehicleCamera() {
    if (!ensureCanCaptureMedia()) return;
    laneCameraRef.current?.stopCamera();
    vehicleCameraRef.current?.clear();
  }

  function handleReloadDriverCamera() {
    if (!ensureCanCaptureMedia()) return;
    driverCameraRef.current?.clear();
  }

  async function handleLaneFile(file: File) {
    if (!ensureCanCaptureMedia()) return;

    const generation = uploadGenerationRef.current;
    const normalizedFile = await normalizeLaneImageFile(file);
    if (generation !== uploadGenerationRef.current) return;
    if (laneCameraRef.current) {
      laneCameraRef.current.uploadFile(normalizedFile);
      return;
    }
    onLicensePlateImageChange(normalizedFile);
  }

  function handleUploadChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    if (!file) return;
    void handleLaneFile(file);
    event.target.value = "";
  }

  async function handleVehicleUploadChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    if (!file || !ensureCanCaptureMedia()) return;
    event.target.value = "";
    const generation = uploadGenerationRef.current;
    const normalizedFile = await normalizeLaneImageFile(file);
    if (generation !== uploadGenerationRef.current) return;
    vehicleCameraRef.current?.uploadFile(normalizedFile);
  }

  function handleDrop(event: DragEvent<HTMLDivElement>) {
    event.preventDefault();
    const file = Array.from(event.dataTransfer.files).find((item) => item.type.startsWith("image/"));
    if (file) void handleLaneFile(file);
  }

  return (
    <Card className="tw-flex tw-min-h-0 tw-flex-col tw-overflow-hidden">
      <CardHeader className="tw-flex tw-min-h-[50px] tw-items-center tw-justify-between tw-px-4 tw-py-0">
        <h2 className="tw-m-0 tw-text-[1rem] tw-font-extrabold tw-text-slate-900">Camera làn xe</h2>
        <span
          className={cn(
            "tw-inline-flex tw-max-w-[220px] tw-items-center tw-gap-2 tw-rounded-full tw-border tw-border-solid tw-px-2.5 tw-py-1 tw-text-[0.72rem] tw-font-extrabold",
            getCameraBadgeTone(cameraStatus),
          )}
          title={cameraLabel}
        >
          <span className={cn("tw-h-2 tw-w-2 tw-flex-shrink-0 tw-rounded-full", getCameraBadgeDot(cameraStatus))} />
          <span className="tw-min-w-0 tw-truncate">{cameraLabel}</span>
        </span>
      </CardHeader>

      <CardContent className="tw-flex tw-min-h-0 tw-flex-1 tw-flex-col tw-p-0">
        <div
          className="tw-p-3 tw-pb-0"
          onDragOver={(event) => event.preventDefault()}
          onDrop={handleDrop}
        >
          <CameraCaptureBox
            ref={laneCameraRef}
            label="Ảnh biển số"
            restoredImageUrl={restoredLicensePlateImageUrl}
            scene="lane"
            onCaptureChange={(capture) => onLicensePlateImageChange(capture?.file ?? null)}
          />
          <CaptureFieldError message={licensePlateImageError} />
        </div>
        <div className="tw-mt-2 tw-grid tw-grid-cols-3 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-px-3 tw-py-0">
          <CameraAction icon="fas fa-sync-alt" label="Load lại" onClick={handleReloadLaneCamera} />
          <CameraAction icon="fas fa-camera" label="Chụp ảnh" onClick={handleCaptureLanePhoto} />
          <CameraAction icon="fas fa-cloud-upload-alt" label="Tải ảnh lên" onClick={() => laneUploadRef.current?.click()} />
        </div>
        <input
          ref={laneUploadRef}
          className="tw-hidden"
          type="file"
          accept="image/*"
          onClick={(event) => {
            if (!ensureCanCaptureMedia()) event.preventDefault();
          }}
          onChange={handleUploadChange}
        />
        <OcrCameraStatus message={ocrMessage} status={ocrStatus} />

        <div
          className={cn(
            "tw-grid tw-min-h-0",
            mode === "check-in"
              ? "tw-grid-cols-2 tw-gap-3 tw-p-3 max-[720px]:tw-grid-cols-1"
              : "tw-grid-cols-1",
          )}
        >
        <div className={cn("tw-min-h-0", mode === "check-in" ? "tw-p-0" : "tw-p-3 tw-pb-0")}>
          <div className="tw-mb-2 tw-flex tw-flex-wrap tw-items-center tw-gap-2">
            <h3 className="tw-m-0 tw-text-[0.92rem] tw-font-extrabold tw-text-slate-900">Ảnh xe / phương tiện</h3>
            <span className="tw-inline-flex tw-items-center tw-gap-1.5 tw-rounded-full tw-bg-emerald-50 tw-px-2.5 tw-py-1 tw-text-[0.7rem] tw-font-extrabold tw-text-emerald-700">
              <span className="tw-h-1.5 tw-w-1.5 tw-rounded-full tw-bg-emerald-500" />
              Ảnh bắt buộc
            </span>
          </div>
          <div
            className={cn(
              "tw-grid tw-gap-3",
              mode === "check-in"
                ? "tw-grid-cols-1"
                : "tw-grid-cols-[minmax(0,1fr)_132px] max-[1280px]:tw-grid-cols-1",
            )}
          >
            <CameraCaptureBox
              ref={vehicleCameraRef}
              compact
              label="Ảnh xe / phương tiện"
              restoredImageUrl={restoredVehicleImageUrl}
              scene="vehicle"
              onCaptureChange={(capture) => onVehicleImageChange(capture?.file ?? null)}
            />
            <div
              className={cn(
                "tw-gap-2",
                mode === "check-in"
                  ? "tw-grid tw-grid-cols-3"
                  : "tw-flex tw-min-h-[180px] tw-flex-col tw-justify-center",
              )}
            >
              <button
                type="button"
                className={cn("tw-flex tw-items-center tw-justify-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-dashed tw-border-vm-slate-200 tw-bg-white tw-text-[0.8rem] tw-font-bold tw-text-vm-slate-700", mode === "check-in" ? "tw-h-11" : "tw-h-[52px]")}
                onClick={handleReloadVehicleCamera}
              >
                <i className="fas fa-sync-alt" /> Chụp lại
              </button>
              <button
                type="button"
                className={cn("tw-flex tw-items-center tw-justify-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-brand-100 tw-bg-brand-50 tw-text-[0.8rem] tw-font-extrabold tw-text-vm-primary", mode === "check-in" ? "tw-h-11" : "tw-h-[52px]")}
                onClick={handleCaptureVehiclePhoto}
              >
                <i className="fas fa-camera" /> Chụp ảnh
              </button>
              <button
                type="button"
                className={cn("tw-flex tw-items-center tw-justify-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-200 tw-bg-white tw-text-[0.8rem] tw-font-bold tw-text-vm-slate-700", mode === "check-in" ? "tw-h-11" : "tw-h-[52px]")}
                onClick={() => vehicleUploadRef.current?.click()}
              >
                <i className="fas fa-cloud-upload-alt" /> Tải ảnh
              </button>
              <input
                ref={vehicleUploadRef}
                className="tw-hidden"
                type="file"
                accept="image/*"
                onChange={handleVehicleUploadChange}
              />
            </div>
          </div>
          <CaptureFieldError message={vehicleImageError} />
        </div>

        <div className={cn("tw-min-h-0", mode === "check-in" ? "tw-p-0" : "tw-p-3")}>
          <div className="tw-mb-2 tw-flex tw-flex-wrap tw-items-center tw-gap-2">
            <h3 className="tw-m-0 tw-text-[0.92rem] tw-font-extrabold tw-text-slate-900">Ảnh người / tài xế</h3>
            <span className="tw-inline-flex tw-items-center tw-gap-1.5 tw-rounded-full tw-bg-emerald-50 tw-px-2.5 tw-py-1 tw-text-[0.7rem] tw-font-extrabold tw-text-emerald-700">
              <span className="tw-h-1.5 tw-w-1.5 tw-rounded-full tw-bg-emerald-500" />
              Ảnh bắt buộc
            </span>
          </div>
          <div
            className={cn(
              "tw-grid tw-gap-3",
              mode === "check-in"
                ? "tw-grid-cols-1"
                : "tw-grid-cols-[minmax(0,1fr)_132px] max-[1280px]:tw-grid-cols-1",
            )}
          >
            <CameraCaptureBox
              ref={driverCameraRef}
              compact
              label="Ảnh người / tài xế"
              restoredImageUrl={restoredPersonImageUrl}
              scene="driver"
              onCaptureChange={(capture) => onPersonImageChange(capture?.file ?? null)}
            />
            <div
              className={cn(
                "tw-gap-2",
                mode === "check-in"
                  ? "tw-grid tw-grid-cols-2"
                  : "tw-flex tw-min-h-[180px] tw-flex-col tw-justify-center",
              )}
            >
              <button
                type="button"
                className={cn("tw-flex tw-items-center tw-justify-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-dashed tw-border-vm-slate-200 tw-bg-white tw-text-[0.8rem] tw-font-bold tw-text-vm-slate-700 tw-transition hover:tw-border-brand-200 hover:tw-bg-brand-50 hover:tw-text-vm-primary", mode === "check-in" ? "tw-h-11" : "tw-h-[62px]")}
                onClick={handleReloadDriverCamera}
              >
                <span className="tw-inline-flex tw-h-8 tw-w-8 tw-items-center tw-justify-center tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-200 tw-text-[0.95rem]">
                  <i className="fas fa-sync-alt" />
                </span>
                Chụp lại
              </button>
              <button
                type="button"
                className={cn("tw-flex tw-items-center tw-justify-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-brand-100 tw-bg-brand-50 tw-text-[0.8rem] tw-font-extrabold tw-text-vm-primary tw-transition hover:tw-border-brand-200 hover:tw-bg-brand-100", mode === "check-in" ? "tw-h-11" : "tw-h-[62px]")}
                onClick={handleCaptureDriverPhoto}
              >
                <span className="tw-inline-flex tw-h-8 tw-w-8 tw-items-center tw-justify-center tw-rounded-vm-md tw-border tw-border-solid tw-border-brand-200 tw-bg-white tw-text-[0.95rem]">
                  <i className="fas fa-camera" />
                </span>
                Chụp ảnh
              </button>
            </div>
          </div>
          <CaptureFieldError message={personImageError} />
        </div>
        </div>
      </CardContent>
    </Card>
  );
}
