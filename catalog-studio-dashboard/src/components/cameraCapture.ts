export type CameraStartError = "insecure" | "unsupported" | "denied";

export class CameraCaptureError extends Error {
  readonly code: CameraStartError;

  constructor(code: CameraStartError, message?: string) {
    super(message ?? code);
    this.name = "CameraCaptureError";
    this.code = code;
  }
}

const CAMERA_CONSTRAINTS: MediaStreamConstraints = {
  audio: false,
  video: {
    facingMode: { ideal: "environment" },
    width: { ideal: 1920 },
    height: { ideal: 1080 },
  },
};

/** True when the app is running as an installed PWA (Add to Home Screen / installed app). */
export function isStandalonePwa() {
  if (typeof window === "undefined") return false;
  const media = window.matchMedia?.("(display-mode: standalone)")?.matches;
  const iosStandalone =
    "standalone" in navigator && Boolean((navigator as Navigator & { standalone?: boolean }).standalone);
  return Boolean(media || iosStandalone);
}

/**
 * Start getUserMedia during a click/tap handler so the browser can show the
 * camera permission prompt. Calling this from useEffect loses user activation
 * (especially in installed PWAs) and the prompt never appears.
 */
export function beginCameraStream(): Promise<MediaStream> {
  if (typeof window !== "undefined" && !window.isSecureContext) {
    return Promise.reject(new CameraCaptureError("insecure"));
  }
  if (!navigator.mediaDevices?.getUserMedia) {
    return Promise.reject(new CameraCaptureError("unsupported"));
  }
  return navigator.mediaDevices.getUserMedia(CAMERA_CONSTRAINTS).catch((err: unknown) => {
    const name = err && typeof err === "object" && "name" in err ? String((err as { name: string }).name) : "";
    if (name === "NotFoundError" || name === "DevicesNotFoundError") {
      throw new CameraCaptureError("unsupported");
    }
    if (name === "NotReadableError" || name === "TrackStartError") {
      throw new CameraCaptureError("denied");
    }
    throw new CameraCaptureError("denied");
  });
}

export function cameraErrorFromUnknown(err: unknown): CameraStartError {
  return err instanceof CameraCaptureError ? err.code : "denied";
}
