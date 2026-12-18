import { Link } from "react-router-dom";
import { Building2, CheckCircle2, Smartphone } from "lucide-react";
import { useI18n } from "../../i18n/LanguageProvider";

/** Shown when Google Sign-In is used before Create account (company-standard CTA). */
export function GoogleAccountRequiredCard({
  variant = "needsAccount",
}: {
  variant?: "needsAccount" | "completeRegistration";
}) {
  const { t } = useI18n();
  const title =
    variant === "completeRegistration"
      ? t("google.completeTitle")
      : t("google.needsTitle");
  const body =
    variant === "completeRegistration"
      ? t("google.completeBody")
      : t("google.needsBody");

  return (
    <div
      role="status"
      className="overflow-hidden rounded-xl border border-teal-200/80 bg-gradient-to-br from-teal-50 via-white to-slate-50 shadow-sm"
    >
      <div className="border-b border-teal-100/80 bg-teal-800 px-4 py-3">
        <p className="text-sm font-semibold tracking-tight text-white">{title}</p>
        <p className="mt-0.5 text-xs text-teal-100/90">{t("google.brandLine")}</p>
      </div>
      <div className="space-y-4 px-4 py-4">
        <p className="text-sm leading-relaxed text-slate-700">{body}</p>
        <ul className="space-y-2.5 text-sm text-slate-700">
          <li className="flex gap-2.5">
            <Building2 className="mt-0.5 h-4 w-4 shrink-0 text-teal-800" aria-hidden />
            <span>{t("google.needBusiness")}</span>
          </li>
          <li className="flex gap-2.5">
            <Smartphone className="mt-0.5 h-4 w-4 shrink-0 text-teal-800" aria-hidden />
            <span>{t("google.needMobile")}</span>
          </li>
          <li className="flex gap-2.5">
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-teal-800" aria-hidden />
            <span>{t("google.thenGoogle")}</span>
          </li>
        </ul>
        <Link
          to="/register"
          className="inline-flex w-full items-center justify-center rounded-md bg-teal-800 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-teal-900"
        >
          {t("login.create")}
        </Link>
        <p className="text-center text-xs text-slate-500">{t("google.haveAccountHint")}</p>
      </div>
    </div>
  );
}
