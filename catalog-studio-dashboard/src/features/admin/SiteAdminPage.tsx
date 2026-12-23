import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent } from "react";
import { api, apiErrorMessage } from "../../api/client";
import type { AdminSiteBundle } from "../site/types";
import { useI18n } from "../../i18n/LanguageProvider";
import { EnquiriesInboxPanel } from "./EnquiriesInboxPanel";

export function SiteAdminPage() {
  const { t } = useI18n();
  const qc = useQueryClient();
  const { data, isLoading, error } = useQuery({
    queryKey: ["admin-site"],
    queryFn: async () => (await api.get("/admin/site")).data.data as AdminSiteBundle,
    staleTime: 60_000,
  });

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold">{t("admin.site.title")}</h1>
        <p className="text-slate-500">
          Branding, support email, and the enquiry form all come from the database. Manage coupons &amp; referrals under Admin →
          Coupons &amp; Referrals.
        </p>
      </div>
      {isLoading && <p>{t("admin.site.loading")}</p>}
      {error && <p className="text-red-600">{apiErrorMessage(error, t("admin.site.loadFail"))}</p>}
      {data && <SettingsForm settings={data.settings} onSaved={() => qc.invalidateQueries({ queryKey: ["admin-site"] })} />}
      <EnquiriesInboxPanel />
    </div>
  );
}

function SettingsForm({
  settings,
  onSaved,
}: {
  settings: AdminSiteBundle["settings"];
  onSaved: () => void;
}) {
  const save = useMutation({
    mutationFn: (payload: Record<string, unknown>) => api.put("/admin/site", payload),
    onSuccess: onSaved,
  });

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const f = new FormData(event.currentTarget);
    save.mutate({
      siteName: f.get("siteName"),
      tagline: f.get("tagline"),
      heroTitle: f.get("heroTitle"),
      heroSubtitle: f.get("heroSubtitle"),
      logoUrl: f.get("logoUrl"),
      primaryColor: f.get("primaryColor"),
      accentColor: f.get("accentColor"),
      heroBackground: f.get("heroBackground"),
      footerText: f.get("footerText"),
      supportEmail: f.get("supportEmail"),
      mailFromEmail: f.get("mailFromEmail"),
      mailFromName: f.get("mailFromName"),
      supportPhone: f.get("supportPhone"),
      enquiryEnabled: f.get("enquiryEnabled") === "on",
      enquiryIntro: f.get("enquiryIntro"),
      enquirySuccessMessage: f.get("enquirySuccessMessage"),
    });
  }

  return (
    <form onSubmit={onSubmit} className="space-y-3 rounded-2xl border border-slate-200 bg-white p-6">
      <h2 className="font-medium">Branding and support</h2>
      <Field name="siteName" label="Site name" defaultValue={settings.siteName} />
      <Field name="tagline" label="Tagline" defaultValue={settings.tagline} />
      <Field name="heroTitle" label="Hero title" defaultValue={settings.heroTitle} />
      <label className="block text-sm font-medium">
        Hero subtitle
        <textarea name="heroSubtitle" defaultValue={settings.heroSubtitle} rows={4} className="mt-1 w-full rounded-xl border px-3 py-2" />
      </label>
      <div className="grid gap-3 sm:grid-cols-2">
        <Field name="logoUrl" label="Logo URL" defaultValue={settings.logoUrl} />
        <Field name="primaryColor" label="Primary color" defaultValue={settings.primaryColor} />
        <Field name="accentColor" label="Accent color" defaultValue={settings.accentColor} />
        <Field name="heroBackground" label="Hero background" defaultValue={settings.heroBackground} />
        <Field name="supportEmail" label="Support inbox (OTP replies and enquiries)" defaultValue={settings.supportEmail} required />
        <Field name="mailFromEmail" label="From address (must be verified in ZeptoMail)" defaultValue={settings.mailFromEmail || settings.supportEmail} />
        <Field name="mailFromName" label="From name" defaultValue={settings.mailFromName || "Catalog Studio"} />
        <Field name="supportPhone" label="Support phone" defaultValue={settings.supportPhone} />
      </div>
      <label className="block text-sm font-medium">
        Footer text
        <textarea name="footerText" defaultValue={settings.footerText} rows={3} className="mt-1 w-full rounded-xl border px-3 py-2" />
      </label>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" name="enquiryEnabled" defaultChecked={settings.enquiryEnabled} />
        Enquiry form enabled
      </label>
      <label className="block text-sm font-medium">
        Enquiry intro
        <textarea name="enquiryIntro" defaultValue={settings.enquiryIntro} rows={3} className="mt-1 w-full rounded-xl border px-3 py-2" />
      </label>
      <Field name="enquirySuccessMessage" label="Enquiry success message" defaultValue={settings.enquirySuccessMessage} />
      <button disabled={save.isPending} className="rounded-xl bg-teal-700 px-4 py-2 text-white">
        {save.isPending ? "Saving..." : "Save branding"}
      </button>
      {save.isError && <p className="text-sm text-red-600">{apiErrorMessage(save.error)}</p>}
    </form>
  );
}

function Field({
  name,
  label,
  defaultValue,
  required,
}: {
  name: string;
  label: string;
  defaultValue?: string;
  required?: boolean;
}) {
  return (
    <label className="block text-sm font-medium">
      {label}
      <input
        name={name}
        required={required}
        defaultValue={defaultValue}
        className="mt-1 w-full rounded-xl border px-3 py-2"
      />
    </label>
  );
}
