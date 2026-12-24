import { useEffect, useMemo, useState } from "react";
import { useLocation } from "react-router-dom";
import {
  calculateMeeshoProfit,
  convertCostUnit,
  formatCostUnitLabel,
  inrExact,
  MEESHO_CATEGORIES,
  type CostUnit,
} from "./meeshoMath";
import { useI18n } from "../../i18n/LanguageProvider";

export function MeeshoCalculatorPage() {
  const [categoryId, setCategoryId] = useState<(typeof MEESHO_CATEGORIES)[number]["id"]>("sarees");
  const [sellingPrice, setSellingPrice] = useState(280);
  const [productCost, setProductCost] = useState(200);
  const [gstOnProduct, setGstOnProduct] = useState(5);
  const [commissionPct, setCommissionPct] = useState(0);
  const [shipping, setShipping] = useState(65);
  const [packing, setPacking] = useState(5);
  const [returnValue, setReturnValue] = useState(20);
  const [returnUnit, setReturnUnit] = useState<CostUnit>("PERCENT");
  const [rtoValue, setRtoValue] = useState(10);
  const [rtoUnit, setRtoUnit] = useState<CostUnit>("PERCENT");
  const [ads, setAds] = useState(0);
  const [gstRegistered, setGstRegistered] = useState(false);
  const [dailyUnits, setDailyUnits] = useState(100);
  const [categoryOpen, setCategoryOpen] = useState(false);
  const [categoryQuery, setCategoryQuery] = useState("");

  const category = MEESHO_CATEGORIES.find((item) => item.id === categoryId) ?? MEESHO_CATEGORIES[0];
  const filtered = MEESHO_CATEGORIES.filter((item) =>
    item.label.toLowerCase().includes(categoryQuery.trim().toLowerCase()),
  );

  const result = useMemo(
    () =>
      calculateMeeshoProfit({
        sellingPrice,
        productCost,
        gstOnProduct,
        commissionPct,
        shipping,
        packing,
        returnValue,
        returnUnit,
        rtoValue,
        rtoUnit,
        ads,
        gstRegistered,
        dailyUnits,
      }),
    [
      sellingPrice,
      productCost,
      gstOnProduct,
      commissionPct,
      shipping,
      packing,
      returnValue,
      returnUnit,
      rtoValue,
      rtoUnit,
      ads,
      gstRegistered,
      dailyUnits,
    ],
  );

  function pickCategory(id: (typeof MEESHO_CATEGORIES)[number]["id"]) {
    const next = MEESHO_CATEGORIES.find((item) => item.id === id);
    if (!next) return;
    setCategoryId(next.id);
    setShipping(next.shipping);
    setCommissionPct(next.commission);
    setCategoryOpen(false);
    setCategoryQuery("");
  }

  function changeReturnUnit(next: CostUnit) {
    setReturnValue((current) => convertCostUnit(current, returnUnit, next, sellingPrice));
    setReturnUnit(next);
  }

  function changeRtoUnit(next: CostUnit) {
    setRtoValue((current) => convertCostUnit(current, rtoUnit, next, packing));
    setRtoUnit(next);
  }

  const profitPositive = result.profit >= 0;
  const publicPage = useLocation().pathname === "/calculator";
  const { t } = useI18n();

  return (
    <div
      className={
        publicPage
          ? "bg-[#fbf7f2] px-4 py-8 md:px-8 md:py-10"
          : "-m-4 min-h-full bg-[#fbf7f2] px-4 py-8 md:-m-8 md:px-8 md:py-10"
      }
    >
      <div className="mx-auto max-w-5xl">
        <div className="max-w-2xl">
          <h1 className="text-3xl font-semibold tracking-tight text-slate-900 md:text-4xl">
            {publicPage ? "Meesho profit calculator" : t("calc.title")}
          </h1>
          <p className="mt-3 text-sm leading-relaxed text-slate-600 md:text-base">{t("calc.sub")}</p>
        </div>

        <div className="mt-8 grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_340px]">
          <form className="space-y-4" onSubmit={(event) => event.preventDefault()}>
            <label className="block text-sm font-semibold text-slate-800">
              {t("calc.category")}
              <div className="relative mt-1.5">
                <button
                  type="button"
                  onClick={() => setCategoryOpen((open) => !open)}
                  className="flex w-full items-center justify-between rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-left text-sm text-slate-700"
                >
                  <span>{category.label}</span>
                  <span className="text-slate-400">▾</span>
                </button>
                {categoryOpen && (
                  <div className="absolute z-20 mt-1 w-full overflow-hidden rounded-xl border border-slate-200 bg-white shadow-lg">
                    <input
                      autoFocus
                      value={categoryQuery}
                      onChange={(event) => setCategoryQuery(event.target.value)}
                      placeholder={t("calc.searchCat")}
                      className="w-full border-b border-slate-100 px-3 py-2 text-sm outline-none"
                    />
                    <ul className="max-h-56 overflow-auto py-1">
                      {filtered.map((item) => (
                        <li key={item.id}>
                          <button
                            type="button"
                            onClick={() => pickCategory(item.id)}
                            className="block w-full px-3 py-2 text-left text-sm hover:bg-slate-50"
                          >
                            {item.label}
                            <span className="ml-2 text-xs text-slate-400">{t("calc.shippingShort", { amount: item.shipping })}</span>
                          </button>
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            </label>

            <Field label={t("calc.selling")} value={sellingPrice} onChange={setSellingPrice} />
            <Field label={t("calc.cost")} value={productCost} onChange={setProductCost} />

            <div className="grid gap-4 sm:grid-cols-2">
              <label className="block text-sm font-semibold text-slate-800">
                {t("calc.gstPct")}
                <select
                  value={gstOnProduct}
                  onChange={(event) => setGstOnProduct(Number(event.target.value))}
                  className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm"
                >
                  <option value={0}>0%</option>
                  <option value={5}>5%</option>
                  <option value={12}>12%</option>
                  <option value={18}>18%</option>
                  <option value={28}>28%</option>
                </select>
              </label>
              <Field label={t("calc.commission")} value={commissionPct} onChange={setCommissionPct} step="0.1" />
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <Field label={t("calc.shipping")} value={shipping} onChange={setShipping} />
              <Field label={t("calc.packing")} value={packing} onChange={setPacking} />
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <UnitField
                label={t("calc.return")}
                value={returnValue}
                unit={returnUnit}
                onChange={setReturnValue}
                onUnitChange={changeReturnUnit}
                unitPctLabel={t("calc.unitPct")}
                unitInrLabel={t("calc.unitInr")}
                hint={
                  returnUnit === "PERCENT"
                    ? t("calc.returnHintPct")
                    : t("calc.returnHintInr")
                }
              />
              <UnitField
                label={t("calc.rto")}
                value={rtoValue}
                unit={rtoUnit}
                onChange={setRtoValue}
                onUnitChange={changeRtoUnit}
                unitPctLabel={t("calc.unitPct")}
                unitInrLabel={t("calc.unitInr")}
                hint={rtoUnit === "PERCENT" ? t("calc.rtoHintPct") : t("calc.rtoHintInr")}
              />
            </div>

            <Field label={t("calc.ads")} value={ads} onChange={setAds} />

            <label className="flex items-start gap-3 rounded-xl py-1 text-sm text-slate-700">
              <span>
                <span className="font-semibold text-slate-900">{t("calc.gstReg")}</span>
                <span className="mt-0.5 block text-xs text-slate-500">{t("calc.gstRegHint")}</span>
              </span>
              <input
                type="checkbox"
                checked={gstRegistered}
                onChange={(event) => setGstRegistered(event.target.checked)}
                className="mt-1 h-4 w-4 accent-teal-700"
              />
            </label>

            <Field label={t("calc.daily")} value={dailyUnits} onChange={setDailyUnits} />
            <p className="text-xs text-slate-500">{t("calc.monthly", { units: result.monthlyUnits })}</p>
          </form>

          <div className="space-y-4">
            <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
              <div className="border-b border-dashed border-slate-200 px-5 py-4">
                <p className="text-[11px] font-semibold tracking-[0.18em] text-slate-400">{t("calc.estimate")}</p>
              </div>
              <dl className="space-y-3 px-5 py-4 text-sm">
                <Row label={t("calc.sellingRow")} value={inrExact(sellingPrice)} />
                <Row label={`${t("calc.commission")} (${commissionPct}%)`} value={money(result.commission)} negative={result.commission > 0} />
                <Row label={t("calc.ads")} value={money(result.ads)} negative={result.ads > 0} />
                <Row label={`${t("calc.gstPct")} (${gstOnProduct}%)`} value={money(result.gst)} negative />
                <Row
                  label={`${t("calc.return")} (${formatCostUnitLabel(returnValue, returnUnit)})`}
                  value={money(result.returns)}
                  negative
                />
                <Row label={t("calc.costRow")} value={money(productCost)} negative />
                <Row label={t("calc.packing")} value={money(packing)} negative />
                <Row
                  label={`${t("calc.rto")} (${formatCostUnitLabel(rtoValue, rtoUnit)})`}
                  value={money(result.rtoReturn)}
                  negative
                />
                {gstRegistered && <Row label={t("calc.itc")} value={`+ ${inrExact(result.gst)}`} positive />}
              </dl>
              <div className="border-t border-dashed border-slate-200 px-5 py-4">
                <div className="flex items-center justify-between text-sm font-semibold">
                  <span>{t("calc.profit")}</span>
                  <span className={profitPositive ? "text-emerald-600" : "text-rose-600"}>
                    {inrExact(result.profit)} ({result.margin}%)
                  </span>
                </div>
                <div className="mt-3 flex items-center justify-between text-sm">
                  <span className="text-slate-500">{t("calc.buyer")}</span>
                  <span className="font-medium text-slate-900">{inrExact(result.buyerPrice)}</span>
                </div>
                <p className="mt-1 text-xs text-slate-400">{t("calc.buyerHint")}</p>
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <p className="text-[11px] font-semibold tracking-[0.18em] text-slate-400">
                {t("calc.ifSell", { units: result.monthlyUnits })}
              </p>
              <div className="mt-4 grid grid-cols-2 gap-3">
                <div className="rounded-xl bg-slate-50 px-4 py-3">
                  <p className="text-xs text-slate-500">{t("calc.monthlyRev")}</p>
                  <p className="mt-1 text-xl font-semibold text-slate-900">{inrExact(result.monthlyRevenue)}</p>
                </div>
                <div className="rounded-xl bg-emerald-50 px-4 py-3">
                  <p className="text-xs text-slate-500">{t("calc.monthlyProfit")}</p>
                  <p className={`mt-1 text-xl font-semibold ${profitPositive ? "text-emerald-700" : "text-rose-600"}`}>
                    {inrExact(result.monthlyProfit)}
                  </p>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

function Field({
  label,
  value,
  onChange,
  step = "1",
}: {
  label: string;
  value: number;
  onChange: (value: number) => void;
  step?: string;
}) {
  const [focused, setFocused] = useState(false);
  const [draft, setDraft] = useState(() => (value === 0 ? "" : formatStep(value, step)));

  useEffect(() => {
    if (!focused) {
      setDraft(value === 0 ? "" : formatStep(value, step));
    }
  }, [value, focused, step]);

  function commit(raw: string) {
    const trimmed = raw.trim();
    if (trimmed === "" || trimmed === ".") {
      onChange(0);
      return;
    }
    const next = Number(trimmed);
    onChange(Number.isFinite(next) && next >= 0 ? next : 0);
  }

  return (
    <label className="block text-sm font-semibold text-slate-800">
      {label}
      <input
        type="text"
        inputMode="decimal"
        autoComplete="off"
        value={draft}
        onFocus={(event) => {
          setFocused(true);
          if (draft === "" || draft === "0" || draft === "0.0" || value === 0) {
            setDraft("");
          } else {
            event.currentTarget.select();
          }
        }}
        onChange={(event) => {
          const raw = event.target.value.replace(",", ".");
          if (raw === "" || /^\d*\.?\d*$/.test(raw)) {
            setDraft(raw);
            commit(raw);
          }
        }}
        onBlur={() => {
          setFocused(false);
          commit(draft);
          if (draft.trim() === "") {
            setDraft("");
          }
        }}
        className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-teal-600"
      />
    </label>
  );
}

function UnitField({
  label,
  value,
  unit,
  onChange,
  onUnitChange,
  unitPctLabel,
  unitInrLabel,
  hint,
}: {
  label: string;
  value: number;
  unit: CostUnit;
  onChange: (value: number) => void;
  onUnitChange: (unit: CostUnit) => void;
  unitPctLabel: string;
  unitInrLabel: string;
  hint: string;
}) {
  const step = "0.1";
  const [focused, setFocused] = useState(false);
  const [draft, setDraft] = useState(() => (value === 0 ? "" : formatStep(value, step)));

  useEffect(() => {
    if (!focused) {
      setDraft(value === 0 ? "" : formatStep(value, step));
    }
  }, [value, focused, step]);

  function commit(raw: string) {
    const trimmed = raw.trim();
    if (trimmed === "" || trimmed === ".") {
      onChange(0);
      return;
    }
    const next = Number(trimmed);
    onChange(Number.isFinite(next) && next >= 0 ? next : 0);
  }

  return (
    <div className="block text-sm font-semibold text-slate-800">
      <div className="flex items-center justify-between gap-2">
        <span>{label}</span>
        <div
          className="inline-flex rounded-lg border border-slate-200 bg-slate-50 p-0.5"
          role="group"
          aria-label={label}
        >
          <UnitToggle
            active={unit === "PERCENT"}
            onClick={() => onUnitChange("PERCENT")}
            label={unitPctLabel}
          />
          <UnitToggle
            active={unit === "FIXED"}
            onClick={() => onUnitChange("FIXED")}
            label={unitInrLabel}
          />
        </div>
      </div>
      <div className="relative mt-1.5">
        <input
          type="text"
          inputMode="decimal"
          autoComplete="off"
          value={draft}
          aria-label={label}
          onFocus={(event) => {
            setFocused(true);
            if (draft === "" || draft === "0" || draft === "0.0" || value === 0) {
              setDraft("");
            } else {
              event.currentTarget.select();
            }
          }}
          onChange={(event) => {
            const raw = event.target.value.replace(",", ".");
            if (raw === "" || /^\d*\.?\d*$/.test(raw)) {
              setDraft(raw);
              commit(raw);
            }
          }}
          onBlur={() => {
            setFocused(false);
            commit(draft);
            if (draft.trim() === "") {
              setDraft("");
            }
          }}
          className="w-full rounded-xl border border-slate-200 bg-white py-2.5 pl-3 pr-12 text-sm outline-none focus:border-teal-600"
        />
        <span className="pointer-events-none absolute inset-y-0 right-3 flex items-center text-xs font-medium text-slate-400">
          {unit === "PERCENT" ? unitPctLabel : unitInrLabel}
        </span>
      </div>
      <p className="mt-1 text-xs font-normal leading-4 text-slate-500">{hint}</p>
    </div>
  );
}

function UnitToggle({
  active,
  onClick,
  label,
}: {
  active: boolean;
  onClick: () => void;
  label: string;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-pressed={active}
      className={
        active
          ? "rounded-md bg-white px-2.5 py-1 text-xs font-semibold text-teal-800 shadow-sm"
          : "rounded-md px-2.5 py-1 text-xs font-medium text-slate-500 hover:text-slate-700"
      }
    >
      {label}
    </button>
  );
}

function formatStep(value: number, step: string) {
  const safe = Number.isFinite(value) ? value : 0;
  return step.includes(".") ? String(safe) : String(Math.round(safe));
}

function Row({
  label,
  value,
  negative,
  positive,
}: {
  label: string;
  value: string;
  negative?: boolean;
  positive?: boolean;
}) {
  return (
    <div className="flex items-center justify-between gap-4">
      <dt className="text-slate-500">{label}</dt>
      <dd className={negative ? "text-slate-700" : positive ? "text-emerald-600" : "font-medium text-slate-900"}>
        {negative ? `− ${value}` : value}
      </dd>
    </div>
  );
}

function money(value: number) {
  return inrExact(value);
}
