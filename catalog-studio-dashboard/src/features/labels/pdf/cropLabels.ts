import {
  PDFDocument,
  clip,
  endPath,
  popGraphicsState,
  pushGraphicsState,
  rectangle,
  type PDFEmbeddedPage,
  type PDFPage,
} from "pdf-lib";
import { assertFlipkartSourcePdf, detectLabelRegions } from "./detectLayout";
import { coercePdfBytes } from "./bytes";
import {
  fallbackBoxes,
  flipkartCropBox,
  type Box,
  type LabelMarketplace,
  type LabelRegion,
} from "./layoutMath";
import {
  drawThankYouCard,
  normalizeReviewUrl,
  prepareStoreQrAssets,
  storeCardGap,
  storeCardHeight,
  type StoreQrAssets,
} from "./thankYouCard";

export type PrinterMode = "label" | "a4";
export type { LabelMarketplace };
export type CropLabelOptions = {
  marketplace: LabelMarketplace;
  printer: PrinterMode;
  /** Optional Meesho store link — draws thank-you + QR under each bill. */
  reviewUrl?: string;
};

/** Thank-you QR cards stay on Meesho only. */
export function marketplaceSupportsStoreCard(marketplace: LabelMarketplace): boolean {
  return marketplace === "meesho";
}

const A4: [number, number] = [595.28, 841.89];
const THERMAL_4X6: [number, number] = [288, 432];

function near(value: number, target: number, ratio = 0.1) {
  return Math.abs(value - target) / target <= ratio;
}

function isThermalPage(width: number, height: number) {
  const short = Math.min(width, height);
  const long = Math.max(width, height);
  return short >= 240 && short <= 330 && long >= 370 && long <= 500;
}

function isA4Page(width: number, height: number) {
  const short = Math.min(width, height);
  const long = Math.max(width, height);
  return near(short, A4[0], 0.12) && near(long, A4[1], 0.12);
}

export function labelBoxes(width: number, height: number, marketplace: LabelMarketplace): Box[] {
  if (isThermalPage(width, height)) {
    return [{ left: 0, bottom: 0, right: width, top: height }];
  }
  if (isA4Page(width, height) || height > width) {
    return fallbackBoxes(width, height, marketplace);
  }
  return [{ left: 0, bottom: 0, right: width, top: height }];
}

function clampBox(box: Box, width: number, height: number): Box {
  const left = Math.max(0, Math.min(box.left, width - 8));
  const bottom = Math.max(0, Math.min(box.bottom, height - 8));
  const right = Math.max(left + 8, Math.min(box.right, width));
  const top = Math.max(bottom + 8, Math.min(box.top, height));
  return { left, bottom, right, top };
}

/**
 * Never fall back to a full-page embed — that mashes the whole A4 (shipping + tax
 * invoice) onto the label and overlaps the store QR card.
 */
async function embedRegion(output: PDFDocument, page: PDFPage, region: LabelRegion) {
  const { width, height } = page.getSize();
  const box = clampBox(region.box, width, height);
  try {
    return await output.embedPage(page, box);
  } catch {
    const inset = clampBox(
      {
        left: box.left + 2,
        bottom: box.bottom + 2,
        right: box.right - 2,
        top: box.top - 2,
      },
      width,
      height,
    );
    return output.embedPage(page, inset);
  }
}

function a4Cell() {
  return { w: A4[0] / 2, h: A4[1] / 2 };
}

function sourceBox(
  region: LabelRegion,
  width: number,
  height: number,
  marketplace: LabelMarketplace,
  alreadyFourUp: boolean,
): Box {
  if (marketplace === "flipkart") {
    if (alreadyFourUp) return region.box;
    // Detector already returns flipkartContentBox (tight slip). Fall back to fixed window
    // only when detection was a full-page cut.
    const w = region.box.right - region.box.left;
    if (w > 0 && w < width * 0.65) return region.box;
    return flipkartCropBox(width, height, region.box);
  }
  // Meesho/Amazon: region.box is already slipOuterFrameBox (black border → black border).
  return region.box;
}

function clipCell(sheet: PDFPage, x: number, y: number, w: number, h: number) {
  sheet.pushOperators(pushGraphicsState(), rectangle(x, y, w, h), clip(), endPath());
}

function unclip(sheet: PDFPage) {
  sheet.pushOperators(popGraphicsState());
}

type PlacedLabel = { embed: PDFEmbeddedPage; sku?: string };

/**
 * Pack bill + thank-you from the top of the area.
 * - Same left + width (Meesho-style match)
 * - Card always flush under the bill (no mid-page gap)
 * - Scale bill down if needed so both fit
 */
function placePackedColumn(
  sheet: PDFPage,
  label: PlacedLabel,
  area: { x: number; y: number; w: number; h: number },
  store: StoreQrAssets | null | undefined,
  printer: PrinterMode,
) {
  const gap = store ? storeCardGap(printer) : 0;
  const minCard = printer === "label" ? 52 : 46;
  let cardH = store ? storeCardHeight(area.w, printer) : 0;

  // Prefer filling column WIDTH (Meesho). Shrink thank-you a bit if that unlocks width-fill.
  const widthScale = area.w / label.embed.width;
  const heightAtWidth = label.embed.height * widthScale;
  if (store) {
    const roomForCard = area.h - gap - heightAtWidth;
    if (roomForCard >= minCard && roomForCard < cardH) {
      cardH = roomForCard;
    }
  }

  const availH = Math.max(40, area.h - (store ? cardH + gap : 0));
  const scale = Math.min(widthScale, availH / label.embed.height);
  const billW = label.embed.width * scale;
  const billH = label.embed.height * scale;
  if (store) cardH = Math.max(minCard, Math.min(cardH, storeCardHeight(billW, printer)));

  const billX = area.x;
  const billY = area.y + area.h - billH;
  sheet.drawPage(label.embed, { x: billX, y: billY, width: billW, height: billH });

  if (store) {
    // Crop already ends on the bill stroke — sit thank-you flush under it.
    const mergePull = 0.6;
    const cardY = billY - gap - cardH + mergePull;
    drawThankYouCard(sheet, store, {
      cardX: billX,
      cardY: Math.max(area.y, cardY),
      cardW: Math.max(40, billW),
      cardH,
    });
  }
}

/**
 * Label printer: one merged column — bill on top, thank-you same width flush under.
 */
function placeThermal(
  sheet: PDFPage,
  label: PlacedLabel,
  store?: StoreQrAssets | null,
) {
  const pad = 4;
  const area = {
    x: pad,
    y: pad,
    w: THERMAL_4X6[0] - pad * 2,
    h: THERMAL_4X6[1] - pad * 2,
  };
  clipCell(sheet, area.x, area.y, area.w, area.h);
  placePackedColumn(sheet, label, area, store, "label");
  unclip(sheet);
}

/**
 * A4 2×2: each cell is one merged column — bill + thank-you same width.
 */
function placeA4Cell(
  sheet: PDFPage,
  label: PlacedLabel,
  index: number,
  store?: StoreQrAssets | null,
) {
  const { w: cellW, h: cellH } = a4Cell();
  const col = index % 2;
  const row = Math.floor(index / 2);
  const cellX = col * cellW;
  const cellY = A4[1] - (row + 1) * cellH;
  const inset = 6;
  const area = {
    x: cellX + inset,
    y: cellY + inset,
    w: cellW - inset * 2,
    h: cellH - inset * 2,
  };

  clipCell(sheet, cellX, cellY, cellW, cellH);
  clipCell(sheet, area.x, area.y, area.w, area.h);
  placePackedColumn(sheet, label, area, store, "a4");
  unclip(sheet);
  unclip(sheet);
}

/** No Amazon sample yet — crop Amazon with the same shipping+invoice path as Meesho. */
function layoutMarketplace(marketplace: LabelMarketplace): LabelMarketplace {
  return marketplace === "amazon" ? "meesho" : marketplace;
}

export async function cropShippingLabels(
  fileBytes: ArrayBuffer | Uint8Array,
  options: CropLabelOptions,
): Promise<Uint8Array> {
  const source = await PDFDocument.load(coercePdfBytes(fileBytes), { ignoreEncryption: true });
  if (options.marketplace === "flipkart") {
    await assertFlipkartSourcePdf(fileBytes);
  }
  const layout = layoutMarketplace(options.marketplace);
  const detected = await detectLabelRegions(fileBytes, layout);
  const output = await PDFDocument.create();
  const labels: PlacedLabel[] = [];
  const pages = source.getPages();

  for (let i = 0; i < pages.length; i++) {
    const page = pages[i];
    const { width, height } = page.getSize();
    const detectedRegions = detected?.[i];
    const alreadyFourUp = (detectedRegions?.length ?? 0) >= 3;
    const base: LabelRegion[] =
      detectedRegions ??
      (isThermalPage(width, height)
        ? [{ box: { left: 0, bottom: 0, right: width, top: height } }]
        : fallbackBoxes(width, height, layout).map((box) => ({ box })));
    for (const region of base) {
      const box = sourceBox(region, width, height, layout, alreadyFourUp);
      labels.push({
        embed: await embedRegion(output, page, { ...region, box }),
        sku: region.sku,
      });
    }
  }

  if (labels.length === 0) {
    throw new Error("No pages found in this PDF");
  }

  const reviewUrl = marketplaceSupportsStoreCard(options.marketplace)
    ? normalizeReviewUrl(options.reviewUrl ?? "")
    : null;
  const store = reviewUrl
    ? await prepareStoreQrAssets(output, options.marketplace, reviewUrl)
    : null;

  if (options.printer === "label") {
    for (const label of labels) {
      const page = output.addPage(THERMAL_4X6);
      placeThermal(page, label, store);
    }
  } else {
    for (let i = 0; i < labels.length; i += 4) {
      const sheet = output.addPage(A4);
      labels.slice(i, i + 4).forEach((label, index) => {
        placeA4Cell(sheet, label, index, store);
      });
    }
  }

  return output.save();
}
