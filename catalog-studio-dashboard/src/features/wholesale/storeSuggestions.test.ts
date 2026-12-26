import { describe, expect, it } from "vitest";
import { improvePolicySuggestions, storeFieldSuggestions } from "./storeSuggestions";

describe("store policy default suggestions", () => {
  it("always includes No return policy and No exchange policy defaults", () => {
    const returnTitles = storeFieldSuggestions("returnPolicyTitle");
    const returnDescs = storeFieldSuggestions("returnPolicyDescription");
    const exchangeTitles = storeFieldSuggestions("exchangePolicyTitle");
    const exchangeDescs = storeFieldSuggestions("exchangePolicyDescription");

    expect(returnTitles).toContain("No return policy");
    expect(returnDescs.some((d) => /no returns accepted/i.test(d))).toBe(true);
    expect(exchangeTitles).toContain("No exchange policy");
    expect(exchangeDescs.some((d) => /no exchange is offered/i.test(d))).toBe(true);
  });
});

describe("store policy live improvement suggestions", () => {
  it("rewrites rough return sentences into professional buyer-facing copy while keeping the day count", () => {
    const suggestions = improvePolicySuggestions(
      "returnPolicyDescription",
      "product should be return in 7 day",
    );
    expect(suggestions.length).toBeGreaterThanOrEqual(2);
    expect(suggestions.every((s) => /7 days/i.test(s))).toBe(true);
    expect(suggestions[0]).toMatch(/original packaging/i);
  });

  it("handles no-return intent with polished non-returnable wording", () => {
    const titleSuggestions = improvePolicySuggestions("returnPolicyTitle", "no return allowed");
    const descSuggestions = improvePolicySuggestions(
      "returnPolicyDescription",
      "no return after delivery only damage in 24 hours with unboxing video",
    );
    expect(titleSuggestions.some((s) => /no return/i.test(s))).toBe(true);
    expect(descSuggestions.some((s) => /no returns|all sales are final|no-return/i.test(s))).toBe(true);
    expect(descSuggestions.some((s) => /24 hours/i.test(s))).toBe(true);
    expect(descSuggestions.some((s) => /unboxing video/i.test(s))).toBe(true);
  });

  it("handles custom exchange windows and no-exchange drafts", () => {
    const sizeExchange = improvePolicySuggestions(
      "exchangePolicyDescription",
      "size exchange in 5 days if unused",
    );
    expect(sizeExchange.length).toBeGreaterThanOrEqual(2);
    expect(sizeExchange.some((s) => /5 days/i.test(s))).toBe(true);

    const noExchange = improvePolicySuggestions("exchangePolicyTitle", "no exchange");
    expect(noExchange.length).toBeGreaterThan(0);
    expect(noExchange.some((s) => /no exchange/i.test(s))).toBe(true);
  });

  it("returns empty when the field already matches a default suggestion verbatim", () => {
    const defaults = storeFieldSuggestions("returnPolicyTitle");
    expect(improvePolicySuggestions("returnPolicyTitle", defaults[0])).toEqual([]);
  });
});
