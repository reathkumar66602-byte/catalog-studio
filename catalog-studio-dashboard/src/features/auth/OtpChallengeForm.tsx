import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent, type ClipboardEvent } from "react";
import { Mail, MessageSquare, Smartphone } from "lucide-react";
import { api, apiErrorMessage } from "../../api/client";
import type { ApiResponse, AuthFlow } from "../../types";
import { useI18n } from "../../i18n/LanguageProvider";

const OTP_LEN = 6;

export function OtpChallengeForm({
  challenge,
  onVerified,
  onBack,
}: {
  challenge: AuthFlow;
  onVerified: (flow: AuthFlow) => void;
  onBack: () => void;
}) {
  const { t } = useI18n();
  const [digits, setDigits] = useState<string[]>(() => Array(OTP_LEN).fill(""));
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [resending, setResending] = useState(false);
  const inputsRef = useRef<(HTMLInputElement | null)[]>([]);
  const destination = challenge.maskedDestination || challenge.maskedEmail || t("enq.email");
  const [channel, setChannel] = useState((challenge.channel || "EMAIL").toUpperCase());
  const [info, setInfo] = useState(
    challenge.deliveryNote || t("otp.sent", { email: destination }),
  );

  // New challenge (email → mobile) must never keep the previous OTP or old delivery note.
  useEffect(() => {
    setDigits(Array(OTP_LEN).fill(""));
    setError("");
    setChannel((challenge.channel || "EMAIL").toUpperCase());
    setInfo(challenge.deliveryNote || t("otp.sent", { email: destination }));
    inputsRef.current[0]?.focus();
  }, [challenge.challengeId, challenge.deliveryNote, challenge.channel, destination, t]);

  const otp = digits.join("");

  async function verifyCode(code: string) {
    if (code.length < 4 || loading) return;
    setLoading(true);
    setError("");
    try {
      const { data } = await api.post<ApiResponse<AuthFlow>>("/auth/otp/verify", {
        challengeId: challenge.challengeId,
        otp: code,
      });
      onVerified(data.data);
    } catch (err) {
      setError(apiErrorMessage(err, t("otp.verify")));
      setDigits(Array(OTP_LEN).fill(""));
      inputsRef.current[0]?.focus();
    } finally {
      setLoading(false);
    }
  }

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    await verifyCode(otp);
  }

  async function resend() {
    if (resending || loading) return;
    setError("");
    setResending(true);
    try {
      const { data } = await api.post<ApiResponse<{
        maskedEmail?: string;
        maskedDestination?: string;
        deliveryNote?: string;
        channel?: string;
      }>>("/auth/otp/resend", {
        challengeId: challenge.challengeId,
      });
      const dest = data.data.maskedDestination || data.data.maskedEmail || challenge.maskedEmail || "";
      if (data.data.channel) {
        setChannel(data.data.channel.toUpperCase());
      }
      setDigits(Array(OTP_LEN).fill(""));
      setInfo(data.data.deliveryNote || t("otp.sent", { email: dest }));
      inputsRef.current[0]?.focus();
    } catch (err) {
      setError(apiErrorMessage(err, t("enq.fail")));
    } finally {
      setResending(false);
    }
  }

  function setDigitAt(index: number, value: string) {
    const next = [...digits];
    next[index] = value;
    setDigits(next);
    if (value && index < OTP_LEN - 1) {
      inputsRef.current[index + 1]?.focus();
    }
    const code = next.join("");
    if (code.length === OTP_LEN && next.every(Boolean)) {
      void verifyCode(code);
    }
  }

  function onDigitChange(index: number, raw: string) {
    const cleaned = raw.replace(/\D/g, "");
    if (!cleaned) {
      setDigitAt(index, "");
      return;
    }
    if (cleaned.length > 1) {
      // Paste into a single box — distribute across remaining slots
      const chars = cleaned.slice(0, OTP_LEN - index).split("");
      const next = [...digits];
      chars.forEach((ch, i) => {
        next[index + i] = ch;
      });
      setDigits(next);
      const focusAt = Math.min(index + chars.length, OTP_LEN - 1);
      inputsRef.current[focusAt]?.focus();
      const code = next.join("");
      if (code.length === OTP_LEN && next.every(Boolean)) {
        void verifyCode(code);
      }
      return;
    }
    setDigitAt(index, cleaned);
  }

  function onKeyDown(index: number, event: KeyboardEvent<HTMLInputElement>) {
    if (event.key === "Backspace" && !digits[index] && index > 0) {
      event.preventDefault();
      setDigitAt(index - 1, "");
      inputsRef.current[index - 1]?.focus();
    }
    if (event.key === "ArrowLeft" && index > 0) {
      inputsRef.current[index - 1]?.focus();
    }
    if (event.key === "ArrowRight" && index < OTP_LEN - 1) {
      inputsRef.current[index + 1]?.focus();
    }
  }

  function onPaste(event: ClipboardEvent<HTMLInputElement>) {
    event.preventDefault();
    const pasted = event.clipboardData.getData("text").replace(/\D/g, "").slice(0, OTP_LEN);
    if (!pasted) return;
    const next = Array(OTP_LEN).fill("");
    pasted.split("").forEach((ch, i) => {
      next[i] = ch;
    });
    setDigits(next);
    inputsRef.current[Math.min(pasted.length, OTP_LEN) - 1]?.focus();
    if (pasted.length === OTP_LEN) {
      void verifyCode(pasted);
    }
  }

  const isEmail = channel === "EMAIL";
  const isWhatsApp = channel === "WHATSAPP";
  const title = isEmail
    ? "Verify your email"
    : isWhatsApp
      ? "Verify your mobile"
      : "Verify your mobile";
  const channelLabel = isEmail ? "email" : isWhatsApp ? "WhatsApp" : "SMS";
  const Icon = isEmail ? Mail : isWhatsApp ? MessageSquare : Smartphone;

  return (
    <form onSubmit={onSubmit} className="space-y-5" key={challenge.challengeId}>
      <div className="flex items-start gap-3">
        <div className="mt-0.5 flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-teal-50 text-teal-800">
          <Icon size={18} strokeWidth={2} />
        </div>
        <div className="min-w-0">
          <h2 className="text-xl font-semibold tracking-tight text-slate-900">{title}</h2>
          <p className="mt-1 text-sm leading-relaxed text-slate-600">{info}</p>
          <p className="mt-1 text-xs text-slate-500">
            Sent via {channelLabel} to <span className="font-medium text-slate-700">{destination}</span>
          </p>
        </div>
      </div>

      {error && <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>}

      <div>
        <p className="mb-2 text-sm font-medium text-slate-800">
          {t("otp.label")} <span className="text-rose-700">*</span>
        </p>
        <div className="flex flex-wrap gap-2 sm:gap-2.5" onPaste={onPaste}>
          {digits.map((digit, index) => (
            <input
              key={index}
              ref={(el) => {
                inputsRef.current[index] = el;
              }}
              value={digit}
              onChange={(e) => onDigitChange(index, e.target.value)}
              onKeyDown={(e) => onKeyDown(index, e)}
              inputMode="numeric"
              autoComplete={index === 0 ? "one-time-code" : "off"}
              aria-label={`Digit ${index + 1}`}
              maxLength={OTP_LEN}
              className="h-12 w-10 rounded-lg border border-slate-300 bg-white text-center text-lg font-semibold tracking-wide text-slate-900 shadow-sm outline-none transition focus:border-teal-700 focus:ring-2 focus:ring-teal-700/15 sm:h-14 sm:w-12"
            />
          ))}
        </div>
      </div>

      <div className="flex flex-wrap items-center gap-3 pt-1">
        <button
          disabled={loading || otp.length < 4}
          className="rounded-md bg-teal-800 px-5 py-2.5 text-sm font-medium text-white hover:bg-teal-900 disabled:opacity-60"
        >
          {loading ? t("otp.verifying") : t("otp.verify")}
        </button>
        <button
          type="button"
          onClick={() => void resend()}
          disabled={resending || loading}
          className="rounded-md border border-slate-300 bg-white px-4 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-60"
        >
          {resending ? "Sending…" : t("otp.resend")}
        </button>
        <button type="button" onClick={onBack} className="px-2 py-2.5 text-sm text-slate-500 hover:text-slate-700">
          {t("otp.back")}
        </button>
      </div>
    </form>
  );
}
