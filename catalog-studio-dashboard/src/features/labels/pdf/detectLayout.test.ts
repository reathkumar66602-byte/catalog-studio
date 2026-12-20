import { describe, expect, it } from "vitest";
import {
  fallbackBoxes,
  flipkartContentBox,
  flipkartCropBox,
  flipkartSlipBox,
  looksLikeFlipkartLabel,
  looksLikeMeeshoLabel,
  regionsFromText,
  slipOuterFrameBox,
} from "./layoutMath";

const A4_W = 595.28;
const A4_H = 841.89;

describe("regionsFromText", () => {
  it("cuts the page above TAX INVOICE", () => {
    const regions = regionsFromText(
      [
        { str: "Meesho shipping label", x: 40, y: 760, fontSize: 14 },
        { str: "SKU ABC123", x: 40, y: 500, fontSize: 10 },
        { str: "TAX INVOICE", x: 40, y: 380, fontSize: 14 },
        { str: "GST 18%", x: 40, y: 80, fontSize: 10 },
      ],
      A4_W,
      A4_H,
      "meesho",
    );
    expect(regions).toHaveLength(1);
    expect(regions[0].box.bottom).toBeGreaterThan(350);
    expect(regions[0].box.bottom).toBeLessThan(380);
    expect(regions[0].box.top).toBe(A4_H);
    expect(regions[0].sku).toBe("ABC123");
  });

  it("uses Flipkart shipping-slip window above Tax Invoice", () => {
    expect(flipkartSlipBox(A4_W, A4_H)).toEqual({ left: 165, bottom: 500, right: 430, top: 820 });
  });

  it("drops Flipkart Tax Invoice but keeps the FMPP SKU", () => {
    const regions = regionsFromText(
      [
        { str: "E-Kart Logistics", x: 216, y: 802, fontSize: 6 },
        { str: "FMPP4166301554", x: 199, y: 500, fontSize: 7 },
        { str: "Tax Invoice", x: 52, y: 442, fontSize: 8 },
        { str: "Invoice No:", x: 228, y: 443, fontSize: 6 },
      ],
      A4_W,
      A4_H,
      "flipkart",
    );
    expect(regions).toHaveLength(1);
    expect(regions[0].box.bottom).toBeGreaterThanOrEqual(500);
    expect(regions[0].sku).toBe("FMPP4166301554");
    const crop = flipkartCropBox(A4_W, A4_H, { left: 0, bottom: 456, right: A4_W, top: A4_H });
    expect(crop.bottom).toBeGreaterThanOrEqual(500);
    expect(crop.bottom).toBeGreaterThan(442);
  });

  it("tightens Flipkart slip to barcode + text so thank-you can match width", () => {
    const items = [
      { str: "STD", x: 192, y: 800, fontSize: 8 },
      { str: "Shipping/Customer address:", x: 264, y: 650, fontSize: 8, width: 120 },
      { str: "Name: Roshni", x: 264, y: 640, fontSize: 8, width: 80 },
      { str: "QTY", x: 388, y: 557, fontSize: 6, width: 14 },
      { str: "1", x: 387, y: 548, fontSize: 6, width: 4 },
      { str: "FMPP4166140790", x: 200, y: 520, fontSize: 7, width: 70 },
      { str: "Tax Invoice", x: 52, y: 442, fontSize: 8 },
    ];
    const box = flipkartContentBox(items, A4_W, A4_H, { left: 0, bottom: 456, right: A4_W, top: A4_H });
    // Left pulled in past Quick Label white; right keeps outer stroke past QTY.
    expect(box.left).toBeGreaterThanOrEqual(180);
    expect(box.left).toBeLessThanOrEqual(198);
    expect(box.right).toBeLessThan(430);
    expect(box.right).toBeGreaterThan(388);
    expect(box.bottom).toBeGreaterThanOrEqual(500); // FMPP at 520 → bottom ≈ 514
    expect(box.top - box.bottom).toBeGreaterThan(160);
  });

  it("reads Meesho SKU from the cell under the SKU heading", () => {
    const regions = regionsFromText(
      [
        { str: "Customer Address", x: 19, y: 812, fontSize: 10 },
        { str: "SKU", x: 19, y: 517, fontSize: 11 },
        { str: "Size", x: 203, y: 517, fontSize: 11 },
        { str: "29yQcC8u", x: 19, y: 501, fontSize: 11 },
        { str: "TAX INVOICE", x: 266, y: 482, fontSize: 10 },
        { str: "Total", x: 520, y: 430, fontSize: 9 },
        { str: "Total", x: 19, y: 293, fontSize: 10 },
        { str: "Tax is not payable on reverse charge basis.", x: 16, y: 271, fontSize: 7 },
        { str: "applicable to your order and include charges for logistics fee", x: 16, y: 259, fontSize: 7 },
      ],
      A4_W,
      A4_H,
      "meesho",
    );
    expect(regions[0].sku).toBe("29yQcC8u");
    // Keep disclaimer + invoice bottom stroke (real box ends ~y 253).
    expect(regions[0].box.bottom).toBeLessThan(259);
    expect(regions[0].box.bottom).toBeGreaterThan(240);
  });

  it("splits a 4-up Meesho sheet without an invoice", () => {
    const regions = regionsFromText(
      [
        { str: "SKU A1", x: 80, y: 700, fontSize: 10 },
        { str: "AWB 1", x: 80, y: 680, fontSize: 10 },
        { str: "SKU B2", x: 400, y: 700, fontSize: 10 },
        { str: "AWB 2", x: 400, y: 680, fontSize: 10 },
        { str: "SKU C3", x: 80, y: 200, fontSize: 10 },
        { str: "Order ID 3", x: 80, y: 180, fontSize: 10 },
        { str: "SKU D4", x: 400, y: 200, fontSize: 10 },
        { str: "AWB 4", x: 400, y: 180, fontSize: 10 },
      ],
      A4_W,
      A4_H,
      "meesho",
    );
    expect(regions).toHaveLength(4);
    expect(regions.map((region) => region.sku)).toEqual(["A1", "B2", "C3", "D4"]);
  });

  it("keeps a taller Meesho fallback than Flipkart so invoice rows stay", () => {
    const flipkart = fallbackBoxes(A4_W, A4_H, "flipkart")[0];
    const meesho = fallbackBoxes(A4_W, A4_H, "meesho")[0];
    expect(meesho.top - meesho.bottom).toBeGreaterThan(flipkart.top - flipkart.bottom);
    // Side trim even when text detection fails (prod browser worker miss).
    expect(meesho.left).toBeCloseTo(14, 0);
    expect(meesho.right).toBeCloseTo(A4_W - 14, 0);
    expect(flipkart.left).toBe(0);
  });

  it("crops Meesho page-white but keeps the black stroke and Total", () => {
    // Real Meesho: text ~16…579 on a 595-wide page (≈16pt white each side).
    const items = [
      { str: "Customer Address", x: 16, y: 800, fontSize: 10, width: 90 },
      { str: "Deekshitha", x: 18, y: 780, fontSize: 11, width: 70 },
      { str: "Delhivery", x: 480, y: 780, fontSize: 10, width: 50 },
      { str: "SKU RED101", x: 18, y: 520, fontSize: 10, width: 60 },
      { str: "TAX INVOICE", x: 200, y: 480, fontSize: 12, width: 80 },
      { str: "Description", x: 18, y: 450, fontSize: 9, width: 60 },
      { str: "Total", x: 18, y: 320, fontSize: 10, width: 30 },
      { str: "Rs.209.00", x: 537, y: 320, fontSize: 8, width: 42 },
      { str: "footer", x: 16, y: 300, fontSize: 8, width: 540 },
    ];
    const full = { left: 0, bottom: 280, right: A4_W, top: A4_H };
    const frame = slipOuterFrameBox(items, A4_W, full);
    // trim = margin - 2 ≈ 14 — stroke stays, page white goes.
    expect(frame.left).toBeCloseTo(14, 0);
    expect(frame.right).toBeCloseTo(A4_W - 14, 0);

    const regions = regionsFromText(items, A4_W, A4_H, "meesho");
    expect(regions[0].box.left).toBeCloseTo(14, 0);
    expect(regions[0].box.right).toBeCloseTo(A4_W - 14, 0);
    expect(regions[0].box.bottom).toBeLessThan(320);
    // Total amount still inside the frame.
    expect(regions[0].box.right).toBeGreaterThan(537 + 42);
  });

  it("uses a taller Meesho fallback that clears a Total near y=293", () => {
    const meesho = fallbackBoxes(A4_W, A4_H, "meesho")[0];
    expect(meesho.bottom).toBeLessThan(293);
  });

  it("recognizes Meesho and Flipkart label text", () => {
    expect(
      looksLikeMeeshoLabel(
        "Customer Address Deekshitha COD: Check the payable amount on the app If undelivered, return to: Krishnasrstore",
      ),
    ).toBe(true);
    expect(looksLikeFlipkartLabel("Customer Address COD: Check the payable amount on the app")).toBe(false);
    expect(looksLikeFlipkartLabel("STD E-Kart Logistics Ordered through Not for resale. FMPP4166140790")).toBe(true);
    expect(looksLikeMeeshoLabel("STD E-Kart Logistics Ordered through Not for resale.")).toBe(false);
  });

  it("uses the same invoice crop for Amazon as Meesho", () => {
    const items = [
      { str: "Customer Address", x: 16, y: 800, fontSize: 10, width: 90 },
      { str: "TAX INVOICE", x: 200, y: 480, fontSize: 12, width: 80 },
      { str: "Total", x: 18, y: 293, fontSize: 10, width: 30 },
      { str: "Rs.209.00", x: 537, y: 293, fontSize: 8, width: 42 },
      { str: "Tax is not payable on reverse charge basis.", x: 16, y: 271, fontSize: 7, width: 400 },
      { str: "applicable to your order and include charges for logistics fee", x: 16, y: 259, fontSize: 7, width: 400 },
    ];
    expect(regionsFromText(items, A4_W, A4_H, "amazon")).toEqual(regionsFromText(items, A4_W, A4_H, "meesho"));
  });
});
