import { useMemo } from "react";
import {
  DEFAULT_PHONE_COUNTRY,
  PHONE_COUNTRIES,
  findPhoneCountry,
  normalizeNationalNumber,
  type PhoneCountry,
} from "./phoneCountries";

type Props = {
  countryIso?: string;
  national: string;
  onCountryChange: (country: PhoneCountry) => void;
  onNationalChange: (national: string) => void;
  disabled?: boolean;
  id?: string;
  className?: string;
};

export function PhoneNumberField({
  countryIso = DEFAULT_PHONE_COUNTRY.iso,
  national,
  onCountryChange,
  onNationalChange,
  disabled,
  id = "mobile-national",
  className = "",
}: Props) {
  const country = useMemo(() => findPhoneCountry(countryIso), [countryIso]);

  return (
    <div className={`mt-1 flex overflow-hidden rounded-md border border-slate-300 bg-white focus-within:border-teal-700 ${className}`}>
      <label className="sr-only" htmlFor={`${id}-country`}>
        Country code
      </label>
      <select
        id={`${id}-country`}
        value={country.iso}
        disabled={disabled}
        onChange={(e) => {
          const next = findPhoneCountry(e.target.value);
          onCountryChange(next);
          onNationalChange(normalizeNationalNumber(national, next));
        }}
        className="max-w-[9.5rem] shrink-0 border-0 border-r border-slate-200 bg-slate-50 py-2.5 pl-2 pr-1 text-sm outline-none disabled:opacity-60"
        aria-label="Country code"
      >
        {PHONE_COUNTRIES.map((c) => (
          <option key={c.iso} value={c.iso}>
            {c.flag} +{c.dial} {c.name}
          </option>
        ))}
      </select>
      <span className="flex items-center bg-slate-50 px-2 text-sm font-medium text-slate-600" aria-hidden>
        +{country.dial}
      </span>
      <input
        id={id}
        value={national}
        disabled={disabled}
        onChange={(e) => onNationalChange(normalizeNationalNumber(e.target.value, country))}
        onBlur={() => onNationalChange(normalizeNationalNumber(national, country))}
        inputMode="numeric"
        autoComplete="tel-national"
        required
        placeholder={country.iso === "IN" ? "10-digit mobile" : "Mobile number"}
        className="min-w-0 flex-1 border-0 bg-white px-3 py-2.5 text-sm outline-none disabled:opacity-60"
      />
    </div>
  );
}
