import { useMutation, useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { api, apiErrorMessage } from "../../api/client";
import type { ApiResponse } from "../../types";
import { PhoneNumberField } from "./PhoneNumberField";
import {
  DEFAULT_PHONE_COUNTRY,
  normalizeNationalNumber,
  toApiMobile,
  validateNationalNumber,
  type PhoneCountry,
} from "./phoneCountries";

export type MobileOtpCapabilities = {
  smsReady: boolean;
  whatsappReady: boolean;
  smsNote: string;
  whatsappNote: string;
  recommendedChannel: string;
  templateGuide: string;
};

export type MobileOtpChallenge = {
  challengeId: string;
  maskedEmail?: string;
  maskedDestination?: string;
  channel?: string;
  deliveryNote?: string;
  otpExpiresInSeconds?: number;
  resendAfterSeconds?: number;
  purpose?: string;
};

type Props = {
  /** When set, used as the authenticated send/verify path (settings / checkout). */
  mode?: "account" | "public-hint";
  initialMobile?: string;
  onVerified?: (mobile: string) => void;
  title?: string;
  hint?: string;
};

export function MobileOtpPanel({
  mode = "account",
  initialMobile = "",
  onVerified,
  title = "Verify mobile number",
  hint,
}: Props) {
  const [phoneCountry, setPhoneCountry] = useState<PhoneCountry>(DEFAULT_PHONE_COUNTRY);
  const [mobile, setMobile] = useState(() =>
    normalizeNationalNumber(initialMobile.replace(/\D/g, "").slice(-10), DEFAULT_PHONE_COUNTRY),
  );
  const [channel, setChannel] = useState<"SMS" | "WHATSAPP">("WHATSAPP");
  const [channelSeeded, setChannelSeeded] = useState(false);
  const [otp, setOtp] = useState("");
  const [challenge, setChallenge] = useState<MobileOtpChallenge | null>(null);
  const [error, setError] = useState("");
  const [info, setInfo] = useState("");

  const caps = useQuery({
    queryKey: ["mobile-otp-capabilities", mode],
    queryFn: async () => {
      const path = mode === "account" ? "/me/mobile/otp/capabilities" : "/auth/mobile-otp/capabilities";
      return (await api.get(path)).data.data as MobileOtpCapabilities;
    },
    staleTime: 60_000,
  });

  const smsReady = Boolean(caps.data?.smsReady);
  const waReady = Boolean(caps.data?.whatsappReady);
  const anyReady = smsReady || waReady;

  useEffect(() => {
    if (!caps.data || channelSeeded) return;
    setChannel(caps.data.whatsappReady ? "WHATSAPP" : caps.data.smsReady ? "SMS" : "WHATSAPP");
    setChannelSeeded(true);
  }, [caps.data, channelSeeded]);

  const send = useMutation({
    mutationFn: async () => {
      if (mode !== "account") {
        throw new Error("Send OTP from Settings after sign-in when templates are ready.");
      }
      const mobileError = validateNationalNumber(phoneCountry, mobile);
      if (mobileError) {
        throw new Error(mobileError);
      }
      const { data } = await api.post<ApiResponse<MobileOtpChallenge>>("/me/mobile/otp/send", {
        mobile: toApiMobile(phoneCountry, mobile),
        channel: phoneCountry.iso !== "IN" && waReady ? "WHATSAPP" : channel,
      });
      return data.data;
    },
    onSuccess: (row) => {
      setChallenge(row);
      setOtp("");
      setError("");
      setInfo(row.deliveryNote || `Code sent via ${row.channel || channel}`);
    },
    onError: (err) => setError(apiErrorMessage(err, "Could not send OTP")),
  });

  const verify = useMutation({
    mutationFn: async () => {
      if (!challenge?.challengeId) throw new Error("Send OTP first");
      await api.post("/me/mobile/otp/verify", { challengeId: challenge.challengeId, otp });
      return mobile;
    },
    onSuccess: (verifiedMobile) => {
      setError("");
      setInfo("Mobile number verified.");
      onVerified?.(verifiedMobile);
    },
    onError: (err) => setError(apiErrorMessage(err, "Invalid OTP")),
  });

  return (
    <div className="space-y-3 rounded-2xl border border-slate-200 bg-slate-50/80 p-4">
      <div>
        <p className="text-sm font-semibold text-slate-900">{title}</p>
        <p className="mt-1 text-xs text-slate-600">
          {hint
            || "OTP can be sent by SMS or WhatsApp. Once the DLT / Meta OTP template is approved and env is set, sends work automatically."}
        </p>
      </div>

      {!anyReady && caps.data && (
        <p className="rounded-xl bg-amber-50 px-3 py-2 text-xs text-amber-900">
          OTP templates are pending approval. {caps.data.smsNote} {caps.data.whatsappNote}
        </p>
      )}

      <div className="block text-sm font-medium text-slate-800">
        <label htmlFor="mobile-national">
          Mobile number <span className="text-rose-700">*</span>
        </label>
        <PhoneNumberField
          countryIso={phoneCountry.iso}
          national={mobile}
          disabled={Boolean(challenge)}
          onCountryChange={(c) => {
            setPhoneCountry(c);
            if (c.iso !== "IN" && waReady) setChannel("WHATSAPP");
          }}
          onNationalChange={setMobile}
        />
      </div>
      <p className="text-xs text-slate-500">
        {phoneCountry.iso === "IN"
          ? `${mobile.length}/10 · Do not type 0 or +91 in the number field.`
          : `${mobile.length} digits · Use WhatsApp for non-India numbers.`}
      </p>

      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          disabled={!waReady}
          onClick={() => setChannel("WHATSAPP")}
          className={`rounded-xl border px-3 py-2 text-xs font-semibold ${
            channel === "WHATSAPP" ? "border-teal-600 bg-white text-teal-900" : "border-slate-200 bg-white/70 text-slate-700"
          } disabled:opacity-40`}
        >
          WhatsApp {waReady ? "" : "(pending template)"}
        </button>
        <button
          type="button"
          disabled={!smsReady || phoneCountry.iso !== "IN"}
          onClick={() => setChannel("SMS")}
          className={`rounded-xl border px-3 py-2 text-xs font-semibold ${
            channel === "SMS" ? "border-teal-600 bg-white text-teal-900" : "border-slate-200 bg-white/70 text-slate-700"
          } disabled:opacity-40`}
        >
          SMS {smsReady ? "" : "(unavailable)"}
        </button>
      </div>

      {error && <p className="text-sm text-rose-700">{error}</p>}
      {info && <p className="text-sm text-teal-800">{info}</p>}

      {mode === "account" && !challenge && (
        <button
          type="button"
          disabled={!anyReady || Boolean(validateNationalNumber(phoneCountry, mobile)) || send.isPending}
          onClick={() => {
            if ((!smsReady && waReady) || phoneCountry.iso !== "IN") setChannel("WHATSAPP");
            send.mutate();
          }}
          className="rounded-xl bg-teal-800 px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
        >
          {send.isPending ? "Sending…" : `Send OTP via ${channel === "WHATSAPP" ? "WhatsApp" : "SMS"}`}
        </button>
      )}

      {challenge && (
        <div className="space-y-2">
          <label className="block text-sm font-medium text-slate-800">
            Enter OTP
            <input
              value={otp}
              onChange={(e) => setOtp(e.target.value.replace(/\D/g, "").slice(0, 8))}
              inputMode="numeric"
              autoComplete="one-time-code"
              className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 tracking-[0.35em]"
            />
          </label>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              disabled={otp.length < 4 || verify.isPending}
              onClick={() => verify.mutate()}
              className="rounded-xl bg-teal-800 px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
            >
              {verify.isPending ? "Verifying…" : "Verify mobile"}
            </button>
            <button
              type="button"
              className="rounded-xl border px-3 py-2.5 text-sm"
              onClick={() => {
                setChallenge(null);
                setOtp("");
                setInfo("");
              }}
            >
              Change number
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
