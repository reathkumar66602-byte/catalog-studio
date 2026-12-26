export type LoaderStage = "idle" | "bar" | "pill" | "finishing";

export interface NetworkLoaderSnapshot {
  stage: LoaderStage;
  activeCount: number;
  label: string;
  isSlow: boolean;
}

const BAR_DELAY_MS = 200;
const PILL_DELAY_MS = 900;
const SLOW_DELAY_MS = 4000;
const FINISH_DWELL_MS = 260;

const SILENT_URL_PATTERNS: RegExp[] = [
  /\/me\/notifications\/unread-count(?:$|\?)/i,
  /\/me\/notifications\/push\/public-key(?:$|\?)/i,
  /\/auth\/refresh-token(?:$|\?)/i,
  /\/extension\/heartbeat(?:$|\?)/i,
  /\/referrals\/config(?:$|\?)/i,
];

export function isSilentEndpoint(url?: string, silentFlag?: boolean): boolean {
  if (silentFlag) return true;
  if (!url) return false;
  return SILENT_URL_PATTERNS.some((pattern) => pattern.test(url));
}

export function resolveRequestLabel(url?: string, method?: string): string {
  const path = (url || "").toLowerCase();
  const verb = (method || "get").toUpperCase();

  if (path.includes("/shoot")) return "Generating studio photos…";
  if (path.includes("/analyze") || path.includes("/autofill")) return "Analyzing product with AI…";
  if (path.includes("/wholesale/buyer/orders/preview")) return "Calculating wholesale bill…";
  if (path.includes("/wholesale/buyer/orders") && verb === "POST") return "Placing wholesale order…";
  if (path.includes("/wholesale/")) return "Syncing wholesale store…";
  if (path.includes("/catalog-search")) return "Searching live catalog…";
  if (path.includes("/support/")) return "Connecting to support…";
  if (path.includes("/labels/")) return "Processing shipping labels…";
  if (path.includes("/subscription") || path.includes("/billing") || path.includes("/payments")) {
    return "Processing billing…";
  }
  if (path.includes("/marketplaces") || path.includes("/oms/")) return "Syncing marketplace data…";
  if (path.includes("/analytics") || path.includes("/trending")) return "Loading insights…";
  if (verb === "POST" || verb === "PUT" || verb === "PATCH" || verb === "DELETE") {
    return "Saving changes…";
  }
  return "Loading data…";
}

interface ActiveEntry {
  id: number;
  label: string;
}

class NetworkLoadingTracker {
  private nextId = 1;
  private active = new Map<number, ActiveEntry>();
  private listeners = new Set<() => void>();
  private stage: LoaderStage = "idle";
  private isSlow = false;
  private lastLabel = "Loading data…";

  private barTimer: ReturnType<typeof setTimeout> | null = null;
  private pillTimer: ReturnType<typeof setTimeout> | null = null;
  private slowTimer: ReturnType<typeof setTimeout> | null = null;
  private finishTimer: ReturnType<typeof setTimeout> | null = null;

  private snapshot: NetworkLoaderSnapshot = {
    stage: "idle",
    activeCount: 0,
    label: "Loading data…",
    isSlow: false,
  };

  subscribe = (listener: () => void): (() => void) => {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  };

  getSnapshot = (): NetworkLoaderSnapshot => this.snapshot;

  startRequest(url?: string, method?: string, silentFlag?: boolean): number | null {
    if (isSilentEndpoint(url, silentFlag)) {
      return null;
    }

    const id = this.nextId++;
    const label = resolveRequestLabel(url, method);
    const wasEmpty = this.active.size === 0;
    this.active.set(id, { id, label });
    this.lastLabel = label;

    // Cancel any pending fade-out if a new request starts during finish dwell.
    if (this.finishTimer) {
      clearTimeout(this.finishTimer);
      this.finishTimer = null;
      if (this.stage === "finishing") {
        this.stage = "bar";
      }
    }

    if (wasEmpty) {
      this.scheduleTimers();
    }

    this.emit();
    return id;
  }

  finishRequest(id: number | null | undefined): void {
    if (id == null || !this.active.has(id)) {
      return;
    }

    this.active.delete(id);

    if (this.active.size > 0) {
      // Keep showing the most recently started still-active request label.
      const entries = Array.from(this.active.values());
      this.lastLabel = entries[entries.length - 1].label;
      this.emit();
      return;
    }

    // All requests completed.
    this.clearProgressTimers();

    if (this.stage === "bar" || this.stage === "pill") {
      this.stage = "finishing";
      this.isSlow = false;
      this.emit();
      this.finishTimer = setTimeout(() => {
        this.finishTimer = null;
        if (this.active.size === 0) {
          this.stage = "idle";
          this.isSlow = false;
          this.emit();
        }
      }, FINISH_DWELL_MS);
    } else {
      this.stage = "idle";
      this.isSlow = false;
      this.emit();
    }
  }

  /** Used in tests to guarantee a clean singleton state. */
  reset(): void {
    this.clearProgressTimers();
    if (this.finishTimer) {
      clearTimeout(this.finishTimer);
      this.finishTimer = null;
    }
    this.active.clear();
    this.stage = "idle";
    this.isSlow = false;
    this.lastLabel = "Loading data…";
    this.emit();
  }

  private scheduleTimers(): void {
    this.clearProgressTimers();

    this.barTimer = setTimeout(() => {
      this.barTimer = null;
      if (this.active.size > 0 && this.stage === "idle") {
        this.stage = "bar";
        this.emit();
      }
    }, BAR_DELAY_MS);

    this.pillTimer = setTimeout(() => {
      this.pillTimer = null;
      if (this.active.size > 0 && (this.stage === "idle" || this.stage === "bar")) {
        this.stage = "pill";
        this.emit();
      }
    }, PILL_DELAY_MS);

    this.slowTimer = setTimeout(() => {
      this.slowTimer = null;
      if (this.active.size > 0) {
        this.isSlow = true;
        this.emit();
      }
    }, SLOW_DELAY_MS);
  }

  private clearProgressTimers(): void {
    if (this.barTimer) {
      clearTimeout(this.barTimer);
      this.barTimer = null;
    }
    if (this.pillTimer) {
      clearTimeout(this.pillTimer);
      this.pillTimer = null;
    }
    if (this.slowTimer) {
      clearTimeout(this.slowTimer);
      this.slowTimer = null;
    }
  }

  private emit(): void {
    this.snapshot = {
      stage: this.stage,
      activeCount: this.active.size,
      label: this.lastLabel,
      isSlow: this.isSlow,
    };
    this.listeners.forEach((listener) => listener());
  }
}

export const networkLoadingTracker = new NetworkLoadingTracker();
