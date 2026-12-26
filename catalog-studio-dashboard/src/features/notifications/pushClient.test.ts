import { describe, expect, it } from "vitest";
import { formatRelativeTime, urlBase64ToUint8Array } from "./pushClient";

describe("pushClient utilities", () => {
  it("converts URL-safe base64 VAPID public keys to Uint8Array", () => {
    // "hello" in URL-safe base64 is "aGVsbG8" (without padding)
    const bytes = urlBase64ToUint8Array("aGVsbG8");
    expect(Array.from(bytes)).toEqual([104, 101, 108, 108, 111]);
  });

  it("formats recent relative timestamps cleanly", () => {
    const now = new Date().toISOString();
    expect(formatRelativeTime(now)).toBe("Just now");

    const fiveMinAgo = new Date(Date.now() - 5 * 60 * 1000).toISOString();
    expect(formatRelativeTime(fiveMinAgo)).toBe("5m ago");

    const twoHoursAgo = new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString();
    expect(formatRelativeTime(twoHoursAgo)).toBe("2h ago");
  });
});
