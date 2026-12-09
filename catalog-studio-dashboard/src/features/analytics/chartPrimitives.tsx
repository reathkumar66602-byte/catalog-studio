/** Lightweight SVG charts — no chart library dependency. */

export function formatInr(value: number | string | undefined | null) {
  const n = Number(value || 0);
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }).format(n);
}

export function RevenueLineChart({
  points,
}: {
  points: { date: string; revenue: number; orders: number }[];
}) {
  const width = 640;
  const height = 180;
  const pad = 24;
  const values = points.map((p) => p.revenue);
  const max = Math.max(...values, 1);
  const stepX = points.length <= 1 ? 0 : (width - pad * 2) / (points.length - 1);

  const coords = points.map((p, i) => {
    const x = pad + i * stepX;
    const y = height - pad - (p.revenue / max) * (height - pad * 2);
    return { x, y, ...p };
  });

  const path = coords
    .map((c, i) => `${i === 0 ? "M" : "L"} ${c.x.toFixed(1)} ${c.y.toFixed(1)}`)
    .join(" ");

  const area =
    coords.length > 0
      ? `${path} L ${coords[coords.length - 1].x.toFixed(1)} ${(height - pad).toFixed(1)} L ${coords[0].x.toFixed(1)} ${(height - pad).toFixed(1)} Z`
      : "";

  return (
    <svg viewBox={`0 0 ${width} ${height}`} className="h-44 w-full" role="img" aria-label="Revenue trend">
      <defs>
        <linearGradient id="revFill" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="#0f766e" stopOpacity="0.28" />
          <stop offset="100%" stopColor="#0f766e" stopOpacity="0.02" />
        </linearGradient>
      </defs>
      <line x1={pad} y1={height - pad} x2={width - pad} y2={height - pad} stroke="#e2e8f0" />
      {area && <path d={area} fill="url(#revFill)" />}
      {path && <path d={path} fill="none" stroke="#0f766e" strokeWidth="2.5" strokeLinejoin="round" />}
      {coords
        .filter((_, i) => i === 0 || i === coords.length - 1 || i % Math.ceil(coords.length / 6) === 0)
        .map((c) => (
          <text key={c.date} x={c.x} y={height - 6} textAnchor="middle" className="fill-slate-400" fontSize="10">
            {c.date.slice(5)}
          </text>
        ))}
    </svg>
  );
}

export function ChannelBars({
  rows,
}: {
  rows: { name: string; revenue: number; orders: number }[];
}) {
  const max = Math.max(...rows.map((r) => r.revenue), 1);
  return (
    <div className="space-y-3">
      {rows.map((row) => (
        <div key={row.name}>
          <div className="mb-1 flex items-center justify-between text-sm">
            <span className="font-medium">{row.name}</span>
            <span className="text-slate-500">
              {formatInr(row.revenue)} · {row.orders} orders
            </span>
          </div>
          <div className="h-2 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
            <div
              className="h-full rounded-full bg-teal-700"
              style={{ width: `${Math.max(4, (row.revenue / max) * 100)}%` }}
            />
          </div>
        </div>
      ))}
      {rows.length === 0 && <p className="text-sm text-slate-500">No channel sales in this window.</p>}
    </div>
  );
}
