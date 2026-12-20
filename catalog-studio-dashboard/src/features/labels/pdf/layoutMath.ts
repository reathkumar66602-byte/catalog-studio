export type LabelMarketplace = "flipkart" | "meesho" | "amazon";

export type Box = { left: number; bottom: number; right: number; top: number };

export type LabelRegion = {
  box: Box;
  sku?: string;
};

export type TextItem = { str: string; x: number; y: number; fontSize: number; width?: number };

const SKU_LABEL_RE = /^(sku|seller\s*sku|sku\s*id|style\s*id)\s*[:.\-]?$/i;
const SKU_INLINE_RE = /(?:sku|seller\s*sku|sku\s*id)\s*[:.\-]?\s*([A-Za-z0-9][A-Za-z0-9/_-]{1,40})/i;
const ANCHOR_RE = /awb|sku|order\s*(id|no)|sub[-\s]?order|tracking/i;
const INVOICE_HEADING_RE = /tax\s*invoice|bill\s*of\s*supply/i;

function quadrant(x: number, y: number, width: number, height: number) {
  const col = x < width / 2 ? 0 : 1;
  const row = y < height / 2 ? 1 : 0;
  return row * 2 + col;
}

function quadrants(width: number, height: number): Box[] {
  const midX = width / 2;
  const midY = height / 2;
  return [
    { left: 0, bottom: midY, right: midX, top: height },
    { left: midX, bottom: midY, right: width, top: height },
    { left: 0, bottom: 0, right: midX, top: midY },
    { left: midX, bottom: 0, right: width, top: midY },
  ];
}

function skuFromItems(items: TextItem[]) {
  const fmpp = items.find((item) => /^FMPP[A-Z0-9]+$/i.test(item.str.trim()));
  if (fmpp) return fmpp.str.trim();

  const ordered = [...items].sort((a, b) => b.y - a.y || a.x - b.x);
  for (let i = 0; i < ordered.length; i++) {
    const inline = ordered[i].str.match(SKU_INLINE_RE);
    if (inline?.[1] && !/^(id|description)$/i.test(inline[1])) return inline[1].trim();
    if (SKU_LABEL_RE.test(ordered[i].str.trim()) || ordered[i].str.trim() === "SKU") {
      const label = ordered[i];
      const below = items
        .filter(
          (item) =>
            Math.abs(item.x - label.x) < 36 &&
            item.y < label.y - 2 &&
            item.y > label.y - 48 &&
            /[A-Za-z0-9]/.test(item.str) &&
            !/^(size|qty|color|order|description)$/i.test(item.str.trim()),
        )
        .sort((a, b) => b.y - a.y);
      if (below[0]) return below[0].str.trim().slice(0, 40);
      const next = ordered[i + 1]?.str.replace(/^[:.\-\s]+/, "").trim();
      if (next && /[A-Za-z0-9]/.test(next) && !/^(size|qty|color|id)$/i.test(next)) {
        return next.slice(0, 40);
      }
    }
  }
  return undefined;
}

function fallbackRatio(marketplace: LabelMarketplace) {
  // Flipkart: top shipping block.
  // Meesho/Amazon: must clear the invoice Total row (real slips ~y 280–300 on A4).
  // 0.64 → bottom≈303 which CUTS Total at ~293; use 0.72 → bottom≈236.
  return marketplace === "flipkart" ? 0.46 : 0.72;
}

export function fallbackBoxes(width: number, height: number, marketplace: LabelMarketplace): Box[] {
  const cropHeight = height * fallbackRatio(marketplace);
  // Meesho/Amazon real slips sit ~14pt inside page white. Without this, a failed
  // text-detect path keeps full page width and the thank-you looks mismatched.
  const side =
    marketplace === "meesho" || marketplace === "amazon"
      ? Math.min(14, Math.max(0, width * 0.024))
      : 0;
  return [
    {
      left: side,
      bottom: Math.max(0, height - cropHeight),
      right: width - side,
      top: height,
    },
  ];
}

/**
 * Flipkart shipping-slip window only (no Tax Invoice).
 * Default A4 window matches Quick Label Crop; callers may raise `bottom`
 * further when Tax Invoice is detected higher on the page.
 */
export function flipkartSlipBox(width: number, height: number): Box {
  if (Math.abs(width - 595.28) < 3 && Math.abs(height - 841.89) < 3) {
    // bottom 500 clears Tax Invoice on current Flipkart A4 slips (was 470).
    return { left: 165, bottom: 500, right: 430, top: 820 };
  }
  const slipW = Math.min(265, width * 0.9);
  const slipH = Math.min(320, height * 0.42);
  const topMargin = Math.min(22, height * 0.03);
  const left = (width - slipW) / 2;
  return {
    left,
    bottom: height - topMargin - slipH,
    right: left + slipW,
    top: height - topMargin,
  };
}

/** Prefer the tighter (higher) cut between the default slip and Tax Invoice detection. */
export function flipkartCropBox(width: number, height: number, detected?: Box): Box {
  const slip = flipkartSlipBox(width, height);
  if (!detected) return slip;
  const minHeight = 180;
  const bottom = Math.min(Math.max(slip.bottom, detected.bottom), slip.top - minHeight);
  return { left: slip.left, right: slip.right, top: slip.top, bottom };
}

/**
 * Flipkart shipping slip — crop to the ink black frame (like Meesho).
 * Screenshot proof: full Quick-Label window leaves white beside the border, so a
 * full-width thank-you looks wider. Hug barcode+text horizontally; trim top
 * margin so the crop can still width-fill the label column.
 */
export function flipkartContentBox(
  items: TextItem[],
  pageWidth: number,
  pageHeight: number,
  detected?: Box,
): Box {
  const slip = flipkartCropBox(pageWidth, pageHeight, detected);
  // Keep the slip footer ("Not for resale" / "Printed at") — it is part of the bill.
  // Drop only the tax-invoice block under the dashed cut line.
  const INVOICE_JUNK = /tax invoice|invoice no|ack no|irn:/i;
  const inside = items.filter(
    (item) =>
      item.y >= slip.bottom - 50 &&
      item.y <= slip.top + 4 &&
      item.x >= slip.left - 40 &&
      item.x <= slip.right + 40 &&
      item.str.trim().length > 0 &&
      !INVOICE_JUNK.test(item.str),
  );
  if (inside.length < 4) return slip;

  let minX = Infinity;
  let maxRight = -Infinity;
  let minY = Infinity;
  let maxY = -Infinity;
  for (const item of inside) {
    minX = Math.min(minX, item.x);
    maxRight = Math.max(maxRight, itemRight(item));
    minY = Math.min(minY, item.y);
    maxY = Math.max(maxY, item.y + (item.fontSize || 10));
  }
  if (!Number.isFinite(minX) || !Number.isFinite(maxRight)) return slip;

  // Narrow crop to the slip black stroke (screenshot: thank-you was wider than the frame).
  const left = Math.max(slip.left + 26, minX - 2);
  const right = Math.min(slip.right - 8, Math.max(maxRight + 5, left + 150));
  // End on the slip bottom stroke so thank-you can attach to the bill.
  const bottom = Math.max(160, Math.min(minY - 6, slip.top - 160));
  const top = Math.min(slip.top - 10, Math.max(maxY + 5, bottom + 160));
  if (right - left < 150 || top - bottom < 160) {
    return { left, right, top: slip.top, bottom: slip.bottom };
  }
  return { left, right, top, bottom };
}

const MEESHO_FOOTER_RE =
  /tax is not payable|computer generated invoice|applicable to your order|include charges for logistics/i;

/**
 * Meesho bill is shipping + tax invoice, including the disclaimer inside the
 * black invoice stroke. Crop just under that stroke so thank-you can attach
 * to the bill as one block (label + A4).
 */
function meeshoInvoiceCut(items: TextItem[], width: number, height: number): Box | null {
  const invoice = items.find((item) => INVOICE_HEADING_RE.test(item.str));
  const invoiceY = invoice?.y ?? height * 0.6;
  const totals = items.filter(
    (item) =>
      /^total$/i.test(item.str.trim()) &&
      item.y > 40 &&
      item.y < invoiceY + 40,
  );
  const footerLines = items.filter((item) => MEESHO_FOOTER_RE.test(item.str));
  if (footerLines.length > 0) {
    const lowest = footerLines.reduce((best, item) => (item.y < best.y ? item : best));
    // Last disclaimer baseline sits ~7pt above the invoice bottom stroke.
    const bottom = Math.max(0, lowest.y - 8);
    if (height - bottom >= 150) {
      return { left: 0, bottom, right: width, top: height };
    }
  }
  if (totals.length > 0) {
    const rowTotals = totals.filter((item) => item.x < width * 0.3);
    const chosen = (rowTotals.length ? rowTotals : totals).reduce((best, item) =>
      item.y < best.y ? item : best,
    );
    // Real Meesho invoice box ends ~40pt below Total (disclaimer + stroke).
    const bottom = Math.max(0, chosen.y - 42);
    if (height - bottom >= 150) {
      return { left: 0, bottom, right: width, top: height };
    }
  }
  return null;
}

function itemRight(item: TextItem): number {
  if (item.width && item.width > 0) return item.x + item.width;
  const approxW = Math.max(item.fontSize * 0.5, item.str.length * item.fontSize * 0.42);
  return item.x + approxW;
}

/**
 * Outer slip frame for Meesho/Amazon (black border → black border).
 *
 * Text sits a few pt *inside* the stroke. Trimming to text edges makes the thank-you
 * narrower than the Tax Invoice border. Instead: measure equal page-white outside
 * the text and trim only that white, leaving ~2pt so the black stroke stays in the crop.
 * Symmetric left/right — never cut Total / courier QR from a text max-X guess.
 */
export function slipOuterFrameBox(
  items: TextItem[],
  pageWidth: number,
  box: Box,
): Box {
  const inside = items.filter(
    (item) => item.y >= box.bottom - 4 && item.y <= box.top + 4 && item.str.trim().length > 0,
  );
  if (inside.length < 6) return box;

  let minX = Infinity;
  let maxRight = -Infinity;
  for (const item of inside) {
    minX = Math.min(minX, item.x);
    maxRight = Math.max(maxRight, itemRight(item));
  }
  if (!Number.isFinite(minX) || !Number.isFinite(maxRight) || maxRight - minX < pageWidth * 0.35) {
    return box;
  }

  const leftWhite = minX - box.left;
  const rightWhite = box.right - maxRight;
  // Real Meesho A4: ~16pt white each side. Reject wild / missing margins.
  const margin = Math.min(leftWhite, rightWhite);
  if (margin < 8 || margin > pageWidth * 0.12) return box;

  // Keep black stroke (text is inset from the stroke by ~2–4pt).
  const trim = Math.max(0, margin - 2);
  if (trim < 4) return box;

  const left = box.left + trim;
  const right = box.right - trim;
  if (right - left < pageWidth * 0.55) return box;
  return { left, right, bottom: box.bottom, top: box.top };
}

/** @deprecated Prefer slipOuterFrameBox — kept for callers/tests that still import the name. */
export function contentFrameBox(
  items: TextItem[],
  pageWidth: number,
  box: Box,
  _borderPad = 4,
): Box {
  return slipOuterFrameBox(items, pageWidth, box);
}

function invoiceCut(items: TextItem[], width: number, height: number, marketplace: LabelMarketplace): Box | null {
  if (marketplace === "meesho" || marketplace === "amazon") {
    const invoiceBox = meeshoInvoiceCut(items, width, height);
    if (invoiceBox) return invoiceBox;
  }
  const invoices = items.filter((item) => INVOICE_HEADING_RE.test(item.str));
  if (invoices.length === 0) return null;
  const heading = invoices.reduce((best, item) => (item.y > best.y ? item : best));
  if (heading.y > height * 0.72) return null;
  const bottom =
    marketplace === "meesho" || marketplace === "amazon"
      ? heading.y - 8
      : heading.y + heading.fontSize + 6;
  if (bottom < 20 || height - bottom < 150) return null;
  return { left: 0, bottom, right: width, top: height };
}

/**
 * Trim equal left/right page margins (Flipkart only).
 * Do not use for Meesho/Amazon — text ends before courier QR / Total column, so
 * equal side trim cuts prices and barcodes.
 */
export function tightenBoxToContent(
  items: TextItem[],
  pageWidth: number,
  box: Box,
  borderPad = 8,
): Box {
  const inside = items.filter(
    (item) => item.y >= box.bottom - 4 && item.y <= box.top + 4 && item.str.trim().length > 0,
  );
  if (inside.length < 6) return box;

  let minX = Infinity;
  let maxX = -Infinity;
  for (const item of inside) {
    const approxW = Math.max(item.fontSize * 0.5, item.str.length * item.fontSize * 0.42);
    minX = Math.min(minX, item.x);
    maxX = Math.max(maxX, item.x + approxW);
  }
  if (!Number.isFinite(minX) || !Number.isFinite(maxX) || maxX - minX < pageWidth * 0.35) {
    return box;
  }

  // Prefer left margin — right text often ends before courier QR art.
  const leftGap = minX - box.left;
  if (leftGap < 10 || leftGap > pageWidth * 0.12) return box;

  const inset = Math.max(0, leftGap - borderPad);
  if (inset < 4) return box;

  const left = box.left + inset;
  const right = box.right - inset;
  if (right - left < pageWidth * 0.55) return box;
  return { left, right, bottom: box.bottom, top: box.top };
}

/** Meesho slips use a full-width bill. Flipkart crop windows slice that layout. */
export function looksLikeMeeshoLabel(text: string): boolean {
  const hits = [
    /customer address/i,
    /check the payable amount on the app|do not collect cash/i,
    /if undelivered,\s*return to/i,
  ].filter((pattern) => pattern.test(text)).length;
  return hits >= 2;
}

export function looksLikeFlipkartLabel(text: string): boolean {
  return /e-?kart logistics|ordered through|not for resale|\bFMPP[A-Z0-9]+/i.test(text);
}

export function regionsFromText(
  items: TextItem[],
  width: number,
  height: number,
  marketplace: LabelMarketplace,
): LabelRegion[] {
  const hits = [0, 0, 0, 0];
  for (const item of items) {
    if (ANCHOR_RE.test(item.str)) hits[quadrant(item.x, item.y, width, height)] += 1;
  }
  const filled = hits.filter((count) => count > 0).length;
  const invoiceCount = items.filter((item) => INVOICE_HEADING_RE.test(item.str)).length;

  // True 4-up sheets without invoice blocks (Meesho Sub_Order style).
  if (filled >= 3 && invoiceCount === 0) {
    return quadrants(width, height).map((box, index) => ({
      box,
      sku: skuFromItems(items.filter((item) => quadrant(item.x, item.y, width, height) === index)),
    }));
  }

  const cut = invoiceCut(items, width, height, marketplace);
  if (cut) {
    // Meesho/Amazon: crop page-white only (keep black stroke) so thank-you = bill width.
    // Flipkart: shipping-slip window tightened to barcode + text frame.
    const box =
      marketplace === "flipkart"
        ? flipkartContentBox(items, width, height, cut)
        : slipOuterFrameBox(items, width, cut);
    return [{ box, sku: skuFromItems(items.filter((item) => item.y >= box.bottom)) }];
  }

  if (marketplace === "flipkart") {
    const box = flipkartContentBox(items, width, height);
    return [{ box, sku: skuFromItems(items.filter((item) => item.y >= box.bottom)) }];
  }

  return fallbackBoxes(width, height, marketplace).map((raw) => {
    const box = slipOuterFrameBox(items, width, raw);
    return {
      box,
      sku: skuFromItems(items.filter((item) => item.y >= box.bottom)),
    };
  });
}
