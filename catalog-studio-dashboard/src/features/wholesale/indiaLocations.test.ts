import { describe, expect, it } from "vitest";
import {
  citiesForState,
  matchIndianState,
  panFromGstin,
  stateFromGstin,
} from "./indiaLocations";
import { storeFieldSuggestions } from "./storeSuggestions";

describe("indiaLocations", () => {
  it("maps GSTIN prefix and PAN", () => {
    expect(stateFromGstin("19CHZPM3370J1ZA")).toBe("West Bengal");
    expect(panFromGstin("19CHZPM3370J1ZA")).toBe("CHZPM3370J");
  });

  it("normalises Google / alias state names", () => {
    expect(matchIndianState("nct of delhi")).toBe("Delhi");
    expect(matchIndianState("WEST BENGAL")).toBe("West Bengal");
  });

  it("keeps a custom city in the dropdown list", () => {
    expect(citiesForState("West Bengal", "Salt Lake")).toContain("Salt Lake");
    expect(citiesForState("West Bengal", "Kolkata")[0]).toBe("Kolkata");
  });
});

describe("storeFieldSuggestions", () => {
  it("returns four options for policy and about fields", () => {
    expect(storeFieldSuggestions("returnPolicyTitle")).toHaveLength(4);
    expect(storeFieldSuggestions("returnPolicyDescription")).toHaveLength(4);
    expect(storeFieldSuggestions("exchangePolicyTitle")).toHaveLength(4);
    expect(storeFieldSuggestions("exchangePolicyDescription")).toHaveLength(4);
    expect(storeFieldSuggestions("description", { storeName: "SHIVTAAJ" })[0]).toContain("SHIVTAAJ");
    expect(storeFieldSuggestions("gstPercent")).toEqual(["5", "12", "18", "28"]);
  });
});
