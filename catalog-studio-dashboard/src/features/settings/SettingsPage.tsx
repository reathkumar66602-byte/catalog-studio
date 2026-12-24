import { Link, useNavigate } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useState, type FormEvent } from "react";
import { api, apiErrorMessage } from "../../api/client";
import { useTheme } from "../../hooks/useTheme";
import { useAuth } from "../../store/auth";
import type { AccountProfile, UserSessionRow, UserSummary } from "../../types";
import { useI18n } from "../../i18n/LanguageProvider";
import { LanguageSelect } from "../../i18n/LanguageSelect";
import { promoCampaignApi } from "../promocampaigns/api";
import type { InterestCategory, MarketingConsent, PromoChannel } from "../promocampaigns/types";
import { MobileOtpPanel } from "../auth/MobileOtpPanel";

function flattenInterests(tree: InterestCategory[], depth = 0): Array<InterestCategory & { depth: number }> {
  return tree.flatMap((item) => [
    { ...item, depth },
    ...flattenInterests(item.children || [], depth + 1),
  ]);
}

export function SettingsPage() {
  const { user, updateUser, logout } = useAuth();
  const { t } = useI18n();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const { theme, setTheme } = useTheme();
  const { data, isLoading, isError, error, refetch } = useQuery({
    queryKey: ["me"],
    queryFn: async () => (await api.get("/me")).data.data as AccountProfile,
  });
  const sessions = useQuery({
    queryKey: ["sessions"],
    queryFn: async () => (await api.get("/me/sessions")).data.data as UserSessionRow[],
  });
  const interestTree = useQuery({
    queryKey: ["interests"],
    queryFn: promoCampaignApi.interests,
  });
  const myInterests = useQuery({
    queryKey: ["my-interests"],
    queryFn: promoCampaignApi.myInterests,
  });
  const marketingConsents = useQuery({
    queryKey: ["marketing-consents"],
    queryFn: promoCampaignApi.marketingConsents,
  });
  const [form, setForm] = useState({
    name: "",
    businessName: "",
    gstNumber: "",
    address: "",
    preferredAiProvider: "",
  });
  const [message, setMessage] = useState("");
  const [formError, setFormError] = useState("");
  const [passwordError, setPasswordError] = useState("");
  const [passwordMessage, setPasswordMessage] = useState("");
  const [selectedInterestUuids, setSelectedInterestUuids] = useState<string[]>([]);
  const [preferenceMessage, setPreferenceMessage] = useState("");
  const interestOptions = useMemo(() => flattenInterests(interestTree.data || []), [interestTree.data]);

  useEffect(() => {
    if (!data) return;
    setForm({
      name: data.name || "",
      businessName: data.businessName || "",
      gstNumber: data.gstNumber || "",
      address: data.address || "",
      preferredAiProvider: data.preferredAiProvider || "",
    });
  }, [data]);

  useEffect(() => {
    if (myInterests.data) setSelectedInterestUuids(myInterests.data.map((item) => item.uuid));
  }, [myInterests.data]);

  const saveProfile = useMutation({
    mutationFn: () => api.put("/me", form),
    onSuccess: async (res) => {
      const next = res.data.data as AccountProfile;
      if (user) {
        updateUser({
          ...user,
          name: next.name,
          businessName: next.businessName,
          mobile: next.mobile ?? user.mobile,
          mobileVerified: next.mobileVerified ?? user.mobileVerified,
          plan: next.plan ?? user.plan,
          planStatus: next.planStatus ?? user.planStatus,
          accessEntitled: next.accessEntitled ?? user.accessEntitled,
          requiresRecharge: next.requiresRecharge ?? user.requiresRecharge,
        } as UserSummary);
      }
      setMessage(t("settings.saved"));
      setFormError("");
      await qc.invalidateQueries({ queryKey: ["me"] });
    },
    onError: (err) => {
      setMessage("");
      setFormError(apiErrorMessage(err, t("settings.saveFail")));
    },
  });

  const saveInterests = useMutation({
    mutationFn: () => promoCampaignApi.updateMyInterests(selectedInterestUuids),
    onSuccess: async () => {
      setPreferenceMessage("Shopping interests saved.");
      await qc.invalidateQueries({ queryKey: ["my-interests"] });
    },
    onError: (err) => setPreferenceMessage(apiErrorMessage(err, "Could not save shopping interests")),
  });

  const updateConsent = useMutation({
    mutationFn: ({ channel, status }: Pick<MarketingConsent, "channel" | "status">) =>
      promoCampaignApi.updateMarketingConsent(channel, status),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["marketing-consents"] }),
    onError: (err) => setPreferenceMessage(apiErrorMessage(err, "Could not update marketing preference")),
  });

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    saveProfile.mutate();
  }

  async function changePassword(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const f = new FormData(event.currentTarget);
    const currentPassword = String(f.get("currentPassword") || "");
    const newPassword = String(f.get("newPassword") || "");
    const confirmPassword = String(f.get("confirmPassword") || "");
    setPasswordError("");
    setPasswordMessage("");
    if (newPassword !== confirmPassword) {
      setPasswordError(t("settings.pwMismatch"));
      return;
    }
    try {
      await api.put("/me/password", { currentPassword, newPassword });
      setPasswordMessage(t("settings.pwUpdated"));
      logout();
      navigate("/login");
    } catch (err) {
      setPasswordError(apiErrorMessage(err, t("settings.pwFail")));
    }
  }

  async function revokeOthers() {
    setFormError("");
    setMessage("");
    try {
      await api.post("/auth/logout-others", { refreshToken: localStorage.getItem("cs_refresh") });
      setMessage(t("settings.othersOut"));
      await qc.invalidateQueries({ queryKey: ["sessions"] });
    } catch (err) {
      setFormError(apiErrorMessage(err, t("settings.signOutFail")));
    }
  }

  if (isLoading) {
    return <p className="text-slate-500">{t("settings.loading")}</p>;
  }
  if (isError || !data) {
    return (
      <div className="space-y-3">
        <p className="text-rose-700">{apiErrorMessage(error, t("settings.loadFail"))}</p>
        <button type="button" className="text-sm text-teal-700" onClick={() => refetch()}>
          {t("common.retry")}
        </button>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-3xl space-y-8">
      <h1 className="text-2xl font-semibold">{t("settings.title")}</h1>
      <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="font-medium">{t("settings.language")}</h2>
        <p className="text-sm text-slate-500">{t("settings.languageHint")}</p>
        <LanguageSelect />
      </section>
      <form onSubmit={save} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="font-medium">{t("settings.account")}</h2>
        {formError && <p className="rounded-xl bg-red-50 px-3 py-2 text-sm text-red-700">{formError}</p>}
        {message && <p className="rounded-xl bg-emerald-50 px-3 py-2 text-sm text-emerald-800">{message}</p>}
        <label className="block text-sm font-medium text-slate-700">
          {t("settings.fullName")}
          <input
            value={form.name}
            onChange={(event) => setForm((current) => ({ ...current, name: event.target.value }))}
            className="mt-1 w-full rounded-xl border px-3 py-2"
            required
          />
        </label>
        <label className="block text-sm font-medium text-slate-700">
          {t("enq.email")}
          <input value={data.email || ""} readOnly className="mt-1 w-full rounded-xl border bg-slate-50 px-3 py-2 text-slate-500" />
        </label>
        <div className="space-y-2">
          <p className="text-sm font-medium text-slate-700">{t("settings.mobile")}</p>
          {data.mobileVerified && data.mobile ? (
            <p className="rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-2 text-sm text-emerald-900">
              Verified · {data.mobile}
            </p>
          ) : data.mobile ? (
            <p className="rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-900">
              On file · {data.mobile} (not OTP-verified yet)
            </p>
          ) : (
            <p className="text-xs text-slate-500">No mobile on file yet.</p>
          )}
          <MobileOtpPanel
            mode="account"
            initialMobile={data.mobile || ""}
            title={data.mobileVerified ? "Change / re-verify mobile" : "Add & verify mobile"}
            hint="OTP via SMS or WhatsApp. After verify, subscription recharge will not ask for mobile again."
            onVerified={async () => {
              await qc.invalidateQueries({ queryKey: ["me"] });
              setMessage("Mobile number verified.");
            }}
          />
        </div>
        <h2 className="font-medium">{t("settings.business")}</h2>
        <input
          value={form.businessName}
          onChange={(event) => setForm((current) => ({ ...current, businessName: event.target.value }))}
          className="w-full rounded-xl border px-3 py-2"
          placeholder={t("settings.businessName")}
        />
        <input
          value={form.gstNumber}
          onChange={(event) => setForm((current) => ({ ...current, gstNumber: event.target.value }))}
          className="w-full rounded-xl border px-3 py-2"
          placeholder={t("settings.gst")}
        />
        <textarea
          value={form.address}
          onChange={(event) => setForm((current) => ({ ...current, address: event.target.value }))}
          className="w-full rounded-xl border px-3 py-2"
          placeholder={t("settings.address")}
        />
        <p className="text-xs text-slate-500">
          {t("settings.planLine", { plan: data.plan || "—", status: data.planStatus || "—" })}
          {data.emailVerified ? ` · ${t("settings.emailOk")}` : ` · ${t("settings.emailNo")}`}
        </p>
        <h2 className="font-medium">{t("settings.ai")}</h2>
        <select
          value={form.preferredAiProvider}
          onChange={(event) => setForm((current) => ({ ...current, preferredAiProvider: event.target.value }))}
          className="w-full rounded-xl border px-3 py-2"
        >
          <option value="">{t("settings.aiDefault")}</option>
          <option value="openai">OpenAI</option>
          <option value="gemini">Gemini</option>
          <option value="mock">{t("settings.aiMock")}</option>
        </select>
        <Link to="/billing-address" className="block text-sm font-medium text-teal-700">
          {t("settings.billingLink")}
        </Link>
        <button disabled={saveProfile.isPending} className="rounded-xl bg-teal-700 px-4 py-2 text-white disabled:opacity-60">
          {saveProfile.isPending ? t("settings.saving") : t("settings.save")}
        </button>
      </form>

      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <div>
          <h2 className="font-medium">Shopping interests</h2>
          <p className="mt-1 text-sm text-slate-500">
            Choose topics you care about and control which promotion channels may contact you.
          </p>
        </div>
        {interestTree.isLoading || myInterests.isLoading ? (
          <p className="text-sm text-slate-500">Loading interests…</p>
        ) : (
          <div className="grid gap-2 sm:grid-cols-2">
            {interestOptions.map((interest) => (
              <label key={interest.uuid} className="flex items-center gap-2 rounded-xl border border-slate-100 px-3 py-2 text-sm">
                <input
                  type="checkbox"
                  checked={selectedInterestUuids.includes(interest.uuid)}
                  onChange={() => setSelectedInterestUuids((current) =>
                    current.includes(interest.uuid)
                      ? current.filter((uuid) => uuid !== interest.uuid)
                      : [...current, interest.uuid],
                  )}
                />
                <span style={{ paddingLeft: `${interest.depth * 12}px` }}>{interest.name}</span>
              </label>
            ))}
          </div>
        )}
        <button
          type="button"
          disabled={saveInterests.isPending}
          onClick={() => {
            setPreferenceMessage("");
            saveInterests.mutate();
          }}
          className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
        >
          {saveInterests.isPending ? "Saving…" : "Save interests"}
        </button>
        <div className="border-t border-slate-100 pt-4">
          <h3 className="text-sm font-semibold text-slate-800">Marketing channels</h3>
          <div className="mt-3 grid gap-3 sm:grid-cols-3">
            {(["EMAIL", "WHATSAPP", "SMS"] as PromoChannel[]).map((channel) => {
              const consent = marketingConsents.data?.find((item) => item.channel === channel);
              const optedIn = consent?.status !== "OPTED_OUT";
              return (
                <label key={channel} className="flex items-center justify-between gap-3 rounded-xl border px-3 py-2 text-sm">
                  <span>{channel}</span>
                  <input
                    type="checkbox"
                    checked={optedIn}
                    disabled={updateConsent.isPending}
                    onChange={() => updateConsent.mutate({
                      channel,
                      status: optedIn ? "OPTED_OUT" : "OPTED_IN",
                    })}
                  />
                </label>
              );
            })}
          </div>
        </div>
        {preferenceMessage && <p className="text-sm text-slate-700">{preferenceMessage}</p>}
      </section>

      <form onSubmit={changePassword} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="font-medium">{t("settings.password")}</h2>
        {passwordError && <p className="rounded-xl bg-red-50 px-3 py-2 text-sm text-red-700">{passwordError}</p>}
        {passwordMessage && <p className="rounded-xl bg-emerald-50 px-3 py-2 text-sm text-emerald-800">{passwordMessage}</p>}
        <input
          name="currentPassword"
          type="password"
          autoComplete="current-password"
          required
          className="w-full rounded-xl border px-3 py-2"
          placeholder={t("settings.currentPw")}
        />
        <input
          name="newPassword"
          type="password"
          autoComplete="new-password"
          minLength={8}
          required
          className="w-full rounded-xl border px-3 py-2"
          placeholder={t("settings.newPw")}
        />
        <input
          name="confirmPassword"
          type="password"
          autoComplete="new-password"
          minLength={8}
          required
          className="w-full rounded-xl border px-3 py-2"
          placeholder={t("settings.confirmPw")}
        />
        <button className="rounded-xl bg-teal-700 px-4 py-2 text-white">{t("settings.updatePw")}</button>
      </form>

      <section className="rounded-2xl border border-slate-200 bg-white p-6">
        <div className="flex items-center justify-between gap-3">
          <h2 className="font-medium">{t("settings.sessions")}</h2>
          <button type="button" onClick={revokeOthers} className="text-sm text-teal-700">
            {t("settings.signOutOthers")}
          </button>
        </div>
        {sessions.isError && (
          <p className="mt-3 text-sm text-rose-700">{apiErrorMessage(sessions.error, t("settings.sessionsFail"))}</p>
        )}
        {sessions.isLoading && <p className="mt-3 text-sm text-slate-500">{t("settings.loadSessions")}</p>}
        <ul className="mt-3 space-y-2 text-sm">
          {(sessions.data || []).map((session) => (
            <li key={session.id} className="rounded-xl border border-slate-100 px-3 py-2">
              <p className="font-medium">{session.deviceName}</p>
              <p className="text-xs text-slate-500">
                {session.ipAddress || t("settings.ipHidden")}
                {session.lastUsedAt ? ` · ${t("settings.lastUsed", { when: new Date(session.lastUsedAt).toLocaleString() })}` : ""}
              </p>
            </li>
          ))}
        </ul>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="font-medium">{t("security.title")}</h2>
        <p className="mt-2 text-sm text-slate-600">{t("security.intro")}</p>
        <Link to="/settings/security" className="mt-3 inline-flex rounded-xl bg-teal-800 px-4 py-2 text-sm font-medium text-white">
          {t("security.open")}
        </Link>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="font-medium">{t("settings.appearance")}</h2>
        <div className="mt-3 flex gap-3">
          <button
            type="button"
            onClick={() => setTheme("light")}
            className={`rounded-xl border px-4 py-2 ${theme === "light" ? "border-teal-700" : ""}`}
          >
            {t("settings.light")}
          </button>
          <button
            type="button"
            onClick={() => setTheme("dark")}
            className={`rounded-xl border px-4 py-2 ${theme === "dark" ? "border-teal-700" : ""}`}
          >
            {t("settings.dark")}
          </button>
        </div>
      </section>

      <section className="rounded-2xl border border-rose-200 bg-rose-50/40 p-6">
        <h2 className="font-medium text-rose-900">Deactivate account</h2>
        <p className="mt-2 text-sm text-rose-800/80">
          Deactivating locks your login immediately. After 15 days, Catalog Studio permanently deletes your account
          data (listings, shoots, files) from the server. This cannot be undone after purge.
        </p>
        <button
          type="button"
          className="mt-4 rounded-xl border border-rose-300 bg-white px-4 py-2 text-sm font-semibold text-rose-700 hover:bg-rose-50"
          onClick={async () => {
            if (!window.confirm("Deactivate your account? You will be signed out. Data is purged after 15 days.")) {
              return;
            }
            try {
              await api.post("/me/deactivate");
              logout();
              navigate("/login");
            } catch (err) {
              setFormError(apiErrorMessage(err, "Could not deactivate account"));
            }
          }}
        >
          Deactivate my account
        </button>
      </section>
    </div>
  );
}
