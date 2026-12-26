import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { isSilentEndpoint, networkLoadingTracker, resolveRequestLabel } from "./loadingTracker";

describe("networkLoadingTracker", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    networkLoadingTracker.reset();
  });

  afterEach(() => {
    networkLoadingTracker.reset();
    vi.useRealTimers();
  });

  it("stays completely idle for fast microservice responses (<200ms)", () => {
    const id = networkLoadingTracker.startRequest("/wholesale/products", "GET");
    expect(id).not.toBeNull();
    vi.advanceTimersByTime(150);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("idle");

    networkLoadingTracker.finishRequest(id);
    vi.advanceTimersByTime(500);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("idle");
  });

  it("progresses from top bar (>=200ms) to floating pill (>=900ms) to slow hint (>=4000ms) and finishes smoothly", () => {
    const id = networkLoadingTracker.startRequest("/wholesale/supplier/products", "POST");
    expect(networkLoadingTracker.getSnapshot().label).toBe("Syncing wholesale store…");

    vi.advanceTimersByTime(200);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("bar");
    expect(networkLoadingTracker.getSnapshot().isSlow).toBe(false);

    vi.advanceTimersByTime(700);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("pill");
    expect(networkLoadingTracker.getSnapshot().isSlow).toBe(false);

    vi.advanceTimersByTime(3100);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("pill");
    expect(networkLoadingTracker.getSnapshot().isSlow).toBe(true);

    networkLoadingTracker.finishRequest(id);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("finishing");
    expect(networkLoadingTracker.getSnapshot().activeCount).toBe(0);

    vi.advanceTimersByTime(300);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("idle");
  });

  it("ignores background/silent endpoints and explicit silent flag", () => {
    expect(isSilentEndpoint("/me/notifications/unread-count")).toBe(true);
    expect(isSilentEndpoint("/auth/refresh-token")).toBe(true);
    expect(isSilentEndpoint("/referrals/config")).toBe(true);
    expect(isSilentEndpoint("/products", true)).toBe(true);

    const id = networkLoadingTracker.startRequest("/me/notifications/unread-count", "GET");
    expect(id).toBeNull();
    vi.advanceTimersByTime(5000);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("idle");
  });

  it("handles concurrent requests and idempotent finish calls without leaking", () => {
    const id1 = networkLoadingTracker.startRequest("/analyze", "POST");
    const id2 = networkLoadingTracker.startRequest("/shoot/generate", "POST");
    expect(networkLoadingTracker.getSnapshot().activeCount).toBe(2);
    expect(resolveRequestLabel("/shoot/generate", "POST")).toBe("Generating studio photos…");

    vi.advanceTimersByTime(1000);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("pill");

    networkLoadingTracker.finishRequest(id1);
    networkLoadingTracker.finishRequest(id1); // duplicate call must be a no-op
    expect(networkLoadingTracker.getSnapshot().activeCount).toBe(1);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("pill");

    networkLoadingTracker.finishRequest(id2);
    expect(networkLoadingTracker.getSnapshot().activeCount).toBe(0);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("finishing");

    vi.advanceTimersByTime(300);
    expect(networkLoadingTracker.getSnapshot().stage).toBe("idle");
  });
});
