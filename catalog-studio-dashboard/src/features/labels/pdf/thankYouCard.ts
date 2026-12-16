import { PDFDocument, StandardFonts, rgb, type PDFImage, type PDFPage } from "pdf-lib";
import QRCode from "qrcode";
import type { LabelMarketplace } from "./layoutMath";
import type { PrinterMode } from "./cropLabels";

const A4: [number, number] = [595.28, 841.89];
const THERMAL_4X6: [number, number] = [288, 432];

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
    width: 320,
    color: { dark: "#000000", light: "#ffffff" },
  });
  const base64 = dataUrl.split(",")[1] ?? "";
  const binary = atob(base64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

function drawStar(page: PDFPage, cx: number, cy: number, outer: number, filled: boolean) {
  const points: { x: number; y: number }[] = [];
  for (let i = 0; i < 10; i++) {
    const r = i % 2 === 0 ? outer : outer * 0.42;
    const angle = -Math.PI / 2 + (i * Math.PI) / 5;
    points.push({ x: cx + r * Math.cos(angle), y: cy + r * Math.sin(angle) });
  }
  page.drawSvgPath(
    `M ${points[0].x} ${points[0].y} ${points
      .slice(1)
      .map((p) => `L ${p.x} ${p.y}`)
      .join(" ")} Z`,
    {
      color: filled ? rgb(0.05, 0.05, 0.05) : rgb(0.75, 0.75, 0.75),
      borderWidth: 0,
    },
  );
}

function drawThankYouCard(
  page: PDFPage,
  opts: {
    qr: PDFImage;
    marketplace: LabelMarketplace;
    font: Awaited<ReturnType<PDFDocument["embedFont"]>>;
    bold: Awaited<ReturnType<PDFDocument["embedFont"]>>;
    cardX: number;
    cardY: number;
    cardW: number;
    cardH: number;
  },
) {
  const { qr, marketplace, font, bold, cardX, cardY, cardW, cardH } = opts;
  const pad = Math.max(10, cardW * 0.04);
  const radius = 10;

  page.drawRectangle({
    x: cardX,
    y: cardY,
    width: cardW,
    height: cardH,
    borderColor: rgb(0.15, 0.15, 0.15),
    borderWidth: 2,
    color: rgb(1, 1, 1),
  });
  // Soft inner border to mimic rounded card without true radius support.
  page.drawRectangle({
    x: cardX + 3,
    y: cardY + 3,
    width: cardW - 6,
    height: cardH - 6,
    borderColor: rgb(0.85, 0.85, 0.85),
    borderWidth: 1,
  });

  const qrSize = Math.min(cardH - pad * 2, cardW * 0.38);
  const qrX = cardX + pad;
  const qrY = cardY + (cardH - qrSize) / 2;
  page.drawImage(qr, { x: qrX, y: qrY, width: qrSize, height: qrSize });

  const textX = qrX + qrSize + pad;
  const textW = cardX + cardW - pad - textX;
  const centerY = cardY + cardH / 2;

  const pillH = 22;
  const pillW = Math.min(textW, 210);
  const pillX = textX + Math.max(0, (textW - pillW) / 2);
  const pillY = centerY + 28;
  page.drawRectangle({
    x: pillX,
    y: pillY,
    width: pillW,
    height: pillH,
    color: rgb(0.05, 0.05, 0.05),
  });
  const thankYou = "THANK YOU FOR SHOPPING WITH US";
  const thankSize = 7.5;
  const thankWidth = bold.widthOfTextAtSize(thankYou, thankSize);
  page.drawText(thankYou, {
    x: pillX + (pillW - thankWidth) / 2,
    y: pillY + 7,
    size: thankSize,
    font: bold,
    color: rgb(1, 1, 1),
  });

  const starY = centerY + 4;
  const starGap = Math.min(22, textW / 6);
  const midStarX = textX + textW / 2;
  for (let i = -2; i <= 2; i++) {
    const size = i === 0 ? 11 : 8;
    drawStar(page, midStarX + i * starGap, starY, size, true);
  }

  const rateLine1 = "RATE US '5 STAR' ON";
  const rateLine2 = marketplaceReviewLabel(marketplace);
  const rateSize = 11;
  const w1 = bold.widthOfTextAtSize(rateLine1, rateSize);
  const w2 = bold.widthOfTextAtSize(rateLine2, rateSize + 1);
  page.drawText(rateLine1, {
    x: textX + (textW - w1) / 2,
    y: centerY - 28,
    size: rateSize,
    font: bold,
    color: rgb(0.05, 0.05, 0.05),
  });
  page.drawText(rateLine2, {
    x: textX + (textW - w2) / 2,
    y: centerY - 44,
    size: rateSize + 1,
    font: bold,
    color: rgb(0.05, 0.05, 0.05),
  });

  const support = "(YOUR SUPPORT MATTERS)";
  const supportSize = 8;
  const sw = font.widthOfTextAtSize(support, supportSize);
  page.drawText(support, {
    x: textX + (textW - sw) / 2,
    y: centerY - 62,
    size: supportSize,
    font,
    color: rgb(0.25, 0.25, 0.25),
  });

  void radius;
}

/**
 * Append packing-slip thank-you cards with QR (one page per label) after cropped labels.
 * Existing crop pages are untouched when reviewUrl is empty/invalid.
 */
export async function appendThankYouCards(
  output: PDFDocument,
  options: {
    marketplace: LabelMarketplace;
    printer: PrinterMode;
    reviewUrl: string;
    copies: number;
  },
): Promise<void> {
  const url = normalizeReviewUrl(options.reviewUrl);
  if (!url || options.copies < 1) return;

  const png = await qrPngBytes(url);
  const qr = await output.embedPng(png);
  const font = await output.embedFont(StandardFonts.Helvetica);
  const bold = await output.embedFont(StandardFonts.HelveticaBold);
  const pageSize = options.printer === "label" ? THERMAL_4X6 : A4;
  const copies = Math.min(options.copies, 500);

  for (let i = 0; i < copies; i++) {
    const page = output.addPage(pageSize);
    const [pw, ph] = pageSize;
    const margin = options.printer === "label" ? 12 : 48;
    const cardW = pw - margin * 2;
    const cardH = options.printer === "label" ? ph - margin * 2 : Math.min(220, ph * 0.32);
    const cardX = margin;
    const cardY = options.printer === "label" ? margin : (ph - cardH) / 2;
    drawThankYouCard(page, {
      qr,
      marketplace: options.marketplace,
      font,
      bold,
      cardX,
      cardY,
      cardW,
      cardH,
    });
  }
}
