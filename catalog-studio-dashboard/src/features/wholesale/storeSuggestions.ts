export type StoreSuggestionField =
  | "returnPolicyTitle"
  | "returnPolicyDescription"
  | "exchangePolicyTitle"
  | "exchangePolicyDescription"
  | "description"
  | "gstPercent";

export type StoreSuggestionContext = {
  storeName?: string;
  city?: string;
};

function storeLabel(ctx: StoreSuggestionContext) {
  const name = ctx.storeName?.trim();
  return name || "our store";
}

function cityLabel(ctx: StoreSuggestionContext) {
  const city = ctx.city?.trim();
  return city ? ` from ${city}` : "";
}

/** Four professional, buyer-facing options per field. Values stay in English for invoices. */
export function storeFieldSuggestions(
  field: StoreSuggestionField,
  ctx: StoreSuggestionContext = {},
): string[] {
  const name = storeLabel(ctx);
  const place = cityLabel(ctx);
  switch (field) {
    case "returnPolicyTitle":
      return [
        "7-day return policy",
        "Easy 7-day returns",
        "15-day return window",
        "Returns for unused goods",
      ];
    case "returnPolicyDescription":
      return [
        "Unused products in original packaging may be returned within 7 days of delivery. Buyer pays return shipping unless the item is damaged or incorrect.",
        "Raise a return request within 7 days of delivery. Items must be unused, with tags and invoice. Approved refunds are processed after quality check.",
        "We accept returns within 15 days if the product is unused and in original condition. Defective or wrong items are replaced or refunded at our cost.",
        "Returns are accepted only for manufacturing defects, wrong items, or damaged goods reported within 48 hours of delivery, with photo proof.",
      ];
    case "exchangePolicyTitle":
      return [
        "7-day exchange policy",
        "Size and colour exchange in 7 days",
        "Easy 7-day exchange",
        "Exchange for unused goods",
      ];
    case "exchangePolicyDescription":
      return [
        "Unused products in original packaging may be exchanged within 7 days of delivery, subject to stock availability.",
        "Request a size or colour exchange within 7 days. The item must be unused, with tags and invoice. Price difference, if any, is settled before dispatch.",
        "Exchanges are available within 15 days for unused goods. Defective or incorrect items are exchanged at our cost.",
        "Exchange is offered for size, colour, or manufacturing defect. Sale and customised items are not eligible unless they arrive damaged.",
      ];
    case "description":
      return [
        `${name} is a GST-registered wholesale supplier${place}. We serve retailers with ready stock, GST invoices, and reliable dispatch.`,
        `${name} supplies quality wholesale goods${place}. Browse live stock, book quantities, and receive GST bills for every confirmed order.`,
        `Trusted wholesale partner${place}. ${name} focuses on consistent quality, transparent pricing, and on-time fulfilment for retail buyers.`,
        `${name} offers wholesale catalogues${place} with GST billing, clear return terms, and support after you confirm an order.`,
      ];
    case "gstPercent":
      return ["5", "12", "18", "28"];
    default:
      return [];
  }
}
