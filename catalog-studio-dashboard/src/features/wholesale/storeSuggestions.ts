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

/** Professional, buyer-facing default options per field (always visible). Values stay in English for invoices. */
export function storeFieldSuggestions(
  field: StoreSuggestionField,
  ctx: StoreSuggestionContext = {},
): string[] {
  const name = storeLabel(ctx);
  const place = cityLabel(ctx);
  switch (field) {
    case "returnPolicyTitle":
      return [
        "No return policy",
        "7-day return policy",
        "Easy 7-day returns",
        "15-day return window",
        "Returns for damaged or wrong items only",
      ];
    case "returnPolicyDescription":
      return [
        "No returns accepted after delivery. Please check size, colour, and product details carefully before placing your order. Only wrong or transit-damaged items reported within 24 hours with an unboxing video will be reviewed.",
        "Unused products in original packaging may be returned within 7 days of delivery. Buyer pays return shipping unless the item is damaged or incorrect.",
        "Raise a return request within 7 days of delivery. Items must be unused, with tags and invoice. Approved refunds are processed after quality check.",
        "We accept returns within 15 days if the product is unused and in original condition. Defective or wrong items are replaced or refunded at our cost.",
        "Returns are accepted only for manufacturing defects, wrong items, or damaged goods reported within 48 hours of delivery, with photo or video proof.",
      ];
    case "exchangePolicyTitle":
      return [
        "No exchange policy",
        "7-day exchange policy",
        "Size and colour exchange in 7 days",
        "Easy 7-day exchange",
        "Exchange for defective items only",
      ];
    case "exchangePolicyDescription":
      return [
        "No exchange is offered once the order is delivered. Only damaged or wrong items reported within 24 hours with an unboxing video are eligible for replacement.",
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

function extractWindow(text: string): { label: string; hyphen: string } | null {
  const match = text.match(/\b(\d{1,2})\s*(hour|hours|hr|hrs|day|days|week|weeks|month|months)\b/i);
  if (!match) return null;
  const count = Number(match[1]);
  if (!Number.isFinite(count) || count <= 0) return null;
  const rawUnit = match[2].toLowerCase();
  let singular = "day";
  if (rawUnit.startsWith("h")) singular = "hour";
  else if (rawUnit.startsWith("w")) singular = "week";
  else if (rawUnit.startsWith("m")) singular = "month";
  const unit = count === 1 ? singular : `${singular}s`;
  return { label: `${count} ${unit}`, hyphen: `${count}-${singular}` };
}

function hasNoPolicyIntent(lower: string, kind: "return" | "exchange"): boolean {
  if (/\b(no|not|non|never|zero|without|cannot|can't|dont|don't)\s+(return|returns|returnable|refund|refunds)\b/i.test(lower)) {
    return true;
  }
  if (kind === "exchange" && /\b(no|not|non|never|zero|without|cannot|can't|dont|don't)\s+(exchange|exchanges|exchangeable|replace|replacement)\b/i.test(lower)) {
    return true;
  }
  if (/\b(final sale|all sales final|non[-\s]?returnable|non[-\s]?exchangeable|return not (allowed|accepted|available)|exchange not (allowed|accepted|available))\b/i.test(lower)) {
    return true;
  }
  return false;
}

function cleanUserSentence(raw: string): string {
  const trimmed = raw.trim().replace(/\s+/g, " ");
  if (!trimmed) return "";
  const capitalized = trimmed.charAt(0).toUpperCase() + trimmed.slice(1);
  return /[.!?]$/.test(capitalized) ? capitalized : `${capitalized}.`;
}

/**
 * Generates polished, professional buyer-facing rewrites tailored to what the seller typed.
 * Returns empty when the field is empty or already matches a default suggestion verbatim.
 */
export function improvePolicySuggestions(
  field: StoreSuggestionField,
  rawDraft: string,
  ctx: StoreSuggestionContext = {},
): string[] {
  const draft = rawDraft.trim().replace(/\s+/g, " ");
  if (draft.length < 4 || field === "gstPercent") return [];

  const defaults = storeFieldSuggestions(field, ctx);
  if (defaults.some((opt) => opt.toLowerCase() === draft.toLowerCase())) {
    return [];
  }

  const lower = draft.toLowerCase();
  const win = extractWindow(lower);
  const mentionsDamage = /\b(damage|damaged|defect|defective|broken|wrong|missing|torn|faulty)\b/i.test(lower);
  const mentionsVideo = /\b(video|unboxing|opening|parcel|proof|photo|image)\b/i.test(lower);
  const mentionsSizeColor = /\b(size|colour|color|fit|shade)\b/i.test(lower);
  const mentionsTags = /\b(tag|tags|pack|packaging|unused|unwashed|seal|sealed|invoice|bill)\b/i.test(lower);
  const mentionsShipping = /\b(ship|shipping|courier|delivery|charge|cost|freight)\b/i.test(lower);
  const mentionsRefund = /\b(refund|money back|credit|wallet|bank)\b/i.test(lower);

  const candidates: string[] = [];

  if (field === "returnPolicyTitle") {
    if (hasNoPolicyIntent(lower, "return")) {
      candidates.push(
        "No return policy (All sales final)",
        "No returns — damaged or wrong items only",
        "Non-returnable wholesale goods",
      );
    } else if (win) {
      candidates.push(
        `${win.hyphen} return policy`,
        `Easy ${win.hyphen} returns for unused items`,
        mentionsDamage
          ? `${win.hyphen} return policy (damaged or defective items)`
          : `${win.hyphen} hassle-free return window`,
      );
    } else if (mentionsDamage) {
      candidates.push(
        "Returns for damaged or wrong items only",
        "Defect & transit-damage return policy",
        "Verified damage-only return policy",
      );
    } else {
      const cleaned = draft.charAt(0).toUpperCase() + draft.slice(1).replace(/[.]+$/, "");
      candidates.push(
        cleaned.endsWith("policy") || cleaned.endsWith("Policy") ? cleaned : `${cleaned} — Return Policy`,
        "Clear return policy for unused goods",
        "Buyer-friendly return policy",
      );
    }
  } else if (field === "returnPolicyDescription") {
    if (hasNoPolicyIntent(lower, "return")) {
      const windowClause = win ? `within ${win.label} of delivery` : "within 24 hours of delivery";
      const proofClause = mentionsVideo ? "with a clear unboxing video" : "with photo or unboxing video proof";
      candidates.push(
        "No returns are accepted once the order is delivered. Please confirm sizes, colours, and quantities before placing your order.",
        `All sales are final and non-returnable. Exceptions apply only to wrong or transit-damaged items reported ${windowClause} ${proofClause}.`,
        `We follow a strict no-return policy for wholesale orders. In case of a manufacturing defect or wrong dispatch, notify us ${windowClause} ${proofClause} for resolution.`,
      );
    } else {
      const windowClause = win ? `within ${win.label} of delivery` : "within 7 days of delivery";
      const proofClause = mentionsVideo
        ? " along with a clear unboxing video or photo proof"
        : "";
      const conditionClause = mentionsTags
        ? "Items must remain unused, unwashed, and in original packaging with tags and GST invoice intact."
        : "Returned items must be unused and in original packaging with tags and invoice.";
      const shippingClause = mentionsShipping
        ? " Return shipping is borne by the buyer unless the product arrived damaged or incorrect."
        : "";
      const refundClause = mentionsRefund
        ? " Approved refunds are credited after quality inspection."
        : " Approved returns are processed after quality check.";

      if (mentionsDamage) {
        candidates.push(
          `Returns are accepted ${windowClause} only for manufacturing defects, transit damage, or incorrect items${proofClause}.${refundClause}`,
          `Please report damaged, defective, or wrong items ${windowClause}${proofClause}. ${conditionClause}${shippingClause}`,
          `If your order arrives damaged or incorrect, raise a return request ${windowClause}${proofClause}. Verified claims are refunded or replaced at our cost.`,
        );
      } else {
        candidates.push(
          `Products may be returned ${windowClause}, provided they are unused and in original packaging with tags and GST invoice.${proofClause}${refundClause}`,
          `Raise a return request ${windowClause}${proofClause}. ${conditionClause}${shippingClause}${refundClause}`,
          `We accept returns ${windowClause} for unused goods in original condition. Buyer bears return shipping unless the item is damaged or incorrect.`,
        );
      }
    }
  } else if (field === "exchangePolicyTitle") {
    if (hasNoPolicyIntent(lower, "exchange")) {
      candidates.push(
        "No exchange policy",
        "No exchanges — damaged or wrong items only",
        "Non-exchangeable wholesale goods",
      );
    } else if (win) {
      candidates.push(
        `${win.hyphen} exchange policy`,
        mentionsSizeColor
          ? `Size & colour exchange within ${win.label}`
          : `Easy ${win.hyphen} exchange window`,
        `${win.hyphen} exchange for unused goods`,
      );
    } else if (mentionsSizeColor) {
      candidates.push(
        "Size and colour exchange policy",
        "Easy size & colour exchange (subject to stock)",
        "Exchange available for size, colour, or defects",
      );
    } else {
      const cleaned = draft.charAt(0).toUpperCase() + draft.slice(1).replace(/[.]+$/, "");
      candidates.push(
        cleaned.endsWith("policy") || cleaned.endsWith("Policy") ? cleaned : `${cleaned} — Exchange Policy`,
        "Exchange policy for unused items",
        "Defect & size exchange policy",
      );
    }
  } else if (field === "exchangePolicyDescription") {
    if (hasNoPolicyIntent(lower, "exchange")) {
      const windowClause = win ? `within ${win.label} of delivery` : "within 24 hours of delivery";
      const proofClause = mentionsVideo ? "with an unboxing video" : "with unboxing photo or video proof";
      candidates.push(
        "No exchanges are accepted after delivery. Please verify sizes, colours, and quantities carefully before confirming your order.",
        `Exchanges are not offered on delivered orders. Only wrong or transit-damaged goods reported ${windowClause} ${proofClause} qualify for replacement.`,
        `We follow a no-exchange policy for wholesale orders; verified damaged or incorrect items reported ${windowClause} are replaced at our cost.`,
      );
    } else {
      const windowClause = win ? `within ${win.label} of delivery` : "within 7 days of delivery";
      const subjectClause = mentionsSizeColor ? "size or colour exchange" : "product exchange";
      const proofClause = mentionsVideo ? " with photo or unboxing video proof" : "";
      const shippingClause = mentionsShipping
        ? " Buyer bears two-way shipping unless the item is defective or incorrect."
        : "";
      candidates.push(
        `Products may be exchanged ${windowClause}${proofClause}, provided they are unused and in original packaging with tags and invoice, subject to stock availability.`,
        `Request a ${subjectClause} ${windowClause}${proofClause}. Items must be unused and unwashed; any price difference is settled before dispatch.${shippingClause}`,
        `We offer ${subjectClause}s ${windowClause} for unused goods in original condition. Defective or incorrect items are replaced at our cost.`,
      );
    }
  } else if (field === "description") {
    const name = storeLabel(ctx);
    const place = cityLabel(ctx);
    const base = cleanUserSentence(draft);
    candidates.push(
      `${name}${place} — ${base} GST invoices and reliable dispatch are provided on every confirmed order.`,
      `${base} Serving retail and wholesale buyers with ready stock, transparent GST billing, and timely dispatch.`,
    );
  }

  // Deduplicate and exclude anything identical to what is already typed or in defaults.
  const seen = new Set<string>([draft.toLowerCase(), ...defaults.map((d) => d.toLowerCase())]);
  return candidates.filter((item) => {
    const key = item.trim().toLowerCase();
    if (!key || seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}
