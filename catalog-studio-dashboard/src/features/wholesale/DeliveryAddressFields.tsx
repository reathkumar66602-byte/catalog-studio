import { useState } from "react";

export type DeliveryAddressForm = {
  addressLine1: string;
  addressLine2: string;
  landmark: string;
  city: string;
  state: string;
  postalCode: string;
  country: string;
};

export const EMPTY_DELIVERY_ADDRESS: DeliveryAddressForm = {
  addressLine1: "",
  addressLine2: "",
  landmark: "",
  city: "",
  state: "",
  postalCode: "",
  country: "India",
};

const PIN = /^[1-9][0-9]{5}$/;
const PIN_IN_TEXT = /\b[1-9][0-9]{5}\b/;

export function composeDeliveryAddress(form: DeliveryAddressForm) {
  return [form.addressLine1, form.addressLine2, form.landmark, form.city, form.state, form.postalCode, form.country]
    .map((part) => part.trim())
    .filter(Boolean)
    .join(", ");
}

export function isDeliveryAddressReady(form: DeliveryAddressForm) {
  return (
    form.addressLine1.trim().length >= 5 &&
    Boolean(form.city.trim()) &&
    Boolean(form.state.trim()) &&
    PIN.test(form.postalCode.trim())
  );
}

export function isCourierReadyAddress(address?: string | null) {
  const value = address?.trim() || "";
  return value.length >= 12 && PIN_IN_TEXT.test(value);
}

export function deliveryAddressPayload(form: DeliveryAddressForm) {
  return {
    addressLine1: form.addressLine1.trim(),
    addressLine2: form.addressLine2.trim() || undefined,
    landmark: form.landmark.trim() || undefined,
    city: form.city.trim(),
    state: form.state.trim(),
    postalCode: form.postalCode.trim(),
    country: form.country.trim() || "India",
    address: composeDeliveryAddress(form),
  };
}

export function fromBillingAddress(data?: {
  address?: string | null;
  addressLine1?: string | null;
  addressLine2?: string | null;
  landmark?: string | null;
  city?: string | null;
  state?: string | null;
  postalCode?: string | null;
  country?: string | null;
} | null): DeliveryAddressForm {
  if (!data) return { ...EMPTY_DELIVERY_ADDRESS };
  return {
    addressLine1: data.addressLine1 || data.address || "",
    addressLine2: data.addressLine2 || "",
    landmark: data.landmark || "",
    city: data.city || "",
    state: data.state || "",
    postalCode: data.postalCode || "",
    country: data.country || "India",
  };
}

const field =
  "w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm outline-none focus:border-teal-600 dark:border-slate-700 dark:bg-slate-900";

export function DeliveryAddressFields({
  value,
  onChange,
  required = true,
}: {
  value: DeliveryAddressForm;
  onChange: (next: DeliveryAddressForm) => void;
  required?: boolean;
}) {
  const set = (key: keyof DeliveryAddressForm, next: string) => onChange({ ...value, [key]: next });
  return (
    <div className="grid gap-2 sm:grid-cols-2">
      <label className="block space-y-1 text-sm sm:col-span-2">
        <span className="font-medium">Shop / street address{required ? " (required for courier)" : ""}</span>
        <input
          required={required}
          value={value.addressLine1}
          onChange={(e) => set("addressLine1", e.target.value)}
          placeholder="Shop no, building, street"
          className={field}
        />
      </label>
      <label className="block space-y-1 text-sm">
        <span className="font-medium">Area / line 2</span>
        <input value={value.addressLine2} onChange={(e) => set("addressLine2", e.target.value)} className={field} />
      </label>
      <label className="block space-y-1 text-sm">
        <span className="font-medium">Landmark</span>
        <input value={value.landmark} onChange={(e) => set("landmark", e.target.value)} className={field} />
      </label>
      <label className="block space-y-1 text-sm">
        <span className="font-medium">City</span>
        <input required={required} value={value.city} onChange={(e) => set("city", e.target.value)} className={field} />
      </label>
      <label className="block space-y-1 text-sm">
        <span className="font-medium">State</span>
        <input required={required} value={value.state} onChange={(e) => set("state", e.target.value)} className={field} />
      </label>
      <label className="block space-y-1 text-sm">
        <span className="font-medium">PIN code</span>
        <input
          required={required}
          inputMode="numeric"
          maxLength={6}
          value={value.postalCode}
          onChange={(e) => set("postalCode", e.target.value.replace(/\D/g, "").slice(0, 6))}
          placeholder="6-digit PIN"
          className={field}
        />
      </label>
      <label className="block space-y-1 text-sm">
        <span className="font-medium">Country</span>
        <input value={value.country} onChange={(e) => set("country", e.target.value)} className={field} />
      </label>
    </div>
  );
}

export function DeliveryAddressEditor({
  currentAddress,
  saving,
  error,
  onSave,
}: {
  currentAddress?: string | null;
  saving: boolean;
  error?: string | null;
  onSave: (form: DeliveryAddressForm) => void;
}) {
  const [form, setForm] = useState<DeliveryAddressForm>(() => fromBillingAddress({ address: currentAddress }));
  const ready = isDeliveryAddressReady(form);
  return (
    <div className="space-y-2 rounded-xl border border-amber-200 bg-amber-50/70 p-3 dark:border-amber-900 dark:bg-amber-950/20">
      <p className="text-sm font-medium">Delivery address for courier</p>
      {currentAddress ? <p className="text-xs text-slate-600">{currentAddress}</p> : null}
      <DeliveryAddressFields value={form} onChange={setForm} />
      <button
        type="button"
        disabled={!ready || saving}
        onClick={() => onSave(form)}
        className="rounded-lg bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
      >
        {saving ? "Saving address…" : "Save delivery address"}
      </button>
      {error ? <p className="text-xs text-red-600">{error}</p> : null}
    </div>
  );
}
