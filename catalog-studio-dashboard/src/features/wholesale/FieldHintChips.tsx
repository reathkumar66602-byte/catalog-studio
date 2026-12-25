type FieldHintChipsProps = {
  label: string;
  options: string[];
  disabled?: boolean;
  onPick: (value: string) => void;
};

export function FieldHintChips({ label, options, disabled, onPick }: FieldHintChipsProps) {
  if (options.length === 0) return null;
  const long = options.some((option) => option.length > 42);
  return (
    <div className="space-y-1.5">
      <p className="text-[11px] font-semibold uppercase tracking-wide text-teal-800">{label}</p>
      <div className={long ? "grid gap-1.5" : "flex flex-wrap gap-1.5"}>
        {options.map((option) => (
          <button
            key={option}
            type="button"
            disabled={disabled}
            title={option}
            onClick={() => onPick(option)}
            className={`border border-teal-200 bg-teal-50 text-left text-xs text-teal-900 hover:border-teal-500 hover:bg-teal-100 disabled:opacity-50 ${
              long ? "rounded-xl px-3 py-2 leading-snug" : "rounded-full px-2.5 py-1"
            }`}
          >
            <span className={long ? "line-clamp-2" : undefined}>{option}</span>
          </button>
        ))}
      </div>
    </div>
  );
}
