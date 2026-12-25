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
    <div className={`mt-1 flex min-w-0 flex-row items-stretch gap-2 ${className}`}>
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
        className="w-[7.25rem] shrink-0 rounded-md border border-slate-300 bg-slate-50 px-2 py-2.5 text-sm outline-none focus:border-teal-700 disabled:opacity-60 sm:w-[9.25rem] sm:px-3"
        aria-label="Country code"
      >
        {PHONE_COUNTRIES.map((c) => (
          <option key={c.iso} value={c.iso}>
            {c.flag} +{c.dial} {c.name}
          </option>
        ))}
      </select>
      <input
        id={id}
        value={national}
        disabled={disabled}
        onChange={(e) => onNationalChange(normalizeNationalNumber(e.target.value, country))}
        onBlur={() => onNationalChange(normalizeNationalNumber(national, country))}
        inputMode="numeric"
        autoComplete="tel-national"
        required
        maxLength={country.nationalLength}
        placeholder={country.iso === "IN" ? "10-digit mobile" : "Mobile number"}
        aria-label={country.iso === "IN" ? "10-digit mobile" : "Mobile number"}
        className="min-w-0 w-full flex-1 rounded-md border border-slate-300 bg-white px-3 py-2.5 text-sm outline-none focus:border-teal-700 disabled:opacity-60"
      />
    </div>
  );
}
