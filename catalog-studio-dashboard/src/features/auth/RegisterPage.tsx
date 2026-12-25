import { useEffect, useState, type FormEvent } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { CheckCircle2, Eye, EyeOff, TicketPercent } from "lucide-react";
import { api, apiErrorMessage } from "../../api/client";
import type { ApiResponse, AuthFlow } from "../../types";
import type { CouponProgramConfig } from "../referrals/types";
import { useAuth } from "../../store/auth";
import { resolvePostAuthDestination } from "../../routes/roles";
import { AccountShell, Field } from "./LoginPage";
import { OtpChallengeForm } from "./OtpChallengeForm";
import { useI18n } from "../../i18n/LanguageProvider";
import type { MobileOtpCapabilities } from "./MobileOtpPanel";
import { PhoneNumberField } from "./PhoneNumberField";
import {
  DEFAULT_PHONE_COUNTRY,
  toApiMobile,
  validateNationalNumber,
  type PhoneCountry,
} from "./phoneCountries";

export function RegisterPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const { setSession } = useAuth();
  const { t } = useI18n();
  const [show, setShow] = useState(false);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [otp, setOtp] = useState<AuthFlow | null>(null);
  const [termsAccepted, setTermsAccepted] = useState(false);
  const [phoneCountry, setPhoneCountry] = useState<PhoneCountry>(DEFAULT_PHONE_COUNTRY);
  const [mobile, setMobile] = useState("");
  // WhatsApp is the working OTP channel; SMS remains available as fallback.
  const [otpChannel, setOtpChannel] = useState<"SMS" | "WHATSAPP">("WHATSAPP");
  const [channelSeeded, setChannelSeeded] = useState(false);
  const [referralCode, setReferralCode] = useState(() => (params.get("ref") || "").trim().toUpperCase());
  const [referralStatus, setReferralStatus] = useState<{ valid: boolean; message: string } | null>(null);

  const { data: couponConfig } = useQuery({
    queryKey: ["referral-config"],
    queryFn: async () => (await api.get("/referrals/config")).data.data as CouponProgramConfig,
    staleTime: 60_000,
    retry: false,
  });
  const { data: otpCaps } = useQuery({
    queryKey: ["auth-mobile-otp-capabilities"],
    queryFn: async () => (await api.get("/auth/mobile-otp/capabilities")).data.data as MobileOtpCapabilities,
    staleTime: 60_000,
    retry: false,
  });
  const smsReady = Boolean(otpCaps?.smsReady);
  const waReady = Boolean(otpCaps?.whatsappReady);

  useEffect(() => {
    if (!otpCaps || channelSeeded) return;
    setOtpChannel(otpCaps.whatsappReady ? "WHATSAPP" : otpCaps.smsReady ? "SMS" : "WHATSAPP");
    setChannelSeeded(true);
  }, [otpCaps, channelSeeded]);

  const showSignupCoupon = Boolean(
    couponConfig ? couponConfig.referralProgramEnabled && couponConfig.signupCouponEnabled : true,
  );

  async function validateReferralCode(code: string) {
    const trimmed = code.trim().toUpperCase();
    if (!trimmed) {
      setReferralStatus(null);
      return;
    }
    try {
      const res = await api.get(`/referrals/${encodeURIComponent(trimmed)}`);
      const payload = res.data.data as { valid: boolean; description?: string };
      setReferralStatus({
        valid: Boolean(payload?.valid),
        message: payload?.valid ? "Valid referral code applied!" : payload?.description || "Invalid referral code",
      });
    } catch {
      setReferralStatus({ valid: false, message: "Could not verify referral code" });
    }
  }

  function finish(flow: AuthFlow) {
    if (flow.otpRequired && flow.challengeId) {
      setOtp(flow);
      return;
    }
    if (!flow.session) {
      setError("Registration did not return a session");
      return;
    }
    setSession(
      flow.session.user,
      flow.session.accessToken,
      flow.session.refreshToken,
      flow.session.expiresInSeconds,
    );
    void resolvePostAuthDestination(flow.session.user).then((to) => navigate(to));
  }

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const password = String(form.get("password") || "");
    const confirmPassword = String(form.get("confirmPassword") || "");
    const email = String(form.get("email") || "").trim();
    const confirmEmail = String(form.get("confirmEmail") || "").trim();
    if (password.length < 8) {
      setError(t("register.passwordTooShort"));
      return;
    }
    if (password !== confirmPassword) {
      setError(t("register.passwordMismatch"));
      return;
    }
    if (email.toLowerCase() !== confirmEmail.toLowerCase()) {
      setError(t("register.emailMismatch"));
      return;
    }
    if (!termsAccepted) {
      setError("Please accept the Terms of Service and Privacy Policy.");
      return;
    }
    const mobileError = validateNationalNumber(phoneCountry, mobile);
    if (mobileError) {
      setError(mobileError);
      return;
    }
    if (phoneCountry.iso !== "IN" && otpChannel === "SMS" && !waReady) {
      setError("SMS OTP is available for India (+91). Choose WhatsApp, or switch country to India.");
      return;
    }
    setLoading(true);
    setError("");
    try {
      const effectiveRef = showSignupCoupon ? referralCode.trim().toUpperCase() || undefined : undefined;
      const preferredChannel =
        phoneCountry.iso !== "IN" && waReady
          ? "WHATSAPP"
          : otpChannel === "WHATSAPP" && waReady
            ? "WHATSAPP"
            : otpChannel === "SMS" && smsReady
              ? "SMS"
              : waReady
                ? "WHATSAPP"
                : smsReady
                  ? "SMS"
                  : "WHATSAPP";
      const { data } = await api.post<ApiResponse<AuthFlow>>("/auth/register", {
        email,
        confirmEmail,
        mobile: toApiMobile(phoneCountry, mobile),
        otpChannel: preferredChannel,
        password,
        confirmPassword,
        referralCode: effectiveRef,
        termsAccepted,
      });
      finish(data.data);
    } catch (err) {
      setError(apiErrorMessage(err, "Could not create account"));
    } finally {
      setLoading(false);
    }
  }

  return (
    <AccountShell>
      {otp ? (
        <OtpChallengeForm
          key={otp.challengeId || "otp"}
          challenge={otp}
          onVerified={finish}
          onBack={() => setOtp(null)}
        />
      ) : (
        <>
          <h2 className="text-xl font-semibold text-slate-900">{t("login.title")}</h2>
          <form onSubmit={onSubmit} className="mt-6 space-y-5">
            {error && <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>}
            <div className="grid gap-4 md:grid-cols-2">
              <Field label={t("register.email")} name="email" type="email" required autoComplete="email" />
              <Field label={t("register.confirmEmail")} name="confirmEmail" type="email" required autoComplete="email" />
            </div>
            <div className="space-y-2 rounded-xl border border-slate-200 bg-slate-50/70 p-3">
              <div className="block text-sm font-medium text-slate-800">
                <label htmlFor="mobile-national">
                  Mobile number <span className="text-rose-700">*</span>
                </label>
                <PhoneNumberField
                  countryIso={phoneCountry.iso}
                  national={mobile}
                  onCountryChange={(c) => {
                    setPhoneCountry(c);
                    setError("");
                    if (c.iso !== "IN" && waReady) {
                      setOtpChannel("WHATSAPP");
                    }
                  }}
                  onNationalChange={(n) => {
                    setMobile(n);
                    if (error) setError("");
                  }}
                />
              </div>
              <p className="text-xs text-slate-500">
                {phoneCountry.iso === "IN"
                  ? `${mobile.length}/10 digits · Do not type 0 or +91 again.`
                  : `${mobile.length} digits · International numbers use WhatsApp when available.`}
              </p>
              <div className="space-y-1.5">
                <p className="text-xs font-medium text-slate-700">Mobile OTP channel (step 2)</p>
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    disabled={!waReady}
                    onClick={() => setOtpChannel("WHATSAPP")}
                    className={`rounded-lg border px-3 py-1.5 text-xs font-semibold ${
                      otpChannel === "WHATSAPP" ? "border-teal-600 bg-white text-teal-900" : "border-slate-200 bg-white text-slate-700"
                    } disabled:opacity-40`}
                  >
                    WhatsApp{waReady ? "" : " (unavailable)"}
                  </button>
                  <button
                    type="button"
                    disabled={phoneCountry.iso !== "IN" || !smsReady}
                    onClick={() => setOtpChannel("SMS")}
                    className={`rounded-lg border px-3 py-1.5 text-xs font-semibold ${
                      otpChannel === "SMS" ? "border-teal-600 bg-white text-teal-900" : "border-slate-200 bg-white text-slate-700"
                    } disabled:opacity-40`}
                  >
                    SMS{smsReady ? "" : " (unavailable)"}
                  </button>
                </div>
                <p className="text-[11px] leading-4 text-slate-500">
                  {waReady && smsReady
                    ? "Choose WhatsApp or SMS for the mobile OTP. Email verification is always included first."
                    : waReady
                      ? "Mobile OTP is sent on WhatsApp. Email verification is always included first."
                      : "WhatsApp OTP is unavailable right now. Choose SMS if it is ready, or continue with email."}
                </p>
              </div>
            </div>
            <div className="grid gap-4 md:grid-cols-2">
              <label className="block text-sm font-medium text-slate-800">
                {t("login.password")} <span className="text-rose-700">*</span>
                <div className="relative mt-1">
                  <input
                    name="password"
                    type={show ? "text" : "password"}
                    required
                    minLength={8}
                    maxLength={72}
                    autoComplete="new-password"
                    className="w-full rounded-md border border-slate-300 px-3 py-2.5 pr-28 outline-none focus:border-teal-700 sm:pr-40"
                  />
                  <button
                    type="button"
                    className="absolute right-3 top-2.5 inline-flex items-center gap-1 text-sm text-teal-800"
                    onClick={() => setShow(!show)}
                  >
                    {show ? <EyeOff size={16} /> : <Eye size={16} />}
                    {show ? t("login.hide") : t("login.show")}
                  </button>
                </div>
              </label>
              <Field
                label={t("register.confirmPassword")}
                name="confirmPassword"
                type="password"
                required
                minLength={8}
                maxLength={72}
                autoComplete="new-password"
              />
            </div>

            {showSignupCoupon && (
              <div className="rounded-xl border border-teal-200 bg-teal-50/50 p-4">
                <label className="block text-sm font-medium text-slate-800">
                  <span className="inline-flex items-center gap-1.5">
                    <TicketPercent size={15} className="text-teal-700" />
                    Referral / Coupon code <span className="font-normal text-slate-500">(optional)</span>
                  </span>
                  <div className="mt-1.5 flex gap-2">
                    <input
                      value={referralCode}
                      onChange={(e) => {
                        setReferralCode(e.target.value.toUpperCase());
                        setReferralStatus(null);
                      }}
                      onBlur={() => void validateReferralCode(referralCode)}
                      placeholder="e.g. CS-RAHU8X2K"
                      maxLength={40}
                      className="flex-1 rounded-md border border-slate-300 bg-white px-3 py-2 font-mono text-sm uppercase outline-none focus:border-teal-700"
                    />
                    <button
                      type="button"
                      onClick={() => void validateReferralCode(referralCode)}
                      disabled={!referralCode.trim()}
                      className="rounded-md border border-teal-700 px-3 py-2 text-xs font-semibold text-teal-800 hover:bg-teal-100 disabled:opacity-50"
                    >
                      Verify
                    </button>
                  </div>
                </label>
                {referralStatus && (
                  <p
                    className={`mt-1.5 inline-flex items-center gap-1 text-xs font-medium ${
                      referralStatus.valid ? "text-emerald-700" : "text-rose-600"
                    }`}
                  >
                    {referralStatus.valid && <CheckCircle2 size={13} />}
                    {referralStatus.message}
                  </p>
                )}
              </div>
            )}

            <label className="flex items-start gap-2 text-sm text-slate-700">
              <input
                type="checkbox"
                className="mt-1"
                checked={termsAccepted}
                onChange={(e) => setTermsAccepted(e.target.checked)}
                required
              />
              <span>
                I agree to the{" "}
                <Link to="/terms" className="font-medium text-teal-800" target="_blank" rel="noreferrer">
                  Terms of Service
                </Link>
                ,{" "}
                <Link to="/privacy" className="font-medium text-teal-800" target="_blank" rel="noreferrer">
                  Privacy Policy
                </Link>
                , and{" "}
                <Link to="/refund-policy" className="font-medium text-teal-800" target="_blank" rel="noreferrer">
                  Refund Policy
                </Link>
                .
              </span>
            </label>
            <button
              disabled={loading || !termsAccepted}
              className="rounded-md bg-teal-800 px-5 py-2.5 text-sm font-medium text-white hover:bg-teal-900 disabled:opacity-60"
            >
              {loading ? t("register.creating") : t("register.submit")}
            </button>
          </form>
          <div className="mt-5 overflow-hidden rounded-xl border border-slate-200 bg-gradient-to-br from-slate-50 via-white to-teal-50/40 px-4 py-3.5">
            <p className="text-sm font-medium text-slate-800">{t("register.googleAfterTitle")}</p>
            <p className="mt-1 text-sm leading-relaxed text-slate-600">{t("register.googleAfterBody")}</p>
          </div>
        </>
      )}
      <div className="mt-8 border-t border-slate-200 bg-slate-50 px-6 py-3 text-sm text-slate-600 -mx-6 -mb-6 rounded-b-lg">
        {t("register.haveAccount")}{" "}
        <Link to="/login" className="font-medium text-teal-800">
          {t("register.signIn")}
        </Link>
      </div>
    </AccountShell>
  );
}
