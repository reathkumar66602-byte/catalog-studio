/**
 * Fast client-side image downscaling and JPEG compression for camera captures and uploads.
 * Shrinks 5–10 MB phone photos down to ~200–450 KB sharp 1440px JPEGs in <100 ms so
 * mobile uploads and AI generation start much faster without losing garment detail.
 */
export async function optimizeUploadImage(
  file: File,
  options: { maxEdge?: number; quality?: number; minBytesToCompress?: number } = {},
): Promise<File> {
  const maxEdge = options.maxEdge ?? 1440;
  const quality = options.quality ?? 0.86;
  const minBytes = options.minBytesToCompress ?? 350 * 1024;

  if (!file.type.startsWith("image/") || file.type === "image/gif" || file.type === "image/svg+xml") {
    return file;
  }
  if (file.size <= minBytes && (file.type === "image/jpeg" || file.type === "image/webp")) {
    return file;
  }
  if (typeof document === "undefined") {
    return file;
  }

  try {
    const source = await decodeImage(file);
    if (!source) return file;
    try {
      const { width, height } = source;
      const longest = Math.max(width, height);
      if (longest <= maxEdge && file.size <= minBytes) {
        return file;
      }
      const scale = longest > maxEdge ? maxEdge / longest : 1;
      const targetW = Math.max(1, Math.round(width * scale));
      const targetH = Math.max(1, Math.round(height * scale));

      const canvas = document.createElement("canvas");
      canvas.width = targetW;
      canvas.height = targetH;
      const ctx = canvas.getContext("2d");
      if (!ctx) return file;

      ctx.fillStyle = "#ffffff";
      ctx.fillRect(0, 0, targetW, targetH);
      ctx.drawImage(source.drawable, 0, 0, targetW, targetH);

      const blob = await new Promise<Blob | null>((resolve) => {
        canvas.toBlob((out) => resolve(out), "image/jpeg", quality);
      });
      if (!blob || (blob.size >= file.size && longest <= maxEdge)) {
        return file;
      }
      const baseName = file.name.replace(/\.[^.]+$/, "") || `photo-${Date.now()}`;
      return new File([blob], `${baseName}.jpg`, {
        type: "image/jpeg",
        lastModified: Date.now(),
      });
    } finally {
      source.cleanup();
    }
  } catch {
    return file;
  }
}

type DecodedImage = {
  drawable: CanvasImageSource;
  width: number;
  height: number;
  cleanup: () => void;
};

async function decodeImage(file: File): Promise<DecodedImage | null> {
  if (typeof createImageBitmap === "function") {
    try {
      const bitmap = await createImageBitmap(file);
      return {
        drawable: bitmap,
        width: bitmap.width,
        height: bitmap.height,
        cleanup: () => bitmap.close(),
      };
    } catch {
      // Fall back to HTMLImageElement
    }
  }

  return new Promise((resolve) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      resolve({
        drawable: img,
        width: img.naturalWidth || img.width,
        height: img.naturalHeight || img.height,
        cleanup: () => URL.revokeObjectURL(url),
      });
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      resolve(null);
    };
    img.src = url;
  });
}

/** True on phones/tablets where the native hardware camera opens faster than WebRTC. */
export function preferNativeCamera(): boolean {
  if (typeof window === "undefined") return false;
  const coarse = window.matchMedia?.("(pointer: coarse)")?.matches ?? false;
  const mobileUa = /Android|iPhone|iPad|iPod/i.test(navigator.userAgent || "");
  return coarse && mobileUa;
}
