import { useEffect, useRef, useState } from "react";
import { api, apiErrorMessage } from "../../api/client";
import { useI18n } from "../../i18n/LanguageProvider";
import { matchIndianState } from "./indiaLocations";

type PlaceSuggestion = { placeId: string; description: string };
type PlaceDetails = {
  placeId: string;
  formattedAddress: string;
  addressLine1: string;
  addressLine2: string;
  city: string;
  state: string;
  postalCode: string;
  country: string;
};

const inputClass =
  "w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-teal-600 focus:ring-2 focus:ring-teal-100 dark:border-slate-700 dark:bg-slate-900";

type StorePlaceSearchProps = {
  disabled?: boolean;
  hint?: string;
  fillingHint?: string;
  onFilled: (next: { addressLine: string; city: string; state: string; pincode: string }) => void;
};

export function StorePlaceSearch({ disabled, hint, fillingHint, onFilled }: StorePlaceSearchProps) {
  const { t } = useI18n();
  const [query, setQuery] = useState("");
  const [suggestions, setSuggestions] = useState<PlaceSuggestion[]>([]);
  const [error, setError] = useState("");
  const [filling, setFilling] = useState(false);
  const debounce = useRef<number | undefined>(undefined);
  const picked = useRef(false);
  const rootRef = useRef<HTMLLabelElement>(null);

  useEffect(() => {
    window.clearTimeout(debounce.current);
    if (picked.current || disabled || query.trim().length < 3) {
      setSuggestions([]);
      return;
    }
    debounce.current = window.setTimeout(async () => {
      try {
        const { data: res } = await api.get("/places/autocomplete", { params: { query } });
        if (!picked.current) setSuggestions(res.data || []);
        setError("");
      } catch {
        setSuggestions([]);
      }
    }, 280);
    return () => window.clearTimeout(debounce.current);
  }, [query, disabled]);

  useEffect(() => {
    function onPointerDown(event: MouseEvent) {
      if (!rootRef.current?.contains(event.target as Node)) setSuggestions([]);
    }
    document.addEventListener("mousedown", onPointerDown);
    return () => document.removeEventListener("mousedown", onPointerDown);
  }, []);

  async function choosePlace(place: PlaceSuggestion) {
    picked.current = true;
    setSuggestions([]);
    setQuery(place.description);
    setFilling(true);
    try {
      const { data: res } = await api.get<{ data: PlaceDetails }>("/places/details", {
        params: { placeId: place.placeId },
      });
      const details = res.data;
      const addressLine = [details.addressLine1, details.addressLine2].filter(Boolean).join(", ") || place.description;
      onFilled({
        addressLine,
        city: details.city || "",
        state: matchIndianState(details.state),
        pincode: details.postalCode || "",
      });
      setError("");
    } catch (err) {
      onFilled({
        addressLine: place.description,
        city: "",
        state: "",
        pincode: "",
      });
      setError(apiErrorMessage(err, t("store.addressFillFail")));
    } finally {
      setFilling(false);
    }
  }

  return (
    <label ref={rootRef} className="relative block space-y-1 text-sm sm:col-span-2">
      <span className="font-medium">{t("store.searchAddress")}</span>
      <input
        value={query}
        disabled={disabled || filling}
        onChange={(event) => {
          picked.current = false;
          setQuery(event.target.value);
        }}
        placeholder={t("store.searchAddressPh")}
        className={inputClass}
        autoComplete="off"
      />
      <p className="text-xs text-slate-500">
        {filling ? fillingHint || t("store.addressFilling") : hint || t("store.searchAddressHint")}
      </p>
      {error && <p className="text-xs text-red-600">{error}</p>}
      {suggestions.length > 0 && (
        <ul className="absolute z-20 mt-1 max-h-64 w-full overflow-auto rounded-xl border border-slate-200 bg-white shadow-lg dark:border-slate-700 dark:bg-slate-900">
          {suggestions.map((item) => (
            <li key={item.placeId}>
              <button
                type="button"
                onClick={() => choosePlace(item)}
                className="block w-full px-3 py-2 text-left text-sm hover:bg-slate-50 dark:hover:bg-slate-800"
              >
                {item.description}
              </button>
            </li>
          ))}
        </ul>
      )}
    </label>
  );
}
