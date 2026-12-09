import { Link } from "react-router-dom";
import { PublicToolShell } from "./MarketingLayout";
import { useSite } from "./useSite";

export function TermsOfServicePage() {
  const site = useSite();
  return (
    <PublicToolShell>
      <article className="mx-auto max-w-3xl space-y-5 rounded-3xl border border-slate-200 bg-white p-6 text-sm leading-relaxed text-slate-700 shadow-sm md:p-8">
        <h1 className="text-3xl font-semibold text-slate-900">Terms of Service</h1>
        <p>Last updated: 8 December 2026</p>
        <p>
          These Terms govern use of {site.branding.siteName} (Catalog Studio) at www.catalogstudio.in, including the
          seller dashboard, APIs, and Chrome extension. By creating an account or using the service you agree to these
          Terms and our <Link className="text-teal-700" to="/privacy">Privacy Policy</Link>.
        </p>
        <h2 className="text-lg font-semibold text-slate-900">Service</h2>
        <p>
          Catalog Studio is a seller productivity and OMS workspace. AI analysis, listing autofill, inventory, and
          marketplace sync are tools that assist you. You remain responsible for listing accuracy, pricing, GST, and
          marketplace compliance. We never submit a marketplace listing without your action.
        </p>
        <h2 className="text-lg font-semibold text-slate-900">Accounts and plans</h2>
        <p>
          You must provide accurate registration details and keep credentials secure. Paid plans renew per your
          subscription. Fees are generally non-refundable except as stated in the{" "}
          <Link className="text-teal-700" to="/refund-policy">Refund Policy</Link> or required by law.
        </p>
        <h2 className="text-lg font-semibold text-slate-900">Acceptable use</h2>
        <ul className="list-disc space-y-2 pl-5">
          <li>Do not abuse APIs, scrape beyond licensed use, or attempt unauthorized access.</li>
          <li>Do not upload illegal, infringing, or harmful content.</li>
          <li>Do not use Catalog Studio to violate marketplace seller policies or Indian law.</li>
        </ul>
        <h2 className="text-lg font-semibold text-slate-900">Liability</h2>
        <p>
          The service is provided “as is”. To the extent permitted by law, Catalog Studio is not liable for marketplace
          account actions, lost sales, or third-party outages. Nothing in these Terms limits rights that cannot be
          waived under applicable Indian consumer law.
        </p>
        <h2 className="text-lg font-semibold text-slate-900">Contact</h2>
        <p>
          Support:{" "}
          <a className="font-medium text-teal-700" href={`mailto:${site.support.email}`}>
            {site.support.email}
          </a>
          . Grievance process: <Link className="text-teal-700" to="/grievance">Grievance Officer</Link>.
        </p>
      </article>
    </PublicToolShell>
  );
}

export function RefundPolicyPage() {
  const site = useSite();
  return (
    <PublicToolShell>
      <article className="mx-auto max-w-3xl space-y-5 rounded-3xl border border-slate-200 bg-white p-6 text-sm leading-relaxed text-slate-700 shadow-sm md:p-8">
        <h1 className="text-3xl font-semibold text-slate-900">Refund &amp; cancellation policy</h1>
        <p>Last updated: 8 December 2026</p>
        <p>
          Subscription and campaign payments are processed by Cashfree. Card data is not stored on Catalog Studio
          servers.
        </p>
        <h2 className="text-lg font-semibold text-slate-900">Subscriptions</h2>
        <ul className="list-disc space-y-2 pl-5">
          <li>You may stop renewal by not recharging after the current paid period ends.</li>
          <li>Unused AI quotas or plan days are generally non-refundable once the period has started.</li>
          <li>Duplicate or failed charges confirmed by Cashfree may be refunded after verification.</li>
        </ul>
        <h2 className="text-lg font-semibold text-slate-900">Promo campaigns</h2>
        <p>
          Campaign advertising payments follow the campaign invoice and refund dry-run rules. Approved refunds are
          processed to the original payment method where Cashfree supports it.
        </p>
        <h2 className="text-lg font-semibold text-slate-900">How to request</h2>
        <p>
          Email{" "}
          <a className="font-medium text-teal-700" href={`mailto:${site.support.email}`}>
            {site.support.email}
          </a>{" "}
          with your registered email, payment reference, and reason. We aim to respond within 3 business days.
        </p>
      </article>
    </PublicToolShell>
  );
}

export function GrievanceOfficerPage() {
  const site = useSite();
  return (
    <PublicToolShell>
      <article className="mx-auto max-w-3xl space-y-5 rounded-3xl border border-slate-200 bg-white p-6 text-sm leading-relaxed text-slate-700 shadow-sm md:p-8">
        <h1 className="text-3xl font-semibold text-slate-900">Grievance Officer</h1>
        <p>Last updated: 8 December 2026</p>
        <p>
          Under the Information Technology (Intermediary Guidelines and Digital Media Ethics Code) Rules, 2021 and for
          Consumer Protection (E-Commerce) Rules, 2020 transparency, Catalog Studio designates the following grievance
          contact for users in India.
        </p>
        <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
          <p className="font-semibold text-slate-900">Grievance Officer</p>
          <p className="mt-2">Name: Support Desk — Catalog Studio (Shritaji)</p>
          <p>
            Email:{" "}
            <a className="font-medium text-teal-700" href={`mailto:${site.support.email}`}>
              {site.support.email}
            </a>
          </p>
          {site.support.phone ? <p>Phone: {site.support.phone}</p> : null}
          <p>Working hours: Mon–Sat, 10:00–18:00 IST</p>
        </div>
        <h2 className="text-lg font-semibold text-slate-900">How we handle complaints</h2>
        <ol className="list-decimal space-y-2 pl-5">
          <li>Send your registered email, order/payment id if any, and a clear description of the issue.</li>
          <li>We acknowledge within 48 hours and aim to resolve within 15 days where practicable.</li>
          <li>For marketplace listing disputes on Meesho, Amazon, Flipkart, or Myntra, also follow that marketplace’s seller help process — Catalog Studio does not replace marketplace grievance channels.</li>
        </ol>
        <p>
          Related: <Link className="text-teal-700" to="/terms">Terms</Link>,{" "}
          <Link className="text-teal-700" to="/privacy">Privacy</Link>,{" "}
          <Link className="text-teal-700" to="/refund-policy">Refunds</Link>,{" "}
          <Link className="text-teal-700" to="/contact">Contact</Link>.
        </p>
      </article>
    </PublicToolShell>
  );
}
