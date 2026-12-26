import { useSyncExternalStore } from "react";
import { networkLoadingTracker } from "../api/loadingTracker";

/**
 * Enterprise delayed-response global loader across all microservices:
 * - < 200ms: completely hidden (zero flash on fast calls).
 * - >= 200ms: sleek GPU-accelerated top-edge shimmer progress bar.
 * - >= 900ms: non-blocking glassmorphic floating pill with contextual status.
 * - >= 4000ms: gentle reassurance text so users know the server is still working.
 */
export function GlobalNetworkLoader() {
  const { stage, activeCount, label, isSlow } = useSyncExternalStore(
    networkLoadingTracker.subscribe,
    networkLoadingTracker.getSnapshot,
    networkLoadingTracker.getSnapshot,
  );

  if (stage === "idle") {
    return null;
  }

  const isFinishing = stage === "finishing";
  const showPill = stage === "pill";

  return (
    <>
      {/* Stage 1+: Razor-thin top-edge indeterminate progress bar */}
      <div
        aria-hidden="true"
        className={`pointer-events-none fixed inset-x-0 top-0 z-[95] h-[3px] overflow-hidden bg-teal-500/15 transition-opacity duration-200 dark:bg-teal-400/15 ${
          isFinishing ? "opacity-0" : "opacity-100"
        }`}
      >
        {isFinishing ? (
          <div className="h-full w-full bg-gradient-to-r from-teal-500 via-emerald-400 to-cyan-400" />
        ) : (
          <div className="cs-loader-bar h-full w-2/5 rounded-full bg-gradient-to-r from-transparent via-teal-500 to-emerald-400 shadow-[0_0_12px_rgba(20,184,166,0.75)] dark:via-teal-400 dark:to-cyan-300" />
        )}
      </div>

      {/* Stage 2: Elegant glassmorphic floating pill for genuinely delayed responses */}
      {showPill && (
        <div
          role="status"
          aria-live="polite"
          aria-busy="true"
          className="cs-pill-enter pointer-events-none fixed bottom-5 right-4 z-[95] max-w-[calc(100vw-2rem)] sm:right-5"
        >
          <div className="flex items-center gap-3 rounded-2xl border border-slate-200/90 bg-white/92 px-3.5 py-2.5 shadow-[0_12px_32px_-8px_rgba(15,23,42,0.22)] backdrop-blur-md dark:border-slate-700/80 dark:bg-slate-900/92 dark:shadow-[0_12px_32px_-8px_rgba(0,0,0,0.55)]">
            {/* Dual-ring enterprise animated orbital indicator */}
            <div className="relative flex h-7 w-7 shrink-0 items-center justify-center">
              <span className="absolute inset-0 rounded-full border-2 border-teal-500/20 dark:border-teal-400/20" />
              <span className="cs-loader-spin absolute inset-0 rounded-full border-2 border-transparent border-t-teal-600 border-r-emerald-500 dark:border-t-teal-400 dark:border-r-cyan-400" />
              <span className="h-2 w-2 rounded-full bg-gradient-to-tr from-teal-600 to-emerald-400 shadow-[0_0_8px_rgba(20,184,166,0.7)]" />
            </div>

            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <p className="truncate text-xs font-semibold text-slate-800 dark:text-slate-100">{label}</p>
                {activeCount > 1 && (
                  <span className="shrink-0 rounded-full bg-teal-50 px-1.5 py-0.5 text-[10px] font-semibold tabular-nums text-teal-700 dark:bg-teal-950/70 dark:text-teal-300">
                    {activeCount}
                  </span>
                )}
              </div>
              {isSlow && (
                <p className="mt-0.5 text-[11px] text-slate-500 dark:text-slate-400">
                  Taking a moment — waiting for server response…
                </p>
              )}
            </div>
          </div>
        </div>
      )}
    </>
  );
}
