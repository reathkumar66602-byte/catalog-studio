import { api, apiErrorMessage } from "../../../api/client";
import type { CropLabelOptions } from "./cropLabels";

function decodeErrorPayload(data: unknown): string | null {
  if (!data) return null;
  if (typeof data === "string") {
    try {
      const parsed = JSON.parse(data) as { message?: string };
      return parsed.message || data;
    } catch {
      return data;
    }
  }
  if (data instanceof ArrayBuffer) {
    const text = new TextDecoder().decode(data);
    try {
      const parsed = JSON.parse(text) as { message?: string };
      return parsed.message || text;
    } catch {
      return text || null;
    }
  }
  if (typeof data === "object" && data && "message" in data) {
    const message = (data as { message?: unknown }).message;
    return typeof message === "string" ? message : null;
  }
  return null;
}

function cropOnPublicPage() {
  return typeof window !== "undefined" && !window.location.pathname.startsWith("/tools/");
}

/** Crop through the labels PDF API so UI output matches the shared crop engine. */
export async function cropShippingLabelsViaApi(
  file: File,
  options: CropLabelOptions,
): Promise<Uint8Array> {
  const form = new FormData();
  form.append("file", file);
  form.append("marketplace", options.marketplace);
  form.append("printer", options.printer);
  if (options.reviewUrl) form.append("reviewUrl", options.reviewUrl);

  try {
    const response = await api.post<ArrayBuffer>("/labels/crop", form, {
      responseType: "arraybuffer",
      timeout: 180_000,
      headers: cropOnPublicPage() ? { Authorization: "" } : undefined,
    });
    const bytes = new Uint8Array(response.data);
    if (bytes.length < 5 || String.fromCharCode(...bytes.slice(0, 4)) !== "%PDF") {
      throw new Error(decodeErrorPayload(response.data) || "Could not crop this PDF");
    }
    return bytes;
  } catch (error) {
    const axiosData =
      error && typeof error === "object" && "response" in error
        ? (error as { response?: { data?: unknown } }).response?.data
        : undefined;
    throw new Error(decodeErrorPayload(axiosData) || apiErrorMessage(error, "Could not crop this PDF"));
  }
}
