type FieldHintChipsProps = {
  label: string;
  options: string[];
  disabled?: boolean;
  variant?: "default" | "improved";
  onPick: (value: string) => void;
};

export function FieldHintChips({
  label,
  options,
  disabled,
  variant = "default",
  onPick,
}: FieldHintChipsProps) {
  if (options.length === 0) return null;
  const long = options.some((option) => option.length > 42);
  const isImproved = variant === "improved";
  return (
    <div className="space-y-1.5">
      <p
        className={`text-[11px] font-semibold uppercase tracking-wide ${
          isImproved ? "text-emerald-800 dark:text-emerald-300" : "text-teal-800 dark:text-teal-300"
        }`}
      >
        {label}
      </p>
      <div className={long ? "grid gap-1.5" : "flex flex-wrap gap-1.5"}>
        {options.map((option) => (
          <button
            key={option}
            type="button"
            disabled={disabled}
            title={option}
            onClick={() => onPick(option)}
            className={`border text-left text-xs disabled:opacity-50 ${
              isImproved
                ? "border-emerald-300 bg-emerald-50 text-emerald-950 hover:border-emerald-500 hover:bg-emerald-100 dark:border-emerald-800 dark:bg-emerald-950/40 dark:text-emerald-100"
                : "border-teal-200 bg-teal-50 text-teal-900 hover:border-teal-500 hover:bg-teal-100 dark:border-teal-900 dark:bg-teal-950/40 dark:text-teal-100"
            } ${long ? "rounded-xl px-3 py-2 leading-snug" : "rounded-full px-2.5 py-1"}`}
          >
            <span className={long ? "line-clamp-3" : undefined}>{option}</span>
          </button>
        ))}
      </div>
    </div>
  );
}
