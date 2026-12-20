import { PDFDocument, StandardFonts, rgb, type PDFFont, type PDFImage, type PDFPage } from "pdf-lib";
import QRCode from "qrcode";
import type { LabelMarketplace } from "./layoutMath";

/** Marketplace display name on thank-you / store cards (Meesho, Amazon, Flipkart). */
export function marketplaceReviewLabel(marketplace: LabelMarketplace): string {
  switch (marketplace) {
    case "flipkart":
      return "FLIPKART";
    case "amazon":
      return "AMAZON";
    default:
      return "MEESHO";
  }
}

export function normalizeReviewUrl(raw: string): string | null {
  const value = raw.trim();
  if (!value) return null;
  let url = value;
  if (!/^https?:\/\//i.test(url)) {
    url = `https://${url}`;
  }
  try {
    const parsed = new URL(url);
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return null;
    if (!parsed.hostname.includes(".")) return null;
    return parsed.toString();
  } catch {
    return null;
  }
}

async function qrPngBytes(url: string): Promise<Uint8Array> {
  const dataUrl = await QRCode.toDataURL(url, {
    errorCorrectionLevel: "M",
    margin: 1,
    width: 240,
    color: { dark: "#000000", light: "#ffffff" },
  });
  const base64 = dataUrl.split(",")[1] ?? "";
  const binary = atob(base64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

export type StoreQrAssets = {
  qr: PDFImage;
  font: PDFFont;
  bold: PDFFont;
  marketplace: LabelMarketplace;
};

/** Embed store QR + fonts once per crop job (shared across all bills). */
export async function prepareStoreQrAssets(
  output: PDFDocument,
  marketplace: LabelMarketplace,
  reviewUrl: string,
): Promise<StoreQrAssets | null> {
  const url = normalizeReviewUrl(reviewUrl);
  if (!url) return null;
  const png = await qrPngBytes(url);
  const qr = await output.embedPng(png);
  const font = await output.embedFont(StandardFonts.Helvetica);
  const bold = await output.embedFont(StandardFonts.HelveticaBold);
  return { qr, font, bold, marketplace };
}

/**
 * Compact thank-you height — frees vertical space so the bill can scale larger.
 * Keep short so Flipkart/Amazon don’t show a big empty band above the card.
 */
export function storeCardHeight(cardW: number, printer: "label" | "a4"): number {
  if (printer === "label") return Math.min(70, Math.max(58, cardW * 0.22));
  return Math.min(60, Math.max(50, cardW * 0.2));
}

/** Flush under the bill — no visible gap (borders meet). */
export function storeCardGap(_printer: "label" | "a4"): number {
  return 0;
}

function drawStar(page: PDFPage, cx: number, cy: number, outer: number) {
  const parts: string[] = [];
  for (let i = 0; i < 10; i++) {
    const r = i % 2 === 0 ? 1 : 0.42;
    const angle = -Math.PI / 2 + (i * Math.PI) / 5;
    const x = r * Math.cos(angle);
    const y = r * Math.sin(angle);
    parts.push(`${i === 0 ? "M" : "L"} ${x.toFixed(4)} ${y.toFixed(4)}`);
  }
  parts.push("Z");
  page.drawSvgPath(parts.join(" "), {
    x: cx,
    y: cy,
    scale: outer,
    color: rgb(0.05, 0.05, 0.05),
    borderWidth: 0,
  });
}

function fitTextWidth(font: PDFFont, text: string, maxWidth: number, startSize: number, minSize: number) {
  let size = startSize;
  while (size > minSize && font.widthOfTextAtSize(text, size) > maxWidth) {
    size -= 0.25;
  }
  return size;
}

/**
 * Compact thank-you + QR card — same outer width as the bill above it.
 */
export function drawThankYouCard(
  page: PDFPage,
  assets: StoreQrAssets,
  opts: { cardX: number; cardY: number; cardW: number; cardH: number },
) {
  const { qr, font, bold, marketplace } = assets;
  const { cardX, cardY, cardW, cardH } = opts;
  const pad = Math.max(3, Math.min(6, cardW * 0.02));

  const stroke = 1;
  page.drawRectangle({
    x: cardX,
    y: cardY,
    width: cardW,
    height: cardH,
    color: rgb(1, 1, 1),
  });
  page.drawRectangle({
    x: cardX + stroke / 2,
    y: cardY + stroke / 2,
    width: Math.max(1, cardW - stroke),
    height: Math.max(1, cardH - stroke),
    borderColor: rgb(0.1, 0.1, 0.1),
    borderWidth: stroke,
  });

  // Full-width black bar flush with card TOP (no white gap under the bill).
  const pillH = Math.max(11, Math.min(14, cardH * 0.24));
  const pillY = cardY + cardH - stroke - pillH;
  page.drawRectangle({
    x: cardX + stroke,
    y: pillY,
    width: Math.max(1, cardW - stroke * 2),
    height: pillH,
    color: rgb(0.05, 0.05, 0.05),
  });

  const thankYou = "THANK YOU FOR SHOPPING WITH US";
  const thankSize = fitTextWidth(bold, thankYou, cardW - pad * 2 - 8, Math.max(5, pillH * 0.55), 4);
  const thankWidth = bold.widthOfTextAtSize(thankYou, thankSize);
  page.drawText(thankYou, {
    x: cardX + (cardW - thankWidth) / 2,
    y: pillY + (pillH - thankSize) / 2,
    size: thankSize,
    font: bold,
    color: rgb(1, 1, 1),
  });

  // QR + stars/store fully below the bar (never tuck into the black header).
  const belowH = Math.max(20, pillY - cardY - pad);
  const qrSize = Math.min(belowH - 4, cardW * 0.2, 34);
  const qrX = cardX + pad;
  const qrY = Math.max(cardY + pad, pillY - 3 - qrSize);
  page.drawImage(qr, { x: qrX, y: qrY, width: qrSize, height: qrSize });

  const textX = qrX + qrSize + 4;
  const textW = Math.max(40, cardX + cardW - pad - textX);
  const starY = pillY - 11;
  const starGap = Math.min(14, Math.max(10, textW / 6.5));
  const midStarX = textX + textW / 2;
  const starSizes = [4, 6, 8, 6, 4];
  for (let i = 0; i < 5; i++) {
    const offset = i - 2;
    drawStar(page, midStarX + offset * starGap, starY - Math.abs(offset) * 1.2, starSizes[i]);
  }

  const store = `VISIT OUR STORE ON ${marketplaceReviewLabel(marketplace)}`;
  const storeSize = fitTextWidth(bold, store, textW, Math.max(5.5, cardH * 0.11), 4);
  const sw = bold.widthOfTextAtSize(store, storeSize);
  const storeY = Math.max(cardY + pad + 10, starY - 12);
  page.drawText(store, {
    x: textX + Math.max(0, (textW - sw) / 2),
    y: storeY,
    size: storeSize,
    font: bold,
    color: rgb(0.05, 0.05, 0.05),
  });

  const support = "(YOUR SUPPORT MATTERS)";
  const supportSize = fitTextWidth(font, support, textW, Math.max(4.5, cardH * 0.09), 3.5);
  const supportW = font.widthOfTextAtSize(support, supportSize);
  page.drawText(support, {
    x: textX + Math.max(0, (textW - supportW) / 2),
    y: Math.max(cardY + pad, storeY - 10),
    size: supportSize,
    font,
    color: rgb(0.25, 0.25, 0.25),
  });
}
