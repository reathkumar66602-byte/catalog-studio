export function HeroIllustration() {
  return (
    <div
      className="relative mx-auto w-full max-w-xl rounded-3xl border border-white/10 bg-slate-900/80 p-5 shadow-[0_30px_80px_-25px_rgba(2,6,23,0.9)] backdrop-blur-md"
      aria-hidden="true"
    >
      {/* Window header */}
      <div className="flex items-center justify-between border-b border-white/10 pb-3.5">
        <div className="flex items-center gap-2">
          <span className="h-2.5 w-2.5 rounded-full bg-rose-400/80" />
          <span className="h-2.5 w-2.5 rounded-full bg-amber-400/80" />
          <span className="h-2.5 w-2.5 rounded-full bg-emerald-400/80" />
          <span className="ml-2 text-xs font-medium text-slate-400">Seller Command Center</span>
        </div>
        <span className="inline-flex items-center gap-1.5 rounded-full bg-teal-400/15 px-2.5 py-0.5 text-[11px] font-semibold text-teal-300">
          <span className="h-1.5 w-1.5 rounded-full bg-teal-400" />
          Live Sync
        </span>
      </div>

      {/* KPI row */}
      <div className="mt-4 grid grid-cols-3 gap-2.5">
        <div className="rounded-2xl border border-white/10 bg-white/[0.04] p-3">
          <p className="text-[11px] font-medium text-slate-400">Net Margin</p>
          <p className="mt-1 text-lg font-bold text-white">28.4%</p>
          <p className="mt-0.5 text-[11px] font-semibold text-emerald-400">+6.2% this mo</p>
        </div>
        <div className="rounded-2xl border border-white/10 bg-white/[0.04] p-3">
          <p className="text-[11px] font-medium text-slate-400">Labels Cropped</p>
          <p className="mt-1 text-lg font-bold text-white">12,480</p>
          <p className="mt-0.5 text-[11px] font-semibold text-teal-300">Thermal &amp; A4</p>
        </div>
        <div className="rounded-2xl border border-white/10 bg-white/[0.04] p-3">
          <p className="text-[11px] font-medium text-slate-400">Active SKUs</p>
          <p className="mt-1 text-lg font-bold text-white">1,840</p>
          <p className="mt-0.5 text-[11px] font-semibold text-sky-300">3 Channels</p>
        </div>
      </div>

      {/* Revenue & Orders Growth Graph */}
      <div className="mt-4 rounded-2xl border border-white/10 bg-slate-950/70 p-4">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs font-semibold text-white">Multi-Channel Orders &amp; Profit</p>
            <p className="text-[11px] text-slate-400">Flipkart · Meesho · Amazon</p>
          </div>
          <span className="rounded-lg bg-emerald-500/15 px-2 py-0.5 text-[11px] font-semibold text-emerald-300">
            +34% Growth
          </span>
        </div>

        <svg viewBox="0 0 420 140" className="mt-3 h-36 w-full overflow-visible">
          <defs>
            <linearGradient id="cs-area-grad" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#2dd4bf" stopOpacity="0.38" />
              <stop offset="100%" stopColor="#2dd4bf" stopOpacity="0.0" />
            </linearGradient>
            <linearGradient id="cs-line-grad" x1="0" y1="0" x2="1" y2="0">
              <stop offset="0%" stopColor="#38bdf8" />
              <stop offset="55%" stopColor="#2dd4bf" />
              <stop offset="100%" stopColor="#34d399" />
            </linearGradient>
          </defs>

          {/* Subtle horizontal grid lines */}
          <line x1="0" y1="25" x2="420" y2="25" stroke="rgba(148,163,184,0.12)" strokeDasharray="3 4" />
          <line x1="0" y1="60" x2="420" y2="60" stroke="rgba(148,163,184,0.12)" strokeDasharray="3 4" />
          <line x1="0" y1="95" x2="420" y2="95" stroke="rgba(148,163,184,0.12)" strokeDasharray="3 4" />
          <line x1="0" y1="125" x2="420" y2="125" stroke="rgba(148,163,184,0.16)" />

          {/* Area fill */}
          <path
            d="M 10 112 C 55 104, 80 86, 125 82 C 170 78, 200 54, 245 50 C 290 46, 330 28, 410 16 L 410 125 L 10 125 Z"
            fill="url(#cs-area-grad)"
          />

          {/* Primary curve */}
          <path
            d="M 10 112 C 55 104, 80 86, 125 82 C 170 78, 200 54, 245 50 C 290 46, 330 28, 410 16"
            fill="none"
            stroke="url(#cs-line-grad)"
            strokeWidth="3"
            strokeLinecap="round"
          />

          {/* Data nodes */}
          <circle cx="125" cy="82" r="4" fill="#0f172a" stroke="#38bdf8" strokeWidth="2.5" />
          <circle cx="245" cy="50" r="4" fill="#0f172a" stroke="#2dd4bf" strokeWidth="2.5" />
          <circle cx="410" cy="16" r="5" fill="#34d399" stroke="#0f172a" strokeWidth="2" />

          {/* Month labels */}
          <text x="10" y="138" fontSize="10" fill="#64748b">Jan</text>
          <text x="90" y="138" fontSize="10" fill="#64748b">Feb</text>
          <text x="170" y="138" fontSize="10" fill="#64748b">Mar</text>
          <text x="250" y="138" fontSize="10" fill="#64748b">Apr</text>
          <text x="330" y="138" fontSize="10" fill="#64748b">May</text>
          <text x="394" y="138" fontSize="10" fill="#94a3b8" fontWeight="600">Jun</text>
        </svg>
      </div>

      {/* Channel status footer */}
      <div className="mt-4 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-300">
        <div className="flex items-center gap-3">
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2 w-2 rounded-full bg-amber-400" /> Flipkart
          </span>
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2 w-2 rounded-full bg-pink-500" /> Meesho
          </span>
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2 w-2 rounded-full bg-orange-400" /> Amazon
          </span>
        </div>
        <span className="text-slate-400">GST-ready · Zero manual errors</span>
      </div>
    </div>
  );
}
