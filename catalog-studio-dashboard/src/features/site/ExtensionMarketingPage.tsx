import { Link } from "react-router-dom";
import { EnquiryForm } from "./EnquiryForm";
import { PublicToolShell } from "./MarketingLayout";
import { useSite } from "./useSite";
import { useI18n } from "../../i18n/LanguageProvider";
import { PublicToolGuide } from "../../seo/PublicToolGuide";

export function ExtensionMarketingPage() {
  const site = useSite();
  const { t } = useI18n();
  return (
    <PublicToolShell>
      <div className="mx-auto max-w-3xl rounded-3xl border border-slate-200 bg-white p-6 shadow-sm md:p-8">
        <h1 className="text-3xl font-semibold">{t("extm.title")}</h1>
        <p className="mt-3 text-sm leading-relaxed text-slate-600">
          {t("extm.body")}
        </p>
        <ol className="mt-5 list-decimal space-y-2 pl-5 text-sm text-slate-600">
          <li>{t("extm.step1")}</li>
          <li>{t("extm.step2")}</li>
          <li>{t("extm.step3")}</li>
          <li>{t("extm.step4")}</li>
        </ol>
        <div className="mt-6 flex flex-wrap gap-3">
          <Link to="/login" className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold">
            {t("login.submit")}
          </Link>
          <Link to="/register" className="rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-semibold text-white">
            {t("register.submit")}
          </Link>
        </div>
      </div>
      <PublicToolGuide path="/chrome-extension" />
    </PublicToolShell>
  );
}

export function ContactPage() {
  const site = useSite();
  const { t } = useI18n();
  return (
    <PublicToolShell>
      <div className="mx-auto max-w-3xl space-y-6">
        <div>
          <h1 className="text-3xl font-semibold">{t("contact.title")}</h1>
          <p className="mt-2 text-slate-600">
            {t("contact.body", { email: site.support.email })}
            {site.support.phone ? ` ${site.support.phone}` : ""}
          </p>
          <p className="mt-2 text-sm text-slate-500">
            For formal complaints see the{" "}
            <Link className="font-medium text-teal-700" to="/grievance">
              Grievance Officer
            </Link>{" "}
            page.
          </p>
        </div>
        <EnquiryForm />
      </div>
      <PublicToolGuide path="/contact" />
    </PublicToolShell>
  );
}

export function PrivacyPolicyPage() {
  const site = useSite();
  return (
    <PublicToolShell>
      <article className="mx-auto max-w-3xl space-y-5 rounded-3xl border border-slate-200 bg-white p-6 text-sm leading-relaxed text-slate-700 shadow-sm md:p-8">
        <h1 className="text-3xl font-semibold text-slate-900">Privacy policy</h1>
        <p>Last updated: 8 December 2026</p>
        <p>
          Catalog Studio ({site.branding.siteName}) provides a seller workspace at{" "}
          <a className="font-medium text-teal-700" href="https://www.catalogstudio.in">
            www.catalogstudio.in
          </a>{" "}
          and the Catalog Studio Autofill Chrome extension. This page describes what we collect and how that data is
          used under applicable Indian law including the Digital Personal Data Protection Act, 2023 (DPDP) principles.
        </p>
        <h2 className="text-lg font-semibold text-slate-900">What we collect</h2>
        <ul className="list-disc space-y-2 pl-5">
          <li>Account details: name, email, mobile, business/GST billing fields you enter.</li>
          <li>Product photos, AI analysis results, inventory SKUs, and marketplace order mirrors you sync.</li>
          <li>
            Shipping-label PDFs you upload to Label Crop. They are processed in memory to build the print file and are
            not stored.
          </li>
          <li>Extension pairing keys (stored hashed) and listing fields you choose to fill.</li>
          <li>
            Optional marketplace panel credentials (for example Meesho panel login) when you connect OMS features —
            stored encrypted at rest, used only to sync orders/stock/labels on your behalf.
          </li>
          <li>Marketing consent status per channel (email / WhatsApp / SMS) with legal version and timestamp.</li>
        </ul>
        <h2 className="text-lg font-semibold text-slate-900">What we do not do</h2>
        <ul className="list-disc space-y-2 pl-5">
          <li>We never auto-submit a marketplace listing. You review filled fields and submit yourself.</li>
          <li>We do not sell personal data.</li>
          <li>Card payments are handled by Cashfree; Catalog Studio does not store full card numbers.</li>
        </ul>
        <h2 className="text-lg font-semibold text-slate-900">Your rights</h2>
        <p>
          You may request access, correction, or deletion of your account from Settings (deactivate → purge after 15
          days) or by emailing{" "}
          <a className="font-medium text-teal-700" href={`mailto:${site.support.email}`}>
            {site.support.email}
          </a>
          . See also{" "}
          <Link className="font-medium text-teal-700" to="/grievance">
            Grievance Officer
          </Link>
          .
        </p>
        <h2 className="text-lg font-semibold text-slate-900">Retention</h2>
        <p>
          Account data is kept while your account is active. Deactivated accounts are purged after about 15 days.
          Wholesale tax bills are retained per configured retention (default 365 days) for GST record-keeping.
        </p>
        <h2 className="text-lg font-semibold text-slate-900">Contact</h2>
        <p>
          Questions:{" "}
          <a className="font-medium text-teal-700" href={`mailto:${site.support.email}`}>
            {site.support.email}
          </a>
        </p>
      </article>
    </PublicToolShell>
  );
}
