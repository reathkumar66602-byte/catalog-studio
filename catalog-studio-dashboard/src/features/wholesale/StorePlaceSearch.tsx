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
  const [searching, setSearching] = useState(false);
  const [searchedEmpty, setSearchedEmpty] = useState(false);
  const [error, setError] = useState("");
  const [filling, setFilling] = useState(false);
  const debounce = useRef<number | undefined>(undefined);
  const seqRef = useRef(0);
  const picked = useRef(false);
  const rootRef = useRef<HTMLLabelElement>(null);

  useEffect(() => {
    window.clearTimeout(debounce.current);
    const trimmed = query.trim();
    if (picked.current || disabled || trimmed.length < 3) {
      setSuggestions([]);
      setSearching(false);
      setSearchedEmpty(false);
      return;
    }
    debounce.current = window.setTimeout(async () => {
      const reqId = ++seqRef.current;
      setSearching(true);
      setSearchedEmpty(false);
      try {
        const { data: res } = await api.get("/places/autocomplete", { params: { query: trimmed } });
        if (reqId !== seqRef.current || picked.current) return;
        const rows = (res.data || []) as PlaceSuggestion[];
        setSuggestions(rows);
        setSearchedEmpty(rows.length === 0);
        setError("");
      } catch (err) {
        if (reqId !== seqRef.current) return;
        setSuggestions([]);
        setSearchedEmpty(false);
        setError(apiErrorMessage(err, t("store.addressFillFail")));
      } finally {
        if (reqId === seqRef.current) setSearching(false);
      }
    }, 280);
    return () => window.clearTimeout(debounce.current);
  }, [query, disabled, t]);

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
    setSearchedEmpty(false);
    setQuery(place.description);
    setFilling(true);
    try {
      const { data: res } = await api.get<{ data: PlaceDetails }>("/places/details", {
        params: { placeId: place.placeId },
      });
      const details = res.data;
      const streetParts = [details.addressLine1, details.addressLine2]
        .map((part) => (part || "").trim())
        .filter(Boolean);
      const addressLine = streetParts.join(", ") || place.description.split(",")[0]?.trim() || place.description;
      onFilled({
        addressLine,
        city: (details.city || "").trim(),
        state: matchIndianState(details.state),
        pincode: (details.postalCode || "").replace(/\D/g, "").slice(0, 6),
      });
      setError("");
    } catch (err) {
      onFilled({
        addressLine: place.description.split(",")[0]?.trim() || place.description,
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
          setError("");
          setQuery(event.target.value);
        }}
        onKeyDown={(event) => {
          if (event.key === "Escape") setSuggestions([]);
        }}
        placeholder={t("store.searchAddressPh")}
        className={inputClass}
        autoComplete="off"
      />
      <p className="text-xs text-slate-500">
        {filling
          ? fillingHint || t("store.addressFilling")
          : searching
            ? "Searching Indian streets, localities & PIN codes…"
            : searchedEmpty
              ? "No matching address found — you can fill Invoice address, State, City, and PIN manually below."
              : hint || t("store.searchAddressHint")}
      </p>
      {error && <p className="text-xs text-red-600">{error}</p>}
      {suggestions.length > 0 && (
        <ul className="absolute z-30 mt-1 max-h-64 w-full overflow-auto rounded-xl border border-slate-200 bg-white shadow-lg dark:border-slate-700 dark:bg-slate-900">
          {suggestions.map((item) => (
            <li key={item.placeId}>
              <button
                type="button"
                onClick={() => void choosePlace(item)}
                className="block w-full px-3 py-2 text-left text-sm hover:bg-teal-50 dark:hover:bg-slate-800"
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
