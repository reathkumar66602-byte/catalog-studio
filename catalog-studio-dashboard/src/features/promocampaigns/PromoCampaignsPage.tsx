import { useEffect, useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ChevronDown, Megaphone } from "lucide-react";
import { apiErrorMessage } from "../../api/client";
import { openCashfreeCheckout } from "../subscription/cashfreeCheckout";
import { promoCampaignApi } from "./api";
import type {
  AudienceBand,
  AudienceTargeting,
  InterestCategory,
  PromoCampaign,
  PromoChannel,
  PromoUpsert,
  RegistrationSort,
} from "./types";

const KINDS = [
  ["PRODUCT_PROMOTION", "Promote a product"],
  ["STORE_FLAT_DISCOUNT", "Store discount / offer"],
  ["NEWLY_LAUNCH_PRODUCT", "New product launch"],
  ["SEASONAL_OFFER", "Festival / seasonal offer"],
  ["STORE_PROMOTION", "Promote my store"],
  ["SPECIAL_OFFER", "Special offer"],
  ["GENERAL_ANNOUNCEMENT", "General announcement"],
  ["CUSTOM_PROMO", "Other / custom"],
  ["SUPPLIER_PRODUCT", "Supplier product"],
  ["NEW_SUPPLIER", "New supplier"],
  ["NEW_COMPANY", "New company"],
  ["CATEGORY_ELECTRONICS", "Electronics category"],
  ["CATEGORY_GENERAL", "General category"],
  ["FESTIVAL_SEASONAL", "Festival / seasonal"],
] as const;

const MAX_IMAGES = 10;
const BANDS: AudienceBand[] = ["100", "500", "1000", "10000", "100000", "CUSTOM", "MAX"];

function inr(value?: number | null) {
  return `₹${Number(value || 0).toLocaleString("en-IN", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
}

function iso(value: string) {
  return value ? new Date(value).toISOString() : undefined;
}

function flattenInterests(tree: InterestCategory[], depth = 0): Array<InterestCategory & { depth: number }> {
  return tree.flatMap((item) => [
    { ...item, depth },
    ...flattenInterests(item.children || [], depth + 1),
  ]);
}

function statusTone(status: string) {
  if (status.includes("REJECT") || status.includes("EXPIRED") || status === "CANCELLED") return "text-amber-700";
  if (["COMPLETED", "PAID", "SCHEDULED"].includes(status)) return "text-emerald-700";
  if (status === "CHANGES_REQUESTED") return "text-blue-700";
  return "text-slate-700";
}

function isHttpUrl(value: string) {
  if (!value.trim()) return true;
  try {
    const url = new URL(value.trim());
    return url.protocol === "http:" || url.protocol === "https:";
  } catch {
    return false;
  }
}

type FieldErrors = Partial<Record<string, string>>;

export function PromoCampaignsPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [tab, setTab] = useState<"create" | "mine">("create");
  const [kind, setKind] = useState("PRODUCT_PROMOTION");
  const [channels, setChannels] = useState<PromoChannel[]>([]);
  const [name, setName] = useState("");
  const [objective, setObjective] = useState("");
  const [description, setDescription] = useState("");
  const [promotionalTitle, setPromotionalTitle] = useState("");
  const [shortDescription, setShortDescription] = useState("");
  const [ctaText, setCtaText] = useState("Shop now");
  const [landingPageUrl, setLandingPageUrl] = useState("");
  const [couponCode, setCouponCode] = useState("");
  const [discountDetails, setDiscountDetails] = useState("");
  const [startAt, setStartAt] = useState("");
  const [endAt, setEndAt] = useState("");
  const [timezone] = useState("Asia/Kolkata");
  const [intervalClass] = useState("SAME_DAY");
  const [recurrenceCount] = useState(1);
  const [accountTypes, setAccountTypes] = useState<string[]>(["ALL"]);
  const [interestIds, setInterestIds] = useState<number[]>([]);
  const [interestMatchMode, setInterestMatchMode] = useState<"OR" | "AND">("OR");
  const [selectedStates, setSelectedStates] = useState<string[]>([]);
  const [selectedCities, setSelectedCities] = useState<string[]>([]);
  const [countries] = useState("India");
  const [registrationSort, setRegistrationSort] = useState<RegistrationSort>("ALL");
  const [midJoinDate, setMidJoinDate] = useState("");
  const [registeredFrom, setRegisteredFrom] = useState("");
  const [registeredTo, setRegisteredTo] = useState("");
  const [audienceBand, setAudienceBand] = useState<AudienceBand>("500");
  const [recipientLimit, setRecipientLimit] = useState(500);
  const [files, setFiles] = useState<File[]>([]);
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [touchedSubmit, setTouchedSubmit] = useState(false);
  const [showMoreAudience, setShowMoreAudience] = useState(false);
  const [showMoreOffer, setShowMoreOffer] = useState(false);

  const capabilities = useQuery({
    queryKey: ["promo-capabilities"],
    queryFn: promoCampaignApi.capabilities,
  });
  const interests = useQuery({
    queryKey: ["interests"],
    queryFn: promoCampaignApi.interests,
  });
  const geoStates = useQuery({
    queryKey: ["geo-states", "IN"],
    queryFn: () => promoCampaignApi.geoStates("IN"),
  });
  const geoCities = useQuery({
    queryKey: ["geo-cities", selectedStates],
    queryFn: () =>
      promoCampaignApi.geoCities(
        selectedStates.length ? { states: selectedStates } : undefined,
      ),
  });
  const list = useQuery({
    queryKey: ["promo-campaigns"],
    queryFn: promoCampaignApi.listMine,
  });
  const interestOptions = useMemo(() => flattenInterests(interests.data || []), [interests.data]);
  const cityOptions = useMemo(() => geoCities.data || [], [geoCities.data]);
  const readyChannels = useMemo(
    () => new Set(capabilities.data?.channels.filter((item) => item.status === "READY").map((item) => item.channel)),
    [capabilities.data],
  );

  useEffect(() => {
    const allowed = new Set(cityOptions.map((city) => city.name));
    setSelectedCities((prev) => {
      const next = prev.filter((city) => allowed.has(city));
      return next.length === prev.length ? prev : next;
    });
  }, [cityOptions]);

  const targeting = useMemo<AudienceTargeting>(() => ({
    audienceBand,
    recipientLimit: audienceBand === "CUSTOM" ? recipientLimit : undefined,
    accountTypes,
    registeredFrom: iso(registeredFrom),
    registeredTo: iso(registeredTo),
    registrationSort,
    midJoinDate: registrationSort === "MID_FROM_DATE" ? midJoinDate || undefined : undefined,
    states: selectedStates,
    cities: selectedCities,
    countries: countries ? [countries] : [],
    interestIds,
    interestMatchMode,
    channels,
  }), [
    accountTypes, audienceBand, channels, countries, interestIds, interestMatchMode, midJoinDate,
    recipientLimit, registeredFrom, registeredTo, registrationSort, selectedCities, selectedStates,
  ]);

  const quote = useQuery({
    queryKey: ["promo-quote", channels, audienceBand, intervalClass, recurrenceCount],
    enabled: channels.length > 0,
    queryFn: () => promoCampaignApi.quote({ channels, audienceBand, recurrenceCount, intervalClass }),
  });

  const preview = useMutation({
    mutationFn: () => promoCampaignApi.previewAudience(targeting),
    onError: (err) => setError(apiErrorMessage(err, "Could not preview audience")),
  });

  function payload(submit: boolean): PromoUpsert {
    return {
      kind,
      name: name.trim() || promotionalTitle.trim() || "My campaign",
      objective: objective.trim(),
      description: description.trim(),
      promotionalTitle: promotionalTitle.trim(),
      shortDescription: shortDescription.trim(),
      ctaText: ctaText.trim(),
      landingPageUrl: landingPageUrl.trim(),
      couponCode: couponCode.trim(),
      discountDetails: discountDetails.trim(),
      startAt: iso(startAt),
      endAt: iso(endAt),
      timezone,
      recurrenceCount,
      intervalClass,
      ...targeting,
      channels,
      audienceBand,
      submit,
    };
  }

  function validateForm(): FieldErrors {
    const next: FieldErrors = {};
    if (!channels.length) next.channels = "Please choose how to send (Email is available).";
    if (!promotionalTitle.trim() && !name.trim()) next.promotionalTitle = "Write a short title for your offer.";
    if (!description.trim()) next.description = "Write a short message about your offer.";
    if (description.trim().length > 0 && description.trim().length < 10) {
      next.description = "Please add a little more detail.";
    }
    if (!isHttpUrl(landingPageUrl)) next.landingPageUrl = "Link should start with https://";
    if (audienceBand === "CUSTOM" && (!recipientLimit || recipientLimit < 1)) {
      next.recipientLimit = "Enter how many people to reach.";
    }
    if (startAt && endAt && new Date(endAt) <= new Date(startAt)) {
      next.endAt = "End date must be after start date.";
    }
    if (registrationSort === "MID_FROM_DATE" && !midJoinDate) {
      next.midJoinDate = "Pick a mid-audience start date on the calendar.";
    }
    if (registeredFrom && registeredTo && registeredTo < registeredFrom) {
      next.registeredTo = "Joined until must be on or after joined from.";
    }
    if (files.length > MAX_IMAGES) next.files = `You can upload up to ${MAX_IMAGES} photos.`;
    return next;
  }

  const create = useMutation({
    mutationFn: async () => {
      const hasFiles = files.length > 0;
      let row = await promoCampaignApi.create(payload(!hasFiles));
      if (hasFiles) {
        for (const file of files) row = await promoCampaignApi.uploadImage(row.id, file);
        row = await promoCampaignApi.submit(row.id);
      }
      return row;
    },
    onSuccess: (row) => {
      queryClient.invalidateQueries({ queryKey: ["promo-campaigns"] });
      navigate(`/promo-campaigns/${row.id}`);
    },
    onError: (err) => setError(apiErrorMessage(err, "Could not create campaign")),
  });

  const pay = useMutation({
    mutationFn: async (row: PromoCampaign) => {
      if (!row.payment?.paymentSessionId) throw new Error("Payment session is not ready yet");
      await openCashfreeCheckout(row.payment.paymentSessionId, "production");
    },
    onError: (err) => setError(err instanceof Error ? err.message : "Could not open payment"),
  });

  function onSubmit() {
    setTouchedSubmit(true);
    setError("");
    const next = validateForm();
    setFieldErrors(next);
    if (Object.keys(next).length) {
      setError("Please fill the required fields marked in red.");
      return;
    }
    create.mutate();
  }

  function onPickFiles(list: FileList | null) {
    const picked = Array.from(list || []);
    setFiles((current) => [...current, ...picked].slice(0, MAX_IMAGES));
  }

  function removeFile(index: number) {
    setFiles((current) => current.filter((_, i) => i !== index));
  }

  const showErr = (key: string) => (touchedSubmit ? fieldErrors[key] : undefined);

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <header>
        <h1 className="text-2xl font-semibold text-slate-900">Campaigns</h1>
        <p className="mt-1 text-sm text-slate-600">Tell customers about your offer. We will review it, then you pay and we send it.</p>
      </header>

      <div className="flex gap-2 border-b border-slate-200">
        {([["create", "Create new"], ["mine", "My campaigns"]] as const).map(([value, label]) => (
          <button
            key={value}
            type="button"
            onClick={() => setTab(value)}
            className={`border-b-2 px-4 py-2 text-sm font-semibold ${tab === value ? "border-teal-700 text-teal-800" : "border-transparent text-slate-500"}`}
          >
            {label}
          </button>
        ))}
      </div>

      {tab === "create" ? (
        <div className="space-y-4">
          <Card title="1. How should we send it?">
            <div className="grid gap-3 sm:grid-cols-3">
              {(capabilities.data?.channels || []).map((item) => {
                const ready = item.status === "READY";
                const selected = channels.includes(item.channel);
                const label = item.channel === "EMAIL" ? "Email" : item.channel === "WHATSAPP" ? "WhatsApp" : "SMS";
                return (
                  <button
                    key={item.channel}
                    type="button"
                    disabled={!ready}
                    onClick={() => setChannels((current) =>
                      selected ? current.filter((value) => value !== item.channel) : [...current, item.channel])}
                    className={`rounded-2xl border p-4 text-left ${ready ? "" : "cursor-not-allowed bg-slate-50 opacity-60"} ${selected ? "border-teal-600 bg-teal-50" : "border-slate-200"}`}
                  >
                    <p className="font-semibold text-slate-900">{label}</p>
                    <p className={`mt-1 text-xs font-semibold ${ready ? "text-emerald-700" : "text-amber-700"}`}>
                      {ready ? "Available" : "Coming soon"}
                    </p>
                    <p className="mt-1 text-xs text-slate-500">{item.note}</p>
                  </button>
                );
              })}
            </div>
            {showErr("channels") && <p className="mt-2 text-sm text-rose-700">{showErr("channels")}</p>}
            {!capabilities.isLoading && readyChannels.size === 0 && (
              <p className="mt-2 text-sm text-amber-700">Sending is temporarily unavailable. Please try again later.</p>
            )}
          </Card>

          <Card title="2. What is your offer?">
            <div className="space-y-4">
              <SimpleField label="What type of offer is this?" error={showErr("kind")}>
                <select className={box(showErr("kind"))} value={kind} onChange={(e) => setKind(e.target.value)}>
                  {KINDS.map(([value, label]) => (
                    <option key={value} value={value}>{label}</option>
                  ))}
                </select>
              </SimpleField>

              <SimpleField label="Offer title" required hint="Example: Flat 20% off on kurtis" error={showErr("promotionalTitle")}>
                <input
                  className={box(showErr("promotionalTitle"))}
                  value={promotionalTitle}
                  onChange={(e) => setPromotionalTitle(e.target.value)}
                  maxLength={240}
                  placeholder="Flat 20% off this weekend"
                />
              </SimpleField>

              <SimpleField label="Message to customers" required hint="Explain the offer in simple words." error={showErr("description")}>
                <textarea
                  className={`min-h-28 ${box(showErr("description"))}`}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  maxLength={4000}
                  placeholder="Hello! This weekend enjoy 20% off on selected items. Offer valid till Sunday."
                />
              </SimpleField>

              <SimpleField label="Button text" hint="What customers tap. Example: Shop now">
                <input className={box()} value={ctaText} onChange={(e) => setCtaText(e.target.value)} maxLength={120} placeholder="Shop now" />
              </SimpleField>

              <SimpleField
                label="Photos (optional)"
                hint={`Add product or offer photos if you have them. Up to ${MAX_IMAGES}. Not required.`}
                error={showErr("files")}
              >
                <input
                  type="file"
                  accept="image/*"
                  multiple
                  className="block w-full text-sm"
                  onChange={(e) => {
                    onPickFiles(e.target.files);
                    e.target.value = "";
                  }}
                />
                {files.length > 0 && (
                  <ul className="mt-3 space-y-2">
                    {files.map((file, index) => (
                      <li key={`${file.name}-${index}`} className="flex items-center justify-between rounded-xl bg-slate-50 px-3 py-2 text-sm">
                        <span className="truncate pr-3">{file.name}</span>
                        <button type="button" className="shrink-0 text-rose-700" onClick={() => removeFile(index)}>Remove</button>
                      </li>
                    ))}
                  </ul>
                )}
                <p className="mt-1 text-xs text-slate-500">{files.length}/{MAX_IMAGES} selected</p>
              </SimpleField>

              <button
                type="button"
                onClick={() => setShowMoreOffer((v) => !v)}
                className="flex items-center gap-2 text-sm font-semibold text-teal-800"
              >
                More offer details
                <ChevronDown className={`h-4 w-4 transition ${showMoreOffer ? "rotate-180" : ""}`} />
              </button>
              {showMoreOffer && (
                <div className="grid gap-4 rounded-2xl border border-slate-100 bg-slate-50 p-4 sm:grid-cols-2">
                  <SimpleField label="Internal name" hint="Only you see this">
                    <input className={box()} value={name} onChange={(e) => setName(e.target.value)} maxLength={200} placeholder="Weekend kurtis push" />
                  </SimpleField>
                  <SimpleField label="Goal (optional)">
                    <input className={box()} value={objective} onChange={(e) => setObjective(e.target.value)} maxLength={120} placeholder="More weekend orders" />
                  </SimpleField>
                  <SimpleField label="Website / product link" error={showErr("landingPageUrl")}>
                    <input className={box(showErr("landingPageUrl"))} value={landingPageUrl} onChange={(e) => setLandingPageUrl(e.target.value)} placeholder="https://..." />
                  </SimpleField>
                  <SimpleField label="Coupon code">
                    <input className={box()} value={couponCode} onChange={(e) => setCouponCode(e.target.value)} placeholder="SUMMER20" />
                  </SimpleField>
                  <SimpleField label="Discount details">
                    <input className={box()} value={discountDetails} onChange={(e) => setDiscountDetails(e.target.value)} placeholder="20% off above ₹999" />
                  </SimpleField>
                  <SimpleField label="Short summary">
                    <input className={box()} value={shortDescription} onChange={(e) => setShortDescription(e.target.value)} maxLength={500} placeholder="Weekend deal on new arrivals" />
                  </SimpleField>
                  <SimpleField label="Start date">
                    <input className={box()} type="datetime-local" value={startAt} onChange={(e) => setStartAt(e.target.value)} />
                  </SimpleField>
                  <SimpleField label="End date" error={showErr("endAt")}>
                    <input className={box(showErr("endAt"))} type="datetime-local" value={endAt} onChange={(e) => setEndAt(e.target.value)} />
                  </SimpleField>
                </div>
              )}
            </div>
          </Card>

          <Card title="3. Who should receive it?">
            <div className="space-y-4">
              <SimpleField label="How many people?" required>
                <select className={box()} value={audienceBand} onChange={(e) => setAudienceBand(e.target.value as AudienceBand)}>
                  <option value="100">About 100</option>
                  <option value="500">About 500</option>
                  <option value="1000">About 1,000</option>
                  <option value="10000">About 10,000</option>
                  <option value="100000">About 1,00,000</option>
                  <option value="CUSTOM">I will enter a number</option>
                  <option value="MAX">As many as possible</option>
                </select>
              </SimpleField>
              {audienceBand === "CUSTOM" && (
                <SimpleField label="Exact number" required error={showErr("recipientLimit")}>
                  <input
                    className={box(showErr("recipientLimit"))}
                    type="number"
                    min={1}
                    value={recipientLimit}
                    onChange={(e) => setRecipientLimit(Math.max(1, Number(e.target.value) || 1))}
                  />
                </SimpleField>
              )}

              <div>
                <p className="mb-2 text-sm font-medium text-slate-800">Who?</p>
                <div className="flex flex-wrap gap-3">
                  {[
                    ["ALL", "Everyone"],
                    ["SELLERS", "Sellers only"],
                    ["CUSTOMERS", "Buyers only"],
                  ].map(([value, label]) => (
                    <label key={value} className="inline-flex items-center gap-2 rounded-full border border-slate-200 bg-white px-3 py-1.5 text-sm">
                      <input
                        type="radio"
                        name="accountType"
                        checked={accountTypes.length === 1 && accountTypes[0] === value}
                        onChange={() => setAccountTypes([value])}
                      />
                      {label}
                    </label>
                  ))}
                </div>
              </div>

              <button
                type="button"
                onClick={() => setShowMoreAudience((v) => !v)}
                className="flex items-center gap-2 text-sm font-semibold text-teal-800"
              >
                Optional filters (state, interest, city)
                <ChevronDown className={`h-4 w-4 transition ${showMoreAudience ? "rotate-180" : ""}`} />
              </button>

              {showMoreAudience && (
                <div className="space-y-4 rounded-2xl border border-slate-100 bg-slate-50 p-4">
                  <SimpleField label="Interests" hint="Tick one or more. Leave none selected to reach everyone.">
                    <div className="max-h-56 space-y-0.5 overflow-y-auto rounded-xl border border-slate-200 bg-white p-2">
                      {interestOptions.length === 0 && (
                        <p className="px-2 py-2 text-sm text-slate-500">No interest categories available.</p>
                      )}
                      {interestOptions.map((item) => {
                        const checked = interestIds.includes(item.id);
                        return (
                          <label
                            key={item.uuid}
                            className="flex cursor-pointer items-center gap-2 rounded-lg px-2 py-1.5 text-sm hover:bg-slate-50"
                            style={{ paddingLeft: `${0.5 + item.depth * 1.1}rem` }}
                          >
                            <input
                              type="checkbox"
                              className="h-4 w-4 accent-teal-700"
                              checked={checked}
                              onChange={() =>
                                setInterestIds((prev) =>
                                  checked ? prev.filter((id) => id !== item.id) : [...prev, item.id],
                                )
                              }
                            />
                            <span className={item.depth === 0 ? "font-semibold text-slate-800" : "text-slate-700"}>
                              {item.name}
                            </span>
                          </label>
                        );
                      })}
                    </div>
                    <p className="mt-1.5 text-xs text-slate-500">
                      {interestIds.length === 0
                        ? "No interests selected — everyone can be targeted."
                        : `${interestIds.length} interest${interestIds.length === 1 ? "" : "s"} selected`}
                    </p>
                  </SimpleField>
                  <SimpleField label="Interest rule" hint="Any = wider reach. All = stricter match.">
                    <select className={box()} value={interestMatchMode} onChange={(e) => setInterestMatchMode(e.target.value as "OR" | "AND")}>
                      <option value="OR">Match any interest</option>
                      <option value="AND">Match all interests</option>
                    </select>
                  </SimpleField>
                  <SimpleField label="States" hint="Select one or more. Leave none to include all states.">
                    <div className="max-h-48 space-y-0.5 overflow-y-auto rounded-xl border border-slate-200 bg-white p-2">
                      {(geoStates.data || []).length === 0 && (
                        <p className="px-2 py-2 text-sm text-slate-500">
                          {geoStates.isLoading ? "Loading states…" : "No states available."}
                        </p>
                      )}
                      {(geoStates.data || []).map((state) => {
                        const checked = selectedStates.includes(state.name);
                        return (
                          <label
                            key={state.id}
                            className="flex cursor-pointer items-center gap-2 rounded-lg px-2 py-1.5 text-sm hover:bg-slate-50"
                          >
                            <input
                              type="checkbox"
                              className="h-4 w-4 accent-teal-700"
                              checked={checked}
                              onChange={() =>
                                setSelectedStates((prev) =>
                                  checked ? prev.filter((name) => name !== state.name) : [...prev, state.name],
                                )
                              }
                            />
                            <span className="text-slate-700">{state.name}</span>
                          </label>
                        );
                      })}
                    </div>
                    <p className="mt-1.5 text-xs text-slate-500">
                      {selectedStates.length === 0
                        ? "No states selected — all states included."
                        : `${selectedStates.length} state${selectedStates.length === 1 ? "" : "s"} selected`}
                    </p>
                  </SimpleField>
                  <SimpleField
                    label="Cities"
                    hint={
                      selectedStates.length
                        ? "Cities for the selected states. Multi-select."
                        : "Pick states first to narrow cities, or select from all cities."
                    }
                  >
                    <div className="max-h-48 space-y-0.5 overflow-y-auto rounded-xl border border-slate-200 bg-white p-2">
                      {cityOptions.length === 0 && (
                        <p className="px-2 py-2 text-sm text-slate-500">
                          {geoCities.isLoading ? "Loading cities…" : "No cities available."}
                        </p>
                      )}
                      {cityOptions.map((city) => {
                        const checked = selectedCities.includes(city.name);
                        return (
                          <label
                            key={city.id}
                            className="flex cursor-pointer items-center gap-2 rounded-lg px-2 py-1.5 text-sm hover:bg-slate-50"
                          >
                            <input
                              type="checkbox"
                              className="h-4 w-4 accent-teal-700"
                              checked={checked}
                              onChange={() =>
                                setSelectedCities((prev) =>
                                  checked ? prev.filter((name) => name !== city.name) : [...prev, city.name],
                                )
                              }
                            />
                            <span className="text-slate-700">
                              {city.name}
                              {!selectedStates.length ? (
                                <span className="ml-1 text-xs text-slate-400">({city.stateName})</span>
                              ) : null}
                            </span>
                          </label>
                        );
                      })}
                    </div>
                    <p className="mt-1.5 text-xs text-slate-500">
                      {selectedCities.length === 0
                        ? "No cities selected — all cities included."
                        : `${selectedCities.length} cit${selectedCities.length === 1 ? "y" : "ies"} selected`}
                    </p>
                  </SimpleField>
                </div>
              )}

              <div className="space-y-4">
                <div className="grid gap-4 sm:grid-cols-2">
                  <SimpleField
                    label="Customer joined from"
                    hint="Calendar start: only customers who registered on/after this date."
                  >
                    <input className={box()} type="date" value={registeredFrom} onChange={(e) => setRegisteredFrom(e.target.value)} />
                  </SimpleField>
                  <SimpleField
                    label="Customer joined until"
                    hint="Calendar end: only customers who registered on/before this date."
                  >
                    <input className={box()} type="date" value={registeredTo} onChange={(e) => setRegisteredTo(e.target.value)} />
                  </SimpleField>
                </div>
                <p className="text-xs text-slate-500">
                  Tip: leave both empty to include all join dates. If your date window has fewer people than the audience size
                  (e.g. 100 of 500), we automatically add random other customers to fill the remaining slots.
                </p>

                <SimpleField label="Who to pick first" hint="Controls order inside the selected audience size.">
                  <div className="flex flex-wrap gap-2">
                    {([
                      ["ALL", "All (random mix)"],
                      ["ASCENDING", "Ascending — recent join first"],
                      ["DESCENDING", "Descending — oldest join first"],
                      ["MID_FROM_DATE", "Mid audience — start from calendar date"],
                    ] as const).map(([value, label]) => (
                      <label
                        key={value}
                        className="inline-flex items-center gap-2 rounded-full border border-slate-200 bg-white px-3 py-1.5 text-sm"
                      >
                        <input
                          type="radio"
                          name="registrationSort"
                          checked={registrationSort === value}
                          onChange={() => setRegistrationSort(value)}
                        />
                        {label}
                      </label>
                    ))}
                  </div>
                </SimpleField>

                {registrationSort === "MID_FROM_DATE" && (
                  <SimpleField
                    label="Mid audience start date"
                    hint="Start picking from customers who joined on/after this date, then fill older/random if needed."
                  >
                    <input
                      className={box()}
                      type="date"
                      value={midJoinDate}
                      onChange={(e) => setMidJoinDate(e.target.value)}
                      required
                    />
                  </SimpleField>
                )}
              </div>

              <button
                type="button"
                disabled={!channels.length || preview.isPending || (registrationSort === "MID_FROM_DATE" && !midJoinDate)}
                onClick={() => {
                  setError("");
                  preview.mutate();
                }}
                className="rounded-xl border border-teal-700 px-4 py-2 text-sm font-semibold text-teal-800 disabled:opacity-50"
              >
                {preview.isPending ? "Checking…" : "Check audience size"}
              </button>
              {!channels.length && (
                <p className="text-xs text-amber-700">Choose Email / WhatsApp / SMS above before checking audience size.</p>
              )}
              {preview.data && (
                <div className="space-y-3 rounded-2xl bg-teal-50 p-4 text-sm">
                  <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                    <Metric label="Audience size (band)" value={preview.data.requested} />
                    <Metric label="Matched filters" value={preview.data.preferredMatched ?? preview.data.eligible} />
                    <Metric label="Random fill" value={preview.data.randomFill ?? 0} />
                    <Metric label="Will send to" value={preview.data.uniqueCount} />
                  </div>
                  {preview.data.note && <p className="text-xs text-teal-900">{preview.data.note}</p>}
                </div>
              )}
            </div>
          </Card>

          <Card title="4. Price & submit">
            {channels.length === 0 && <p className="text-sm text-slate-500">Choose a send option above to see price.</p>}
            {quote.isLoading && <p className="text-sm text-slate-500">Calculating price…</p>}
            {quote.data && (
              <div className="mb-4 rounded-2xl bg-slate-50 p-4">
                <p className="text-sm text-slate-600">Estimated total</p>
                <p className="text-2xl font-semibold text-slate-900">{inr(quote.data.payableInr)}</p>
                <p className="mt-1 text-xs text-slate-500">
                  Band {quote.data.audienceBand} · {quote.data.channels.join(", ")} · delivery {inr(quote.data.platformCostInr)}
                  {" + "}profit {inr(quote.data.profitInr)}
                  {" + "}fee {inr(quote.data.platformFeeInr)}
                  {" + "}GST {inr(quote.data.gstInr)}.
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  Price is based on audience band + channel rate card (not on filter matches). You pay after admin approval.
                </p>
                {quote.data.audienceBand === "CUSTOM" && Number(quote.data.payableInr) < 100 && (
                  <p className="mt-2 text-xs text-amber-700">
                    ₹64-range totals usually mean CUSTOM email pricing (~₹49 base), not the 500 band. Confirm audience size above.
                  </p>
                )}
              </div>
            )}
            <button
              type="button"
              disabled={create.isPending}
              onClick={onSubmit}
              className="w-full rounded-2xl bg-teal-700 px-5 py-3 text-sm font-semibold text-white disabled:opacity-50 sm:w-auto"
            >
              {create.isPending ? "Submitting…" : "Submit for approval"}
            </button>
            {error && <p className="mt-3 text-sm text-rose-700">{error}</p>}
          </Card>
        </div>
      ) : (
        <section className="space-y-3">
          {list.isLoading && <p className="text-sm text-slate-500">Loading…</p>}
          {list.data?.length === 0 && (
            <p className="rounded-2xl border border-dashed p-6 text-sm text-slate-500">No campaigns yet. Create your first offer above.</p>
          )}
          {list.data?.map((row) => (
            <div key={row.id} className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-slate-200 bg-white p-4">
              <div className="flex items-start gap-3">
                <div className="mt-0.5 rounded-xl bg-teal-50 p-2 text-teal-800"><Megaphone className="h-4 w-4" /></div>
                <div>
                  <Link to={`/promo-campaigns/${row.id}`} className="font-semibold text-teal-800 hover:underline">
                    {row.promotionalTitle || row.name || row.kind.replaceAll("_", " ")}
                  </Link>
                  <p className={`text-xs font-semibold ${statusTone(row.status)}`}>{row.status.replaceAll("_", " ")}</p>
                  <p className="mt-1 line-clamp-1 text-sm text-slate-600">{row.description}</p>
                </div>
              </div>
              <div className="text-right text-sm">
                <p className="font-semibold">{inr(row.payableInr)}</p>
                <p className="text-xs text-slate-500">{row.channels.join(", ")} · {row.audienceBand}</p>
                {row.status === "APPROVED_AWAITING_PAYMENT" && row.payment?.paymentSessionId && (
                  <button type="button" onClick={() => pay.mutate(row)} className="mt-2 rounded-lg bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white">
                    Pay now
                  </button>
                )}
              </div>
            </div>
          ))}
          {error && <p className="text-sm text-rose-700">{error}</p>}
        </section>
      )}
    </div>
  );
}

function Card({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-sm">
      <h2 className="mb-4 text-base font-semibold text-slate-900">{title}</h2>
      {children}
    </section>
  );
}

function box(error?: string) {
  return `w-full rounded-xl border bg-white px-3 py-2.5 ${error ? "border-rose-400" : "border-slate-200"}`;
}

function SimpleField({
  label,
  children,
  hint,
  error,
  required,
}: {
  label: string;
  children: React.ReactNode;
  hint?: string;
  error?: string;
  required?: boolean;
}) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-sm font-medium text-slate-800">
        {label}
        {required ? <span className="text-rose-600"> *</span> : null}
      </span>
      {children}
      {hint && !error ? <span className="mt-1.5 block text-xs leading-relaxed text-slate-500">{hint}</span> : null}
      {error ? <span className="mt-1.5 block text-xs text-rose-700">{error}</span> : null}
    </label>
  );
}

function Metric({ label, value }: { label: string; value: React.ReactNode }) {
  return (
    <div>
      <p className="text-xs text-slate-500">{label}</p>
      <p className="font-semibold text-slate-900">{value}</p>
    </div>
  );
}
