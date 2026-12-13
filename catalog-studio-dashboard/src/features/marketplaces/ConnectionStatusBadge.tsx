type Props = {
  connected: boolean;
  label?: string;
  detail?: string | null;
};

/** Compact connection chip — company-standard, no raw status dumps. */
export function ConnectionStatusBadge({ connected, label, detail }: Props) {
  return (
    <div className="flex flex-wrap items-center gap-2">
      <span
        className={`inline-flex items-center rounded-full px-2.5 py-1 text-xs font-semibold ${
          connected ? "bg-emerald-100 text-emerald-800" : "bg-slate-100 text-slate-600"
        }`}
      >
        {label || (connected ? "Connected" : "Not connected")}
      </span>
      {detail ? <span className="text-xs text-slate-500">{detail}</span> : null}
    </div>
  );
}
