import { useCallback, useState } from "react";
import { beginCameraStream, cameraErrorFromUnknown, type CameraStartError } from "./cameraCapture";

/** Opens live camera from a click/tap so the browser can show the permission prompt. */
export function useCameraCapture() {
  const [open, setOpen] = useState(false);
  const [stream, setStream] = useState<MediaStream | null>(null);
  const [startError, setStartError] = useState<CameraStartError | null>(null);

  const stopStream = useCallback((media: MediaStream | null) => {
    media?.getTracks().forEach((track) => track.stop());
  }, []);

  const close = useCallback(() => {
    setOpen(false);
    setStartError(null);
    setStream((current) => {
      stopStream(current);
      return null;
    });
  }, [stopStream]);

  const openCamera = useCallback(async () => {
    // Start getUserMedia first (same tap) so installed PWAs can show the permission prompt.
    const request = beginCameraStream();
    setStartError(null);
    setOpen(true);
    setStream((current) => {
      stopStream(current);
      return null;
    });

    try {
      const media = await request;
      setStream(media);
    } catch (err) {
      setStartError(cameraErrorFromUnknown(err));
    }
  }, [stopStream]);

  const retryLive = useCallback(() => {
    void openCamera();
  }, [openCamera]);

  return {
    open,
    stream,
    startError,
    openCamera,
    close,
    retryLive,
  };
}
