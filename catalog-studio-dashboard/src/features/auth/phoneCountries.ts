/** Dial-code list for register / mobile OTP. India (+91) is default. */

export type PhoneCountry = {
  iso: string;
  name: string;
  dial: string;
  flag: string;
  /** Max national significant digits (without dial code). */
  nationalLength: number;
  /** Min national digits (inclusive). */
  nationalMin: number;
};

export const PHONE_COUNTRIES: PhoneCountry[] = [
  { iso: "IN", name: "India", dial: "91", flag: "🇮🇳", nationalLength: 10, nationalMin: 10 },
  { iso: "AE", name: "United Arab Emirates", dial: "971", flag: "🇦🇪", nationalLength: 9, nationalMin: 9 },
  { iso: "US", name: "United States", dial: "1", flag: "🇺🇸", nationalLength: 10, nationalMin: 10 },
  { iso: "GB", name: "United Kingdom", dial: "44", flag: "🇬🇧", nationalLength: 10, nationalMin: 10 },
  { iso: "SG", name: "Singapore", dial: "65", flag: "🇸🇬", nationalLength: 8, nationalMin: 8 },
  { iso: "AU", name: "Australia", dial: "61", flag: "🇦🇺", nationalLength: 9, nationalMin: 9 },
  { iso: "CA", name: "Canada", dial: "1", flag: "🇨🇦", nationalLength: 10, nationalMin: 10 },
  { iso: "NP", name: "Nepal", dial: "977", flag: "🇳🇵", nationalLength: 10, nationalMin: 10 },
  { iso: "BD", name: "Bangladesh", dial: "880", flag: "🇧🇩", nationalLength: 10, nationalMin: 10 },
  { iso: "LK", name: "Sri Lanka", dial: "94", flag: "🇱🇰", nationalLength: 9, nationalMin: 9 },
  { iso: "PK", name: "Pakistan", dial: "92", flag: "🇵🇰", nationalLength: 10, nationalMin: 10 },
  { iso: "SA", name: "Saudi Arabia", dial: "966", flag: "🇸🇦", nationalLength: 9, nationalMin: 9 },
  { iso: "QA", name: "Qatar", dial: "974", flag: "🇶🇦", nationalLength: 8, nationalMin: 8 },
  { iso: "MY", name: "Malaysia", dial: "60", flag: "🇲🇾", nationalLength: 10, nationalMin: 9 },
  { iso: "DE", name: "Germany", dial: "49", flag: "🇩🇪", nationalLength: 11, nationalMin: 10 },
  { iso: "FR", name: "France", dial: "33", flag: "🇫🇷", nationalLength: 9, nationalMin: 9 },
];

export const DEFAULT_PHONE_COUNTRY =
  PHONE_COUNTRIES.find((c) => c.iso === "IN") ?? PHONE_COUNTRIES[0];

export function findPhoneCountry(isoOrDial: string): PhoneCountry {
  const key = isoOrDial.trim().toUpperCase();
  return (
    PHONE_COUNTRIES.find((c) => c.iso === key) ||
    PHONE_COUNTRIES.find((c) => c.dial === isoOrDial.replace(/\D/g, "")) ||
    DEFAULT_PHONE_COUNTRY
  );
}

/** Digits only; strip trunk 0; if India paste includes 91 + 10, keep national 10. */
export function normalizeNationalNumber(raw: string, country: PhoneCountry): string {
  let digits = (raw || "").replace(/\D/g, "");
  while (digits.startsWith("0")) {
    digits = digits.slice(1);
  }
  if (country.iso === "IN" && digits.startsWith("91") && digits.length >= 12) {
    digits = digits.slice(2);
  }
  return digits.slice(0, country.nationalLength);
}

/** Payload for API: India → 10 local digits; others → dial+national (E.164 without +). */
export function toApiMobile(country: PhoneCountry, national: string): string {
  const n = normalizeNationalNumber(national, country);
  if (country.iso === "IN") {
    return n;
  }
  return `${country.dial}${n}`;
}

export function validateNationalNumber(country: PhoneCountry, national: string): string | null {
  const n = normalizeNationalNumber(national, country);
  if (n.length < country.nationalMin || n.length > country.nationalLength) {
    if (country.iso === "IN") {
      return "Enter a valid 10-digit Indian mobile number.";
    }
    return `Enter a valid ${country.nationalMin}-digit mobile number for ${country.name}.`;
  }
  if (country.iso === "IN" && n.charAt(0) < "6") {
    return "Indian mobiles start with 6, 7, 8, or 9.";
  }
  return null;
}
