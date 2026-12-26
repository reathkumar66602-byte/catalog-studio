import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import axios from "axios";
import { BadgeCheck, ShieldAlert } from "lucide-react";
import { useEffect, useMemo, useState, type FormEvent, type ReactNode } from "react";
import { Link } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { useI18n } from "../../i18n/LanguageProvider";
import { StoreLifecycleBanner } from "./StoreLifecycleBanner";
import { PlanReadOnlyBanner } from "../subscription/PlanReadOnlyBanner";
import { usePlanReadOnly } from "../subscription/usePlanReadOnly";
import { formatDateTime, storeHasPermission, type WholesaleCategory, type WholesaleStore } from "./wholesale";
import { FieldHintChips } from "./FieldHintChips";
import {
  INDIAN_STATES,
  citiesForState,
  isListedState,
  matchCityName,
  matchIndianState,
  stateFromGstin,
} from "./indiaLocations";
import { StorePlaceSearch } from "./StorePlaceSearch";
import {
  improvePolicySuggestions,
  storeFieldSuggestions,
  type StoreSuggestionField,
} from "./storeSuggestions";

type StoreForm = {
  storeName: string;
  gstin: string;
  description: string;
  city: string;
  state: string;
  addressLine: string;
  pincode: string;
  phone: string;
  email: string;
  gstPercent: string;
  bankAccountName: string;
  bankAccountNumber: string;
  bankName: string;
  bankIfsc: string;
  bankBranch: string;
  returnPolicyTitle: string;
  returnPolicyDescription: string;
  exchangePolicyTitle: string;
  exchangePolicyDescription: string;
  categoryIds: string[];
};

type GstLookup = {
  gstin: string;
  legalName?: string | null;
  tradeName?: string | null;
  storeName: string;
  status?: string | null;
};

const EMPTY_FORM: StoreForm = {
  storeName: "",
  gstin: "",
  description: "",
  city: "",
  state: "",
  addressLine: "",
  pincode: "",
  phone: "",
  email: "",
  gstPercent: "18",
  bankAccountName: "",
  bankAccountNumber: "",
  bankName: "",
  bankIfsc: "",
  bankBranch: "",
  returnPolicyTitle: "",
  returnPolicyDescription: "",
  exchangePolicyTitle: "",
  exchangePolicyDescription: "",
  categoryIds: [],
};

const inputClass =
  "w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-teal-600 focus:ring-2 focus:ring-teal-100 dark:border-slate-700 dark:bg-slate-900";

function Section({ title, hint, children }: { title: string; hint?: string; children: ReactNode }) {
  return (
    <section className="space-y-3 rounded-2xl border border-slate-100 bg-slate-50/70 p-4 dark:border-slate-800 dark:bg-slate-950/40">
      <div>
        <h2 className="text-sm font-semibold text-slate-900 dark:text-slate-100">{title}</h2>
        {hint && <p className="mt-0.5 text-xs text-slate-500">{hint}</p>}
      </div>
      {children}
    </section>
  );
}

export function SupplierStorePage() {
  const { t } = useI18n();
  const qc = useQueryClient();
  const planReadOnly = usePlanReadOnly();
  const [form, setForm] = useState<StoreForm>(EMPTY_FORM);
  const [saved, setSaved] = useState("");
  const [gstLookup, setGstLookup] = useState<GstLookup | null>(null);
  const [bankOtpChallengeId, setBankOtpChallengeId] = useState<string | null>(null);
  const [bankOtpCode, setBankOtpCode] = useState("");
  const [bankOtpHint, setBankOtpHint] = useState("");
  const [cityManual, setCityManual] = useState(false);
  const [stateManual, setStateManual] = useState(false);
  const [debouncedDrafts, setDebouncedDrafts] = useState({
    returnPolicyTitle: "",
    returnPolicyDescription: "",
    exchangePolicyTitle: "",
    exchangePolicyDescription: "",
    description: "",
  });

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedDrafts({
        returnPolicyTitle: form.returnPolicyTitle,
        returnPolicyDescription: form.returnPolicyDescription,
        exchangePolicyTitle: form.exchangePolicyTitle,
        exchangePolicyDescription: form.exchangePolicyDescription,
        description: form.description,
      });
    }, 350);
    return () => window.clearTimeout(timer);
  }, [
    form.returnPolicyTitle,
    form.returnPolicyDescription,
    form.exchangePolicyTitle,
    form.exchangePolicyDescription,
    form.description,
  ]);

  const categories = useQuery({
    queryKey: ["ws-categories"],
    queryFn: async () => (await api.get("/wholesale/categories")).data.data as WholesaleCategory[],
    staleTime: 60_000,
  });

  const store = useQuery({
    queryKey: ["ws-supplier-store"],
    queryFn: async () => ((await api.get("/wholesale/supplier/store")).data.data as WholesaleStore | undefined) ?? null,
    retry: false,
  });
  const [deleteConfirmName, setDeleteConfirmName] = useState("");
  const [showDeletePanel, setShowDeletePanel] = useState(false);

  const storeHttp = axios.isAxiosError(store.error) ? store.error.response?.status : undefined;
  const notSupplier = storeHttp === 403;
  const storePlanInactive = storeHttp === 402;
  const current = store.data;

  useEffect(() => {
    if (!current) return;
    const nextState = matchIndianState(current.state);
    setForm({
      storeName: current.storeName,
      gstin: current.gstin || "",
      description: current.description || "",
      city: matchCityName(nextState, current.city),
      state: nextState,
      addressLine: current.addressLine || "",
      pincode: current.pincode || "",
      phone: current.phone || "",
      email: current.email || "",
      gstPercent: String(current.gstPercent ?? 18),
      bankAccountName: current.bankAccountName || "",
      bankAccountNumber: current.bankAccountNumber || "",
      bankName: current.bankName || "",
      bankIfsc: current.bankIfsc || "",
      bankBranch: current.bankBranch || "",
      returnPolicyTitle: current.returnPolicyTitle || "",
      returnPolicyDescription: current.returnPolicyDescription || "",
      exchangePolicyTitle: current.exchangePolicyTitle || "",
      exchangePolicyDescription: current.exchangePolicyDescription || "",
      categoryIds: current.categories.map((c) => c.id),
    });
    setGstLookup(null);
    setBankOtpChallengeId(null);
    setBankOtpCode("");
    setBankOtpHint("");
    setStateManual(Boolean(nextState) && !isListedState(nextState));
    setCityManual(false);
  }, [current]);

  const lookupGst = useMutation({
    mutationFn: async (gstin: string) =>
      (await api.post("/wholesale/supplier/gst/lookup", { gstin })).data.data as GstLookup,
    onSuccess: (data) => {
      setGstLookup(data);
      setForm((f) => ({
        ...f,
        gstin: data.gstin,
        storeName: data.storeName,
        state: f.state || stateFromGstin(data.gstin),
      }));
      setSaved("");
    },
    onError: () => {
      setGstLookup(null);
      setForm((f) => ({ ...f, storeName: "" }));
    },
  });

  function bankChanged() {
    if (!current) return false;
    return (
      (form.bankAccountName || "") !== (current.bankAccountName || "") ||
      (form.bankAccountNumber || "") !== (current.bankAccountNumber || "") ||
      (form.bankName || "") !== (current.bankName || "") ||
      (form.bankIfsc || "") !== (current.bankIfsc || "") ||
      (form.bankBranch || "") !== (current.bankBranch || "")
    );
  }

  const requestBankOtp = useMutation({
    mutationFn: async () =>
      (
        await api.post("/wholesale/supplier/store/bank-otp", {
          bankAccountName: form.bankAccountName,
          bankAccountNumber: form.bankAccountNumber,
          bankName: form.bankName,
          bankIfsc: form.bankIfsc.toUpperCase(),
          bankBranch: form.bankBranch || undefined,
        })
      ).data.data as { challengeId: string; emailMasked?: string },
    onSuccess: (data) => {
      setBankOtpChallengeId(data.challengeId);
      setBankOtpHint(t("store.otpSent", { email: data.emailMasked || form.email }));
    },
  });

  const save = useMutation({
    mutationFn: async () => {
      if (current) {
        return (
          await api.put("/wholesale/supplier/store", {
            description: form.description,
            city: form.city,
            state: form.state,
            addressLine: form.addressLine,
            pincode: form.pincode,
            phone: form.phone,
            email: form.email,
            gstPercent: Number(form.gstPercent) || 18,
            bankAccountName: form.bankAccountName,
            bankAccountNumber: form.bankAccountNumber,
            bankName: form.bankName,
            bankIfsc: form.bankIfsc,
            bankBranch: form.bankBranch,
            bankOtpChallengeId: bankChanged() ? bankOtpChallengeId : undefined,
            bankOtpCode: bankChanged() ? bankOtpCode : undefined,
            returnPolicyTitle: form.returnPolicyTitle,
            returnPolicyDescription: form.returnPolicyDescription,
            exchangePolicyTitle: form.exchangePolicyTitle,
            exchangePolicyDescription: form.exchangePolicyDescription,
            categoryIds: form.categoryIds,
          })
        ).data;
      }
      return (
        await api.post("/wholesale/supplier/store", {
          gstin: form.gstin.trim().toUpperCase(),
          storeName: form.storeName,
          description: form.description,
          city: form.city,
          state: form.state,
          addressLine: form.addressLine || undefined,
          pincode: form.pincode || undefined,
          phone: form.phone,
          email: form.email,
          gstPercent: Number(form.gstPercent) || 18,
          categoryIds: form.categoryIds,
        })
      ).data;
    },
    onSuccess: async (result) => {
      setSaved(result?.message || t("store.saved"));
      await qc.invalidateQueries({ queryKey: ["ws-supplier-store"] });
    },
    onError: () => setSaved(""),
  });

  const requestDeletion = useMutation({
    mutationFn: async () =>
      (
        await api.post("/wholesale/supplier/store/deletion-request", {
          confirmStoreName: deleteConfirmName.trim(),
        })
      ).data.data as WholesaleStore,
    onSuccess: async () => {
      setShowDeletePanel(false);
      setDeleteConfirmName("");
      setSaved(t("store.deleteScheduled"));
      await qc.invalidateQueries({ queryKey: ["ws-supplier-store"] });
    },
  });

  function update<K extends keyof StoreForm>(key: K, value: StoreForm[K]) {
    setForm((f) => ({ ...f, [key]: value }));
  }

  function onGstinChange(value: string) {
    const gstin = value.toUpperCase();
    setGstLookup(null);
    setForm((f) => ({ ...f, gstin, storeName: "" }));
  }

  function verifyGst() {
    const gstin = form.gstin.trim().toUpperCase();
    if (gstin.length !== 15) return;
    lookupGst.mutate(gstin);
  }

  function toggleCategory(id: string) {
    setForm((f) => ({
      ...f,
      categoryIds: f.categoryIds.includes(id) ? f.categoryIds.filter((c) => c !== id) : [...f.categoryIds, id],
    }));
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    setSaved("");
    if (!current && !gstLookup?.storeName) {
      verifyGst();
      return;
    }
    save.mutate();
  }

  const suggestionCtx = useMemo(
    () => ({ storeName: form.storeName, city: form.city }),
    [form.storeName, form.city],
  );
  const cityOptions = citiesForState(form.state, form.city);
  const listedCity = cityOptions.some((city) => city.toLowerCase() === form.city.trim().toLowerCase());

  function suggestionChips(field: StoreSuggestionField, apply: (value: string) => void) {
    const draft =
      field === "returnPolicyTitle"
        ? debouncedDrafts.returnPolicyTitle
        : field === "returnPolicyDescription"
          ? debouncedDrafts.returnPolicyDescription
          : field === "exchangePolicyTitle"
            ? debouncedDrafts.exchangePolicyTitle
            : field === "exchangePolicyDescription"
              ? debouncedDrafts.exchangePolicyDescription
              : field === "description"
                ? debouncedDrafts.description
                : "";
    const improved = draft ? improvePolicySuggestions(field, draft, suggestionCtx) : [];
    const defaults = storeFieldSuggestions(field, suggestionCtx);
    return (
      <div className="space-y-2.5 pt-1">
        {improved.length > 0 && (
          <FieldHintChips
            label="Improved wording for what you typed"
            variant="improved"
            options={improved}
            onPick={apply}
          />
        )}
        <FieldHintChips
          label={improved.length > 0 ? `Default ${t("store.suggestions").toLowerCase()}` : t("store.suggestions")}
          options={defaults}
          onPick={apply}
        />
      </div>
    );
  }

  if (store.isLoading) return <p className="text-sm text-slate-500">{t("store.loading")}</p>;

  if (notSupplier || storePlanInactive) {
    return (
      <div className="mx-auto max-w-2xl space-y-3 rounded-2xl border border-amber-200 bg-amber-50 p-6 text-sm text-amber-950">
        <p className="flex items-center gap-2 text-base font-semibold">
          <ShieldAlert size={18} /> {storePlanInactive ? t("store.planInactiveTitle") : t("store.planRequiredTitle")}
        </p>
        <p>{storePlanInactive ? t("store.planInactiveBody") : t("store.planRequiredBody")}</p>
        {!storePlanInactive && (
          <Link to="/subscription" className="inline-block rounded-xl bg-teal-700 px-4 py-2 font-semibold text-white">
            {t("common.viewPlans")}
          </Link>
        )}
      </div>
    );
  }

  if (store.isError) return <p className="text-sm text-red-600">{apiErrorMessage(store.error)}</p>;

  if (current?.dataHidden) {
    return (
      <div className="mx-auto max-w-3xl space-y-5">
        <h1 className="text-2xl font-semibold">{t("store.titleMine")}</h1>
        <StoreLifecycleBanner store={current} />
      </div>
    );
  }

  const verified = current?.gstVerificationStatus === "VERIFIED";
  const storeNameLocked = Boolean(current) || Boolean(gstLookup?.storeName);
  const canCreate = Boolean(current) || Boolean(gstLookup?.storeName);
  const canDeleteStore = Boolean(current && (current.memberRole === "OWNER" || !current.memberRole) && current.status === "ACTIVE") && !planReadOnly;
  const canManageStore = !current || storeHasPermission(current, "STORE_MANAGE");
  const formDisabled = Boolean(current?.readOnly) || Boolean(current && !canManageStore) || planReadOnly;
  const detailsUnlocked = Boolean(current) || Boolean(gstLookup?.storeName);
  const createStep = !gstLookup?.storeName ? 1 : 3;

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div>
        <h1 className="text-2xl font-semibold">{current ? t("store.titleMine") : t("store.titleCreate")}</h1>
        <p className="text-sm text-slate-500">{current ? t("store.subMine") : t("store.subCreate")}</p>
      </div>

      {current && <StoreLifecycleBanner store={current} />}
      {current && planReadOnly && <PlanReadOnlyBanner />}

      {current && (
        <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-slate-200 bg-white p-4 text-sm dark:border-slate-800 dark:bg-slate-900">
          <span
            className={`inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-semibold ${
              verified ? "bg-teal-100 text-teal-800" : "bg-amber-100 text-amber-800"
            }`}
          >
            <BadgeCheck size={14} /> {t("store.gstLabel", { status: current.gstVerificationStatus || "PENDING" })}
          </span>
          <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-700">{current.status}</span>
          {current.gstLegalName && (
            <span className="text-slate-600">{t("store.registeredName", { name: current.gstLegalName })}</span>
          )}
          {current.gstVerifiedAt && (
            <span className="text-xs text-slate-400">{t("store.verifiedAt", { when: formatDateTime(current.gstVerifiedAt) })}</span>
          )}
          <span className="ml-auto text-slate-500">{t("store.liveProducts", { count: current.productCount })}</span>
        </div>
      )}

      {!current && (
        <ol className="grid gap-2 sm:grid-cols-3">
          {[
            { n: 1, label: t("store.stepGst") },
            { n: 2, label: t("store.stepVerify") },
            { n: 3, label: t("store.stepDetails") },
          ].map((step) => {
            const active = createStep >= step.n || (step.n === 2 && form.gstin.trim().length === 15);
            return (
              <li
                key={step.n}
                className={`rounded-2xl border px-3 py-3 text-sm ${
                  active
                    ? "border-teal-200 bg-teal-50 text-teal-950"
                    : "border-slate-200 bg-white text-slate-500 dark:border-slate-800 dark:bg-slate-900"
                }`}
              >
                <span className="mr-2 inline-flex h-6 w-6 items-center justify-center rounded-full bg-white text-xs font-semibold text-teal-800">
                  {step.n}
                </span>
                {step.label}
              </li>
            );
          })}
        </ol>
      )}

      <form onSubmit={submit} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <fieldset disabled={formDisabled} className="space-y-4 disabled:opacity-90">
          <Section title={t("store.sectionIdentity")}>
            <div className="grid gap-4 sm:grid-cols-2">
              <label className="space-y-1 text-sm sm:col-span-2">
                <span className="font-medium">
                  {t("store.gstin")}
                  {Boolean(current) && (
                    <span className="ml-2 text-xs font-normal text-slate-500">{t("store.locked")}</span>
                  )}
                </span>
                <div className="flex flex-col gap-2 sm:flex-row">
                  <input
                    required
                    minLength={15}
                    maxLength={15}
                    value={form.gstin}
                    disabled={Boolean(current)}
                    onChange={(e) => onGstinChange(e.target.value)}
                    onBlur={() => {
                      if (!current && form.gstin.trim().length === 15 && !gstLookup) verifyGst();
                    }}
                    placeholder="27AAPFU0939F1ZV"
                    className={`${inputClass} font-mono uppercase disabled:bg-slate-50 disabled:text-slate-500`}
                  />
                  {!current && (
                    <button
                      type="button"
                      onClick={verifyGst}
                      disabled={lookupGst.isPending || form.gstin.trim().length !== 15}
                      className="shrink-0 rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
                    >
                      {lookupGst.isPending ? t("store.verifying") : t("store.verifyGst")}
                    </button>
                  )}
                </div>
                {!current && form.gstin.trim().length > 0 && form.gstin.trim().length !== 15 && (
                  <div className="space-y-0.5 text-xs text-slate-500">
                    <p>{t("store.gstinHintShort")}</p>
                    <p>{t("store.gstinHintCount", { count: form.gstin.trim().length })}</p>
                  </div>
                )}
                {lookupGst.isError && (
                  <p className="text-xs text-red-600" role="alert">
                    {apiErrorMessage(lookupGst.error)}
                  </p>
                )}
                {gstLookup && (
                  <p className="text-xs text-teal-800">
                    {t("store.gstLabel", { status: gstLookup.status || "Active" })}
                    {gstLookup.tradeName
                      ? t("store.tradeName", { name: gstLookup.tradeName })
                      : gstLookup.legalName
                        ? t("store.legalName", { name: gstLookup.legalName })
                        : ""}
                  </p>
                )}
              </label>

              <label className="space-y-1 text-sm sm:col-span-2">
                <span className="font-medium">
                  {t("store.storeName")}
                  {storeNameLocked && (
                    <span className="ml-2 text-xs font-normal text-slate-500">{t("store.locked")}</span>
                  )}
                </span>
                <input
                  required={detailsUnlocked}
                  maxLength={160}
                  value={form.storeName}
                  disabled
                  readOnly
                  placeholder={current ? undefined : t("store.storeNamePlaceholder")}
                  className={`${inputClass} disabled:bg-slate-50 disabled:text-slate-600`}
                />
                {!current && (
                  <p className="text-xs text-slate-500">
                    {storeNameLocked ? t("store.storeNameLocked") : t("store.storeNamePending")}
                  </p>
                )}
              </label>
            </div>
          </Section>

          {detailsUnlocked && (
            <>
              <Section title={t("store.sectionAddress")} hint={t("store.addressHint")}>
                <div className="grid gap-4 sm:grid-cols-2">
                  <StorePlaceSearch
                    disabled={formDisabled}
                    hint={t("store.searchAddressHint")}
                    fillingHint={t("store.addressFilling")}
                    onFilled={(next) => {
                      const resolvedState = matchIndianState(next.state) || form.state;
                      const resolvedCity = matchCityName(resolvedState, next.city) || form.city;
                      setForm((f) => ({
                        ...f,
                        addressLine: next.addressLine || f.addressLine,
                        city: resolvedCity || f.city,
                        state: resolvedState || f.state,
                        pincode: next.pincode || f.pincode,
                      }));
                      setStateManual(Boolean(resolvedState) && !isListedState(resolvedState));
                      const nextCities = citiesForState(resolvedState, resolvedCity);
                      const matchedListed = nextCities.some(
                        (c) => c.toLowerCase() === resolvedCity.trim().toLowerCase(),
                      );
                      setCityManual(Boolean(resolvedCity) && !matchedListed);
                    }}
                  />
                  <label className="space-y-1 text-sm sm:col-span-2">
                    <span className="font-medium">{t("store.invoiceAddress")}</span>
                    <input
                      value={form.addressLine}
                      onChange={(e) => update("addressLine", e.target.value)}
                      placeholder="Shop / house no., street, locality for tax invoice"
                      className={inputClass}
                    />
                  </label>
                  <label className="space-y-1 text-sm">
                    <span className="font-medium">{t("common.state")}</span>
                    {stateManual ? (
                      <input
                        required
                        value={form.state}
                        onChange={(e) => update("state", e.target.value)}
                        className={inputClass}
                      />
                    ) : (
                      <select
                        required
                        value={isListedState(form.state) ? matchIndianState(form.state) : ""}
                        onChange={(e) => {
                          if (e.target.value === "__manual__") {
                            setStateManual(true);
                            return;
                          }
                          setStateManual(false);
                          setCityManual(false);
                          setForm((f) => ({ ...f, state: e.target.value, city: "" }));
                        }}
                        className={inputClass}
                      >
                        <option value="">{t("store.selectState")}</option>
                        {INDIAN_STATES.map((state) => (
                          <option key={state} value={state}>
                            {state}
                          </option>
                        ))}
                        <option value="__manual__">{t("store.typeManually")}</option>
                      </select>
                    )}
                    {stateManual && (
                      <button type="button" className="text-xs font-medium text-teal-800" onClick={() => setStateManual(false)}>
                        {t("store.useDropdown")}
                      </button>
                    )}
                  </label>
                  <label className="space-y-1 text-sm">
                    <span className="font-medium">{t("common.city")}</span>
                    {cityManual || (form.city && !listedCity) ? (
                      <input
                        required
                        value={form.city}
                        onChange={(e) => update("city", e.target.value)}
                        className={inputClass}
                      />
                    ) : (
                      <select
                        required
                        value={listedCity ? form.city : ""}
                        onChange={(e) => {
                          if (e.target.value === "__manual__") {
                            setCityManual(true);
                            return;
                          }
                          setCityManual(false);
                          update("city", e.target.value);
                        }}
                        className={inputClass}
                      >
                        <option value="">{t("store.selectCity")}</option>
                        {cityOptions.map((city) => (
                          <option key={city} value={city}>
                            {city}
                          </option>
                        ))}
                        <option value="__manual__">{t("store.typeManually")}</option>
                      </select>
                    )}
                    {(cityManual || (form.city && !listedCity)) && (
                      <button type="button" className="text-xs font-medium text-teal-800" onClick={() => setCityManual(false)}>
                        {t("store.useDropdown")}
                      </button>
                    )}
                  </label>
                  <label className="space-y-1 text-sm">
                    <span className="font-medium">{t("store.pin")}</span>
                    <input
                      value={form.pincode}
                      inputMode="numeric"
                      maxLength={6}
                      placeholder="6-digit PIN"
                      onChange={(e) => update("pincode", e.target.value.replace(/\D/g, "").slice(0, 6))}
                      className={inputClass}
                    />
                  </label>
                </div>
              </Section>

              <Section title={t("store.sectionContact")}>
                <div className="grid gap-4 sm:grid-cols-2">
                  <label className="space-y-1 text-sm">
                    <span className="font-medium">{t("common.phone")}</span>
                    <input
                      required
                      type="tel"
                      value={form.phone}
                      onChange={(e) => update("phone", e.target.value)}
                      placeholder="9876543210"
                      className={inputClass}
                    />
                  </label>
                  <label className="space-y-1 text-sm">
                    <span className="font-medium">{t("common.email")}</span>
                    <input required type="email" value={form.email} onChange={(e) => update("email", e.target.value)} className={inputClass} />
                  </label>
                  <label className="space-y-1 text-sm sm:col-span-2">
                    <span className="font-medium">{t("store.gstPercent")}</span>
                    <input
                      required
                      type="number"
                      min={0}
                      max={100}
                      step="0.01"
                      value={form.gstPercent}
                      onChange={(e) => update("gstPercent", e.target.value)}
                      className={inputClass}
                    />
                    {suggestionChips("gstPercent", (value) => update("gstPercent", value))}
                  </label>
                </div>
              </Section>

              {current && (
                <>
                  <Section title={t("store.sectionBank")} hint={t("store.bankNote")}>
                    <p className="text-sm text-slate-600">
                      {t("security.storeNote")}{" "}
                      <Link to="/settings/security" className="font-medium text-teal-800 underline">
                        {t("security.open")}
                      </Link>
                    </p>
                    <div className="grid gap-4 sm:grid-cols-2">
                      <label className="space-y-1 text-sm">
                        <span className="font-medium">{t("store.accountName")}</span>
                        <input value={form.bankAccountName} onChange={(e) => update("bankAccountName", e.target.value)} className={inputClass} />
                      </label>
                      <label className="space-y-1 text-sm">
                        <span className="font-medium">{t("store.accountNumber")}</span>
                        <input value={form.bankAccountNumber} onChange={(e) => update("bankAccountNumber", e.target.value)} className={inputClass} />
                      </label>
                      <label className="space-y-1 text-sm">
                        <span className="font-medium">{t("store.bank")}</span>
                        <input value={form.bankName} onChange={(e) => update("bankName", e.target.value)} className={inputClass} />
                      </label>
                      <label className="space-y-1 text-sm">
                        <span className="font-medium">{t("store.ifsc")}</span>
                        <input
                          value={form.bankIfsc}
                          onChange={(e) => update("bankIfsc", e.target.value.toUpperCase())}
                          className={`${inputClass} font-mono uppercase`}
                        />
                      </label>
                      <label className="space-y-1 text-sm sm:col-span-2">
                        <span className="font-medium">{t("store.branch")}</span>
                        <input value={form.bankBranch} onChange={(e) => update("bankBranch", e.target.value)} className={inputClass} />
                      </label>
                    </div>
                    {bankChanged() && (
                      <div className="space-y-2 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm">
                        <p className="font-semibold text-amber-950">{t("store.otpRequired")}</p>
                        <div className="flex flex-wrap gap-2">
                          <button
                            type="button"
                            disabled={requestBankOtp.isPending}
                            onClick={() => requestBankOtp.mutate()}
                            className="rounded-lg border border-teal-700 px-3 py-1.5 text-xs font-semibold text-teal-800"
                          >
                            {requestBankOtp.isPending ? t("store.otpSending") : t("store.otpSend")}
                          </button>
                          <input
                            value={bankOtpCode}
                            onChange={(e) => setBankOtpCode(e.target.value)}
                            placeholder={t("store.otpPlaceholder")}
                            className={`${inputClass} max-w-[10rem]`}
                          />
                        </div>
                        {bankOtpHint && <p className="text-xs text-teal-800">{bankOtpHint}</p>}
                        {requestBankOtp.isError && <p className="text-xs text-red-600">{apiErrorMessage(requestBankOtp.error)}</p>}
                      </div>
                    )}
                  </Section>

                  <Section title={t("store.sectionPolicies")} hint={t("store.policiesHint")}>
                    <label className="block space-y-1 text-sm">
                      <span className="font-medium">{t("store.returnTitle")}</span>
                      <input value={form.returnPolicyTitle} onChange={(e) => update("returnPolicyTitle", e.target.value)} className={inputClass} />
                      {suggestionChips("returnPolicyTitle", (value) => update("returnPolicyTitle", value))}
                    </label>
                    <label className="block space-y-1 text-sm">
                      <span className="font-medium">{t("store.returnDesc")}</span>
                      <textarea
                        rows={3}
                        value={form.returnPolicyDescription}
                        onChange={(e) => update("returnPolicyDescription", e.target.value)}
                        className={inputClass}
                      />
                      {suggestionChips("returnPolicyDescription", (value) => update("returnPolicyDescription", value))}
                    </label>
                    <label className="block space-y-1 text-sm">
                      <span className="font-medium">{t("store.exchangeTitle")}</span>
                      <input value={form.exchangePolicyTitle} onChange={(e) => update("exchangePolicyTitle", e.target.value)} className={inputClass} />
                      {suggestionChips("exchangePolicyTitle", (value) => update("exchangePolicyTitle", value))}
                    </label>
                    <label className="block space-y-1 text-sm">
                      <span className="font-medium">{t("store.exchangeDesc")}</span>
                      <textarea
                        rows={3}
                        value={form.exchangePolicyDescription}
                        onChange={(e) => update("exchangePolicyDescription", e.target.value)}
                        className={inputClass}
                      />
                      {suggestionChips("exchangePolicyDescription", (value) => update("exchangePolicyDescription", value))}
                    </label>
                  </Section>
                </>
              )}

              <Section title={t("store.about")}>
                <textarea
                  rows={3}
                  maxLength={4000}
                  value={form.description}
                  onChange={(e) => update("description", e.target.value)}
                  className={inputClass}
                />
                {suggestionChips("description", (value) => update("description", value))}
              </Section>

              <fieldset className="space-y-2">
                <legend className="text-sm font-medium">{t("store.categories")}</legend>
                <div className="flex flex-wrap gap-2">
                  {(categories.data || []).map((category) => {
                    const active = form.categoryIds.includes(category.id);
                    return (
                      <button
                        key={category.id}
                        type="button"
                        onClick={() => toggleCategory(category.id)}
                        aria-pressed={active}
                        className={`rounded-full border px-3 py-1.5 text-sm ${
                          active
                            ? "border-teal-700 bg-teal-700 text-white"
                            : "border-slate-200 bg-white text-slate-700 hover:border-teal-300 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
                        }`}
                      >
                        {category.name}
                      </button>
                    );
                  })}
                </div>
              </fieldset>
            </>
          )}
        </fieldset>

        {save.isError && (
          <p className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700" role="alert">
            {apiErrorMessage(save.error)}
          </p>
        )}
        {saved && <p className="text-sm text-teal-800">{saved}</p>}

        <div className="flex flex-wrap items-center gap-3">
          <button
            type="submit"
            disabled={
              formDisabled ||
              save.isPending ||
              lookupGst.isPending ||
              (detailsUnlocked && form.categoryIds.length === 0) ||
              (!current && !canCreate)
            }
            className="rounded-xl bg-teal-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-teal-800 disabled:opacity-50"
          >
            {save.isPending
              ? current
                ? t("common.saving")
                : t("store.creating")
              : current
                ? t("store.saveChanges")
                : t("store.create")}
          </button>
          {!current && !canCreate && <span className="text-xs text-slate-500">{t("store.verifyFirst")}</span>}
          {detailsUnlocked && form.categoryIds.length === 0 && <span className="text-xs text-slate-500">{t("store.selectCategory")}</span>}
          {current && storeHasPermission(current, "PRODUCT_READ") && (
            <Link to="/supplier/inventory" className="text-sm font-medium text-teal-700 hover:underline">
              {t("store.manageInventory")}
            </Link>
          )}
          {current && storeHasPermission(current, "TEAM_MANAGE") && (
            <Link to="/supplier/team" className="text-sm font-medium text-teal-700 hover:underline">
              {t("store.team")}
            </Link>
          )}
          {current && !canManageStore && <span className="text-xs text-slate-500">{t("store.roleViewOnly")}</span>}
        </div>
      </form>

      {canDeleteStore && (
        <div className="rounded-2xl border border-red-200 bg-red-50/70 p-5 dark:border-red-900 dark:bg-red-950/30">
          <h2 className="text-sm font-semibold text-red-900 dark:text-red-100">{t("store.deleteTitle")}</h2>
          {!showDeletePanel ? (
            <button
              type="button"
              onClick={() => setShowDeletePanel(true)}
              className="mt-3 rounded-xl border border-red-700 px-4 py-2 text-sm font-semibold text-red-800 hover:bg-red-100"
            >
              {t("store.deleteBtn")}
            </button>
          ) : (
            <div className="mt-3 space-y-3">
              <label className="block text-sm text-red-900 dark:text-red-100">
                {t("store.deleteConfirm", { name: current?.storeName || "" })}
                <input
                  value={deleteConfirmName}
                  onChange={(e) => setDeleteConfirmName(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-red-300 bg-white px-3 py-2 text-sm dark:border-red-800 dark:bg-slate-950"
                />
              </label>
              {requestDeletion.isError && (
                <p className="text-sm text-red-700">{apiErrorMessage(requestDeletion.error)}</p>
              )}
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  disabled={
                    requestDeletion.isPending ||
                    deleteConfirmName.trim().toLowerCase() !== (current?.storeName || "").toLowerCase()
                  }
                  onClick={() => requestDeletion.mutate()}
                  className="rounded-xl bg-red-700 px-4 py-2 text-sm font-semibold text-white hover:bg-red-800 disabled:opacity-50"
                >
                  {requestDeletion.isPending ? t("store.deleteScheduling") : t("store.deleteConfirmBtn")}
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setShowDeletePanel(false);
                    setDeleteConfirmName("");
                  }}
                  className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold"
                >
                  {t("store.cancel")}
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
