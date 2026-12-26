import { useEffect, useRef, useState } from "react";
import { Camera, X } from "lucide-react";
import { useI18n } from "../i18n/LanguageProvider";
import { isStandalonePwa, type CameraStartError } from "./cameraCapture";

export { beginCameraStream, cameraErrorFromUnknown, isStandalonePwa } from "./cameraCapture";
export type { CameraStartError } from "./cameraCapture";

type Props = {
  open: boolean;
  /** Live stream from beginCameraStream() started in the Use camera click handler. */
  stream: MediaStream | null;
  /** Set when beginCameraStream() failed after the click. */
  startError: CameraStartError | null;
  remainingSlots: number;
  onClose: () => void;
  onCapture: (file: File) => void;
  /** Re-request camera from a button inside the modal (has user gesture). */
  onRetryLive?: () => void;
};

function errorMessageKey(code: CameraStartError) {
  if (code === "insecure") return "analyze.cameraInsecure" as const;
  if (code === "unsupported") return "analyze.cameraUnsupported" as const;
  return "analyze.cameraDenied" as const;
}

export function CameraCaptureModal({
  open,
  stream,
  startError,
  remainingSlots,
  onClose,
  onCapture,
  onRetryLive,
}: Props) {
  const { t } = useI18n();
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const nativeInputRef = useRef<HTMLInputElement | null>(null);
  const [ready, setReady] = useState(false);
  const [capturing, setCapturing] = useState(false);
  const [playError, setPlayError] = useState("");
  const [pwaMode] = useState(isStandalonePwa);

  useEffect(() => {
    if (!open) {
      setReady(false);
      setPlayError("");
      return;
    }

    const video = videoRef.current;
    if (!stream || !video) {
      setReady(false);
      return;
    }

    let cancelled = false;
    setPlayError("");
    setReady(false);
    video.srcObject = stream;
    video.setAttribute("playsinline", "true");
    video.setAttribute("webkit-playsinline", "true");

    void video
      .play()
      .then(() => {
        if (!cancelled) setReady(true);
      })
      .catch(() => {
        if (!cancelled) {
          setPlayError(t("analyze.cameraDenied"));
          setReady(false);
        }
      });

    return () => {
      cancelled = true;
      video.srcObject = null;
    };
  }, [open, stream, t]);

  const error = startError ? t(errorMessageKey(startError)) : playError;

  function stopAndClose() {
    onClose();
  }

  async function capture() {
    const video = videoRef.current;
    if (!video || !ready || remainingSlots <= 0 || capturing) return;

    const width = video.videoWidth || 1280;
    const height = video.videoHeight || 720;
    if (width < 2 || height < 2) {
      setPlayError(t("analyze.cameraDenied"));
      return;
    }

    setCapturing(true);
    try {
      const canvas = document.createElement("canvas");
      canvas.width = width;
      canvas.height = height;
      const ctx = canvas.getContext("2d");
      if (!ctx) {
        setPlayError(t("analyze.cameraUnsupported"));
        return;
      }
      ctx.drawImage(video, 0, 0, width, height);
      const blob = await new Promise<Blob | null>((resolve) => {
        canvas.toBlob((result) => resolve(result), "image/jpeg", 0.85);
      });
      if (!blob) {
        setPlayError(t("analyze.cameraUnsupported"));
        return;
      }
      const file = new File([blob], `camera-${Date.now()}.jpg`, { type: "image/jpeg" });
      onCapture(file);
      // Auto-close right after capture so the user sees their thumbnail immediately
      // and can tap "Use camera" again whenever they want another photo.
      stopAndClose();
    } finally {
      setCapturing(false);
    }
  }

  function onNativeCameraFiles(list: FileList | null) {
    if (!list || list.length === 0) return;
    const images = Array.from(list).filter((file) => file.type.startsWith("image/"));
    for (const file of images.slice(0, Math.max(0, remainingSlots))) {
      onCapture(file);
    }
    if (images.length > 0) {
      stopAndClose();
    }
  }

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-slate-950/55 p-0 sm:items-center sm:p-4"
      role="dialog"
      aria-modal="true"
      aria-label={t("analyze.useCamera")}
    >
      <div className="flex max-h-[100dvh] w-full max-w-lg flex-col overflow-hidden rounded-t-3xl bg-white shadow-xl sm:max-h-[90vh] sm:rounded-3xl dark:bg-slate-900">
        <div className="flex items-center justify-between border-b border-slate-200 px-4 py-3 dark:border-slate-700">
          <div className="flex items-center gap-2 font-medium text-slate-900 dark:text-slate-100">
            <Camera size={18} className="text-teal-700" />
            {t("analyze.useCamera")}
          </div>
          <button type="button" className="rounded-full p-1.5 text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800" onClick={stopAndClose} aria-label={t("common.close")}>
            <X size={18} />
          </button>
        </div>

        <div className="space-y-3 overflow-y-auto p-4 pb-[max(1rem,env(safe-area-inset-bottom))]">
          <div className="relative aspect-[3/4] overflow-hidden rounded-2xl bg-slate-950 sm:aspect-[4/3]">
            <video
              ref={videoRef}
              playsInline
              muted
              autoPlay
              className="h-full w-full object-cover"
            />
            {!ready && !error && (
              <div className="absolute inset-0 flex items-center justify-center px-4 text-center text-sm text-white/80">
                {t("analyze.cameraStarting")}
              </div>
            )}
          </div>

          {error ? (
            <p className="text-sm text-red-600">{error}</p>
          ) : (
            <p className="text-sm text-slate-500">{t("analyze.cameraHint")}</p>
          )}

          <p className="rounded-xl bg-teal-50 px-3 py-2 text-xs leading-5 text-teal-900 dark:bg-teal-950/40 dark:text-teal-200">
            {pwaMode ? t("analyze.cameraPwaHint") : t("analyze.cameraMobileHint")}
          </p>

          <div className="flex flex-col gap-2 sm:flex-row sm:flex-wrap sm:items-center sm:justify-end">
            <button
              type="button"
              onClick={() => nativeInputRef.current?.click()}
              className="order-3 inline-flex items-center justify-center gap-2 rounded-xl border border-teal-700 px-4 py-2.5 text-sm font-medium text-teal-800 sm:order-1 dark:text-teal-300"
            >
              {t("analyze.openPhoneCamera")}
            </button>
            {error && onRetryLive ? (
              <button
                type="button"
                onClick={onRetryLive}
                disabled={remainingSlots <= 0}
                className="order-2 rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-medium text-slate-700 sm:order-2 dark:border-slate-600 dark:text-slate-200 disabled:opacity-60"
              >
                {t("analyze.useCamera")}
              </button>
            ) : (
              <button
                type="button"
                onClick={stopAndClose}
                className="order-2 rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-medium text-slate-700 sm:order-2 dark:border-slate-600 dark:text-slate-200"
              >
                {t("common.close")}
              </button>
            )}
            <button
              type="button"
              onClick={() => void capture()}
              disabled={!ready || capturing || remainingSlots <= 0 || Boolean(error)}
              className="order-1 inline-flex items-center justify-center gap-2 rounded-xl bg-teal-700 px-4 py-3 text-sm font-semibold text-white disabled:opacity-60 sm:order-3 sm:py-2.5"
            >
              <Camera size={16} />
              {capturing ? t("analyze.capturing") : t("analyze.capturePhoto")}
            </button>
          </div>

          <input
            ref={nativeInputRef}
            type="file"
            accept="image/*"
            capture="environment"
            className="hidden"
            onChange={(e) => {
              onNativeCameraFiles(e.target.files);
              e.target.value = "";
            }}
          />
        </div>
      </div>
    </div>
  );
}
