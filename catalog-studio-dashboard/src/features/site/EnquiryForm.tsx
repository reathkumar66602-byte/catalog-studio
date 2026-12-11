import { useState, type FormEvent } from "react";
import { CheckCircle2, Clock, Send, ShieldCheck } from "lucide-react";
import { api, apiErrorMessage } from "../../api/client";
import { useSite } from "./useSite";
import { useI18n } from "../../i18n/LanguageProvider";

type EnquiryFields = {
  name: string;
  email: string;
  phone: string;
  storeName: string;
  subject: string;
  message: string;
};

type EnquiryErrors = Partial<Record<keyof EnquiryFields, string>>;
type Translate = (key: string, vars?: Record<string, string | number>) => string;

const EMPTY: EnquiryFields = {
  name: "",
  email: "",
  phone: "",
  storeName: "",
  subject: "",
  message: "",
};

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;
const NAME_PATTERN = /^[\p{L}][\p{L} .'-]{1,119}$/u;
const PHONE_PATTERN = /^(\+91[\s-]?|91[\s-]?|0)?[6-9]\d{9}$/;

export function EnquiryForm({ id = "enquiry" }: { id?: string }) {
  const site = useSite();
  const { t } = useI18n();
  const [status, setStatus] = useState<"idle" | "saving" | "ok" | "error">("idle");
  const [message, setMessage] = useState("");
  const [values, setValues] = useState<EnquiryFields>({
    ...EMPTY,
  });
  const [errors, setErrors] = useState<EnquiryErrors>({});

  if (!site.enquiry.enabled) {
    return (
      <div id={id} className="rounded-3xl border border-slate-200 bg-white p-6">
        <h2 className="text-xl font-semibold">{t("enq.paused")}</h2>
        <p className="mt-2 text-sm text-slate-600">
          {t("enq.emailInstead", { email: site.support.email })}
        </p>
      </div>
    );
  }

  function setField<K extends keyof EnquiryFields>(key: K, value: EnquiryFields[K]) {
    setValues((current) => ({ ...current, [key]: value }));
    if (errors[key]) {
      setErrors((current) => {
        const next = { ...current };
        delete next[key];
        return next;
      });
    }
  }

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const nextErrors = validateEnquiry(values, t);
    setErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) {
      setStatus("error");
      setMessage(t("enq.fix"));
      return;
    }
    setStatus("saving");
    setMessage("");
    try {
      const { data } = await api.post("/site/enquiries", {
        name: values.name.trim(),
        email: values.email.trim(),
        phone: values.phone.trim() || undefined,
        storeName: values.storeName.trim() || undefined,
        subject: values.subject.trim(),
        message: values.message.trim(),
      });
      setStatus("ok");
      setMessage(data.data?.message || site.enquiry.successMessage || t("enq.thanks"));
      setValues({ ...EMPTY });
      setErrors({});
    } catch (err) {
      const fieldErrors = apiFieldErrors(err);
      if (Object.keys(fieldErrors).length > 0) {
        setErrors(fieldErrors);
        setStatus("error");
        setMessage(t("enq.fix"));
        return;
      }
      setStatus("error");
      setMessage(apiErrorMessage(err, t("enq.fail")));
    }
  }

  return (
    <div
      id={id}
      className="overflow-hidden rounded-3xl border border-slate-200/90 bg-white shadow-[0_24px_60px_-28px_rgba(15,23,42,0.2)] lg:grid lg:grid-cols-12"
    >
      <div className="flex flex-col justify-between bg-gradient-to-br from-[#07111f] via-slate-900 to-teal-950 p-7 text-white md:p-9 lg:col-span-5">
        <div>
          <span className="inline-flex items-center gap-1.5 rounded-full border border-teal-400/25 bg-teal-400/10 px-3 py-1 text-[11px] font-semibold uppercase tracking-[0.18em] text-teal-300">
            Seller Support
          </span>
          <h2 className="mt-4 text-2xl font-bold tracking-tight text-white md:text-3xl">{t("enq.title")}</h2>
          <p className="mt-3 text-sm leading-relaxed text-slate-300">{t("enq.intro")}</p>

          <div className="mt-7 space-y-3">
            <div className="flex items-start gap-3 rounded-2xl border border-white/10 bg-white/[0.04] p-3.5">
              <CheckCircle2 size={18} className="mt-0.5 shrink-0 text-teal-400" />
              <div>
                <p className="text-sm font-semibold text-white">Marketplace Onboarding</p>
                <p className="mt-0.5 text-xs text-slate-400">
                  Flipkart, Meesho &amp; Amazon label crop, margin &amp; extension setup.
                </p>
              </div>
            </div>
            <div className="flex items-start gap-3 rounded-2xl border border-white/10 bg-white/[0.04] p-3.5">
              <CheckCircle2 size={18} className="mt-0.5 shrink-0 text-teal-400" />
              <div>
                <p className="text-sm font-semibold text-white">OMS, Inventory &amp; AI Studio</p>
                <p className="mt-0.5 text-xs text-slate-400">
                  Order sync, stock tracking, AI shoots &amp; automated catalog workflows.
                </p>
              </div>
            </div>
            <div className="flex items-start gap-3 rounded-2xl border border-white/10 bg-white/[0.04] p-3.5">
              <CheckCircle2 size={18} className="mt-0.5 shrink-0 text-teal-400" />
              <div>
                <p className="text-sm font-semibold text-white">Wholesale &amp; GST Billing</p>
                <p className="mt-0.5 text-xs text-slate-400">
                  Live supplier catalog booking, coupons &amp; GST invoice assistance.
                </p>
              </div>
            </div>
          </div>
        </div>

        <div className="mt-8 space-y-2 border-t border-white/10 pt-5 text-xs text-slate-300">
          <p className="flex items-center gap-2">
            <Clock size={14} className="shrink-0 text-teal-400" />
            Fast response within 1 business day
          </p>
          <p className="flex items-center gap-2">
            <ShieldCheck size={14} className="shrink-0 text-teal-400" />
            Dedicated e-commerce onboarding &amp; GST support
          </p>
        </div>
      </div>

      <form noValidate onSubmit={onSubmit} className="p-7 md:p-9 lg:col-span-7">
        <div className="grid gap-4 sm:grid-cols-2">
          <Field
            label={t("enq.name")}
            name="name"
            autoComplete="name"
            required
            value={values.name}
            error={errors.name}
            placeholder={t("enq.phName")}
            onChange={(value) => setField("name", value)}
          />
          <Field
            label={t("enq.email")}
            name="email"
            type="email"
            autoComplete="email"
            required
            value={values.email}
            error={errors.email}
            placeholder={t("enq.phEmail")}
            onChange={(value) => setField("email", value)}
          />
          <Field
            label={t("enq.phone")}
            name="phone"
            type="tel"
            autoComplete="tel"
            hint={t("enq.phoneHint")}
            value={values.phone}
            error={errors.phone}
            placeholder={t("enq.phPhone")}
            onChange={(value) => setField("phone", value)}
          />
          <Field
            label={t("enq.store")}
            name="storeName"
            autoComplete="organization"
            value={values.storeName}
            error={errors.storeName}
            placeholder={t("enq.phStore")}
            onChange={(value) => setField("storeName", value)}
          />
        </div>
        <Field
          className="mt-4"
          label={t("enq.subject")}
          name="subject"
          required
          value={values.subject}
          error={errors.subject}
          placeholder={t("enq.phSubject")}
          onChange={(value) => setField("subject", value)}
        />
        <Field
          className="mt-4"
          label={t("enq.message")}
          name="message"
          required
          multiline
          rows={4}
          hint={t("enq.messageHint")}
          value={values.message}
          error={errors.message}
          placeholder={t("enq.phMessage")}
          onChange={(value) => setField("message", value)}
        />
        <div className="mt-6 flex flex-wrap items-center justify-between gap-3">
          <button
            type="submit"
            disabled={status === "saving"}
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-teal-700 px-6 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-teal-800 disabled:opacity-60"
          >
            <Send size={15} />
            {status === "saving" ? t("enq.sending") : t("enq.send")}
          </button>
          <span className="text-xs text-slate-400">Your details are kept strictly confidential.</span>
        </div>
        {message && (
          <p
            className={`mt-4 rounded-xl px-3.5 py-2.5 text-sm font-medium ${
              status === "error"
                ? "bg-red-50 text-red-700 ring-1 ring-inset ring-red-200"
                : "bg-teal-50 text-teal-800 ring-1 ring-inset ring-teal-200"
            }`}
          >
            {message}
          </p>
        )}
      </form>
    </div>
  );
}

function Field({
  label,
  name,
  value,
  onChange,
  error,
  required,
  type = "text",
  autoComplete,
  hint,
  placeholder,
  multiline,
  rows = 4,
  className = "",
}: {
  label: string;
  name: string;
  value: string;
  onChange: (value: string) => void;
  error?: string;
  required?: boolean;
  type?: string;
  autoComplete?: string;
  hint?: string;
  placeholder?: string;
  multiline?: boolean;
  rows?: number;
  className?: string;
}) {
  const inputClass = `mt-1.5 w-full rounded-xl border px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 transition focus:outline-none focus:ring-2 ${
    error
      ? "border-red-400 bg-red-50/70 focus:border-red-500 focus:ring-red-500/20"
      : "border-slate-200 bg-slate-50/50 focus:border-teal-600 focus:bg-white focus:ring-teal-500/20"
  }`;
  return (
    <label className={`block text-sm font-medium ${className}`}>
      {label}
      {required ? <span className="text-red-600"> *</span> : null}
      {multiline ? (
        <textarea
          name={name}
          rows={rows}
          value={value}
          placeholder={placeholder}
          aria-invalid={Boolean(error)}
          className={inputClass}
          onChange={(event) => onChange(event.target.value)}
        />
      ) : (
        <input
          name={name}
          type={type}
          autoComplete={autoComplete}
          value={value}
          placeholder={placeholder}
          aria-invalid={Boolean(error)}
          className={inputClass}
          onChange={(event) => onChange(event.target.value)}
        />
      )}
      {error ? <span className="mt-1 block text-xs font-normal text-red-600">{error}</span> : null}
      {!error && hint ? <span className="mt-1 block text-xs font-normal text-slate-500">{hint}</span> : null}
    </label>
  );
}

function validateEnquiry(values: EnquiryFields, t: Translate): EnquiryErrors {
  const errors: EnquiryErrors = {};
  const name = values.name.trim();
  const email = values.email.trim();
  const phone = values.phone.trim();
  const storeName = values.storeName.trim();
  const subject = values.subject.trim();
  const message = values.message.trim();

  if (!name) errors.name = t("enq.errName");
  else if (name.length < 2 || name.length > 120) errors.name = t("enq.errNameLen");
  else if (!NAME_PATTERN.test(name)) errors.name = t("enq.errNameChars");

  if (!email) errors.email = t("enq.errEmail");
  else if (!EMAIL_PATTERN.test(email) || email.length > 255) errors.email = t("enq.errEmailValid");

  if (phone && !PHONE_PATTERN.test(phone)) errors.phone = t("enq.errPhone");

  if (storeName.length > 200) errors.storeName = t("enq.errStore");

  if (!subject) errors.subject = t("enq.errSubject");
  else if (subject.length < 5 || subject.length > 200) errors.subject = t("enq.errSubjectLen");

  if (!message) errors.message = t("enq.errMsg");
  else if (message.length < 20 || message.length > 4000) errors.message = t("enq.errMsgLen");

  return errors;
}

function apiFieldErrors(error: unknown): EnquiryErrors {
  if (!isRecord(error) || !isRecord(error.response) || !isRecord(error.response.data)) return {};
  const errors = error.response.data.errors;
  if (!Array.isArray(errors)) return {};
  const mapped: EnquiryErrors = {};
  for (const item of errors) {
    if (!isRecord(item) || typeof item.field !== "string" || typeof item.message !== "string") continue;
    if (item.field in EMPTY) {
      mapped[item.field as keyof EnquiryFields] = item.message;
    }
  }
  return mapped;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}
