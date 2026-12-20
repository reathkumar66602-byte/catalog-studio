import {
  looksLikeFlipkartLabel,
  looksLikeMeeshoLabel,
  regionsFromText,
  type LabelMarketplace,
  type LabelRegion,
  type TextItem,
} from "./layoutMath";
import { coercePdfBytes } from "./bytes";

let workerSrcReady = false;

async function loadPdfJs() {
  const pdfjs = await import("pdfjs-dist/legacy/build/pdf.mjs");
  // Browser defaults to "./pdf.worker.mjs" which 404s on prod → detection null → bad Meesho crop.
  if (!workerSrcReady) {
    if (typeof window !== "undefined") {
      const worker = await import("pdfjs-dist/legacy/build/pdf.worker.mjs?url");
      pdfjs.GlobalWorkerOptions.workerSrc = worker.default;
    } else {
      const { createRequire } = await import("node:module");
      const { pathToFileURL } = await import("node:url");
      const require = createRequire(import.meta.url);
      pdfjs.GlobalWorkerOptions.workerSrc = pathToFileURL(
        require.resolve("pdfjs-dist/legacy/build/pdf.worker.mjs"),
      ).href;
    }
    workerSrcReady = true;
  }
  return pdfjs;
}

async function readPdfPlainText(fileBytes: ArrayBuffer | Uint8Array): Promise<string> {
  const pdfjs = await loadPdfJs();
  const data = coercePdfBytes(fileBytes).slice();
  const pdf = await pdfjs.getDocument({
    data,
    isEvalSupported: false,
    disableAutoFetch: true,
    disableStream: true,
    useSystemFonts: true,
    useWorkerFetch: false,
  }).promise;
  try {
    const parts: string[] = [];
    const pageCount = Math.min(pdf.numPages, 3);
    for (let i = 1; i <= pageCount; i++) {
      const page = await pdf.getPage(i);
      const content = await page.getTextContent();
      for (const item of content.items) {
        if ("str" in item && item.str?.trim()) parts.push(item.str);
      }
    }
    return parts.join(" ");
  } finally {
    await pdf.destroy().catch(() => undefined);
  }
}

/** Flipkart crop uses a narrow slip window. A Meesho PDF on that path comes out sliced. */
export async function assertFlipkartSourcePdf(fileBytes: ArrayBuffer | Uint8Array): Promise<void> {
  try {
    const text = await readPdfPlainText(fileBytes);
    if (looksLikeMeeshoLabel(text) && !looksLikeFlipkartLabel(text)) {
      throw new Error("This PDF is a Meesho shipping label. Use Meesho Label Crop.");
    }
  } catch (err) {
    if (err instanceof Error && err.message.startsWith("This PDF is a Meesho")) throw err;
    // If text read fails, keep the existing Flipkart crop path.
  }
}

/**
 * Detect label crop regions from PDF text.
 * Uses the legacy pdfjs build so Node local tests and the browser both work.
 */
export async function detectLabelRegions(
  fileBytes: ArrayBuffer | Uint8Array,
  marketplace: LabelMarketplace,
): Promise<LabelRegion[][] | null> {
  try {
    const pdfjs = await loadPdfJs();
    const data = coercePdfBytes(fileBytes).slice();
    const pdf = await pdfjs.getDocument({
      data,
      isEvalSupported: false,
      disableAutoFetch: true,
      disableStream: true,
      useSystemFonts: true,
      useWorkerFetch: false,
    }).promise;
    try {
      const pages: LabelRegion[][] = [];
      for (let i = 1; i <= pdf.numPages; i++) {
        const page = await pdf.getPage(i);
        const viewport = page.getViewport({ scale: 1 });
        const content = await page.getTextContent();
        const items: TextItem[] = [];
        for (const item of content.items) {
          if (!("str" in item) || !item.str?.trim()) continue;
          items.push({
            str: item.str,
            x: item.transform[4],
            y: item.transform[5],
            fontSize: Math.abs(item.transform[3]) || 10,
            width: "width" in item && typeof item.width === "number" ? item.width : undefined,
          });
        }
        pages.push(regionsFromText(items, viewport.width, viewport.height, marketplace));
      }
      return pages;
    } finally {
      await pdf.destroy().catch(() => undefined);
    }
  } catch (err) {
    // Surface in DevTools — a failed detect falls back to a fixed crop box.
    console.warn("[labels] detectLabelRegions failed; using fallback crop", err);
    return null;
  }
}
