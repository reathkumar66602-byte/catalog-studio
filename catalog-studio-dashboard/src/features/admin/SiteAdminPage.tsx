import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { api, apiErrorMessage } from "../../api/client";
import type { AdminSiteBundle } from "../site/types";
import { useI18n } from "../../i18n/LanguageProvider";

export function SiteAdminPage() {
  const { t } = useI18n();
  const qc = useQueryClient();
  const { data, isLoading, error } = useQuery({
    queryKey: ["admin-site"],
    queryFn: async () => (await api.get("/admin/site")).data.data as AdminSiteBundle,
  });

  if (isLoading) return <p>{t("admin.site.loading")}</p>;
  if (error || !data) return <p className="text-red-600">{apiErrorMessage(error, t("admin.site.loadFail"))}</p>;

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold">{t("admin.site.title")}</h1>
        <p className="text-slate-500">
          Branding, support email, and the enquiry form all come from the database. Manage coupons &amp; referrals under Admin →
          Coupons &amp; Referrals.
        </p>
      </div>
      <SettingsForm settings={data.settings} onSaved={() => qc.invalidateQueries({ queryKey: ["admin-site"] })} />
      <EnquiriesPanel bundle={data} onSaved={() => qc.invalidateQueries({ queryKey: ["admin-site"] })} />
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

function EnquiriesPanel({ bundle, onSaved }: { bundle: AdminSiteBundle; onSaved: () => void }) {
  const [replyDrafts, setReplyDrafts] = useState<Record<string, string>>({});
  const [openReplyId, setOpenReplyId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState("");

  const update = useMutation({
    mutationFn: ({ id, status }: { id: string; status: string }) =>
      api.post(`/admin/site/enquiries/${id}/status`, { status }),
    onSuccess: onSaved,
  });

  const reply = useMutation({
    mutationFn: ({ id, replyBody }: { id: string; replyBody: string }) =>
      api.post(`/admin/site/enquiries/${id}/reply`, { replyBody }),
    onSuccess: async () => {
      setFeedback("Reply sent from support email.");
      setOpenReplyId(null);
      onSaved();
    },
    onError: (err) => setFeedback(apiErrorMessage(err, "Could not send reply")),
  });

  return (
    <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-6">
      <div>
        <h2 className="font-medium">Enquiries</h2>
        <p className="mt-1 text-sm text-slate-500">
          Reply sends from your support / from-mail identity. Shell matches other Catalog Studio emails; only the reply
          text you type is dynamic.
        </p>
      </div>
      {feedback && <p className="text-sm text-teal-800">{feedback}</p>}
      {bundle.enquiries.length === 0 && <p className="text-sm text-slate-500">No enquiries yet.</p>}
      {bundle.enquiries.map((item) => (
        <div key={item.id} className="rounded-xl border px-4 py-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="font-medium">
              {item.name} · {item.email}
            </p>
            <select
              value={item.status}
              className="rounded-lg border px-2 py-1 text-sm"
              onChange={(e) => update.mutate({ id: item.id, status: e.target.value })}
            >
              <option>NEW</option>
              <option>READ</option>
              <option>REPLIED</option>
              <option>ARCHIVED</option>
            </select>
          </div>
          <p className="text-xs text-slate-500">
            {item.storeName || "No store"} · {item.subject || "No subject"} · {item.createdAt}
          </p>
          <p className="mt-2 whitespace-pre-wrap text-sm text-slate-700">{item.message}</p>
          {item.replyBody && (
            <div className="mt-3 rounded-lg bg-slate-50 px-3 py-2 text-sm text-slate-700">
              <p className="text-xs font-medium text-slate-500">Last reply {item.repliedAt || ""}</p>
              <p className="mt-1 whitespace-pre-wrap">{item.replyBody}</p>
            </div>
          )}
          <div className="mt-3">
            {openReplyId === item.id ? (
              <div className="space-y-2">
                <textarea
                  value={replyDrafts[item.id] || ""}
                  onChange={(e) => setReplyDrafts((prev) => ({ ...prev, [item.id]: e.target.value }))}
                  rows={5}
                  className="w-full rounded-xl border px-3 py-2 text-sm"
                  placeholder="Type the reply the visitor should receive…"
                />
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    disabled={reply.isPending || !(replyDrafts[item.id] || "").trim()}
                    onClick={() => {
                      setFeedback("");
                      reply.mutate({ id: item.id, replyBody: (replyDrafts[item.id] || "").trim() });
                    }}
                    className="rounded-xl bg-teal-700 px-4 py-2 text-sm text-white disabled:opacity-60"
                  >
                    {reply.isPending ? "Sending…" : "Send reply email"}
                  </button>
                  <button
                    type="button"
                    onClick={() => setOpenReplyId(null)}
                    className="rounded-xl border px-4 py-2 text-sm"
                  >
                    Cancel
                  </button>
                </div>
              </div>
            ) : (
              <button
                type="button"
                onClick={() => {
                  setOpenReplyId(item.id);
                  setFeedback("");
                  setReplyDrafts((prev) => ({ ...prev, [item.id]: prev[item.id] || "" }));
                }}
                className="rounded-xl border border-teal-200 px-3 py-1.5 text-sm text-teal-800 hover:bg-teal-50"
              >
                Reply by email
              </button>
            )}
          </div>
        </div>
      ))}
    </section>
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
