import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { ShieldCheck } from "lucide-react";
import { api } from "../../api/client";
import { useI18n } from "../../i18n/LanguageProvider";

type AccountSecurity = {
  passwordStorage: string;
  passwordReversible: boolean;
  dedicatedDataKey: boolean;
  secretManagerEnabled: boolean;
  marketplaceConnections: number;
  marketplaceSecretsProtected: number;
};

type StoreSecurity = {
  hasStore: boolean;
  panSaved: boolean;
  panEncrypted: boolean;
  bankSaved: boolean;
  bankEncrypted: boolean;
  bankAccountMasked: string | null;
  dedicatedDataKey: boolean;
  quantitiesEncrypted: boolean;
  gstTotalsEncrypted: boolean;
  passwordStorage: string;
};

export function SecurityExplainPage() {
  const { t } = useI18n();
  const account = useQuery({
    queryKey: ["me-security"],
    queryFn: async () => (await api.get("/me/security")).data.data as AccountSecurity,
  });
  const store = useQuery({
    queryKey: ["store-security"],
    queryFn: async () => (await api.get("/wholesale/supplier/security")).data.data as StoreSecurity,
    retry: false,
  });

  const bankLabel = store.data?.bankSaved
    ? store.data.bankEncrypted
      ? t("security.bankEncrypted", { mask: store.data.bankAccountMasked || "****" })
      : t("security.bankPending")
    : t("security.bankEmpty");

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wide text-teal-800">{t("security.kicker")}</p>
        <h1 className="mt-1 text-2xl font-semibold text-slate-900">{t("security.title")}</h1>
        <p className="mt-2 text-sm leading-6 text-slate-600">{t("security.intro")}</p>
      </div>

      <section className="rounded-2xl border border-teal-100 bg-teal-50/60 p-5">
        <div className="flex items-start gap-3">
          <ShieldCheck className="mt-0.5 text-teal-800" size={22} />
          <div>
            <h2 className="font-medium text-teal-950">{t("security.proofTitle")}</h2>
            <p className="mt-1 text-sm text-teal-900/80">{t("security.proofHint")}</p>
          </div>
        </div>
        <ul className="mt-4 space-y-2 text-sm text-slate-800">
          <li>{t("security.passwordProof", { algo: account.data?.passwordStorage || "BCrypt" })}</li>
          <li>
            {account.data
              ? t("security.marketplaceProof", {
                  protected: account.data.marketplaceSecretsProtected,
                  total: account.data.marketplaceConnections,
                })
              : t("security.loading")}
          </li>
          <li>{store.data?.hasStore ? bankLabel : t("security.noStore")}</li>
          <li>
            {store.data?.panSaved
              ? store.data.panEncrypted
                ? t("security.panEncrypted")
                : t("security.panPending")
              : t("security.panEmpty")}
          </li>
        </ul>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="font-medium">{t("security.locksTitle")}</h2>
        <ol className="mt-3 list-decimal space-y-3 pl-5 text-sm leading-6 text-slate-700">
          <li>{t("security.lockPassword")}</li>
          <li>{t("security.lockBank")}</li>
          <li>{t("security.lockMarket")}</li>
          <li>{t("security.lockGst")}</li>
        </ol>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="font-medium">{t("security.whoTitle")}</h2>
        <ul className="mt-3 space-y-2 text-sm leading-6 text-slate-700">
          <li>{t("security.whoOwner")}</li>
          <li>{t("security.whoStaff")}</li>
          <li>{t("security.whoAdmin")}</li>
          <li>{t("security.whoSupport")}</li>
        </ul>
      </section>

      <section className="rounded-2xl border border-amber-100 bg-amber-50/70 p-5">
        <h2 className="font-medium text-amber-950">{t("security.sayTitle")}</h2>
        <p className="mt-2 text-sm leading-6 text-amber-950/90">{t("security.sayBody")}</p>
      </section>

      <p className="text-sm text-slate-600">
        {t("security.help")}{" "}
        <Link className="font-medium text-teal-800 underline" to="/support">
          {t("nav.support")}
        </Link>
      </p>
    </div>
  );
}
