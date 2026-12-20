import { describe, expect, it } from "vitest";
import { isStoreSeatOnly, storeHasPermission } from "./wholesale";

describe("store seat access", () => {
  it("treats invited TEAM_MEMBER logins as seat-only without a supplier plan", () => {
    expect(isStoreSeatOnly({ plan: "BASIC", accessEntitled: false }, null, "TEAM_MEMBER")).toBe(true);
  });

  it("treats an unpaid store manager seat as seat-only", () => {
    expect(
      isStoreSeatOnly({ plan: "BASIC", accessEntitled: false }, { memberRole: "MANAGER" }, "USER"),
    ).toBe(true);
  });

  it("keeps an entitled seller workspace when that seller is also invited to a store", () => {
    expect(
      isStoreSeatOnly({ plan: "PLUS", accessEntitled: true }, { memberRole: "BILLING" }, "USER"),
    ).toBe(false);
  });

  it("does not treat the store owner as seat-only", () => {
    expect(
      isStoreSeatOnly(
        { plan: "SUPPLIER_YEARLY", accessEntitled: true, features: { wholesaleSupplier: true } },
        { memberRole: "OWNER" },
        "USER",
      ),
    ).toBe(false);
  });

  it("hides clerk menus from permissions returned by the store API", () => {
    const billing = { permissions: ["STORE_VIEW", "ORDER_READ", "ORDER_WRITE", "BILL_READ", "BILL_WRITE"] };
    const inventory = { permissions: ["STORE_VIEW", "PRODUCT_READ", "PRODUCT_WRITE", "INVENTORY_WRITE", "KHATA_MANAGE"] };
    expect(storeHasPermission(billing, "ORDER_READ")).toBe(true);
    expect(storeHasPermission(billing, "PRODUCT_READ")).toBe(false);
    expect(storeHasPermission(inventory, "KHATA_MANAGE")).toBe(true);
    expect(storeHasPermission(inventory, "BILL_READ")).toBe(false);
  });
});
