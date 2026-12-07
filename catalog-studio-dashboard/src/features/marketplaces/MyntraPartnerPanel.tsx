/**
 * Myntra PPMP partner track — credentials come from MMIP ticket, not open signup.
 */
export function MyntraPartnerPanel() {
  return (
    <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
      <div>
        <h2 className="text-lg font-semibold">Myntra (PPMP partner track)</h2>
        <p className="mt-1 text-sm text-slate-500">
          Myntra does not offer open OMS developer signup. Catalog Studio scaffolds the channel; live sync starts after
          Myntra issues <strong>Merchant ID</strong>, <strong>Secret Key</strong>, and <strong>Warehouse ID</strong> via an
          MMIP / account-manager integration ticket.
        </p>
      </div>
      <ol className="list-decimal space-y-1 pl-5 text-xs text-slate-500">
        <li>Identify a pilot PPMP seller (or raise partner OMS ticket for Catalog Studio).</li>
        <li>
          Open{" "}
          <a className="text-teal-700 underline" href="https://mmip.myntrainfo.com/" target="_blank" rel="noreferrer">
            mmip.myntrainfo.com
          </a>{" "}
          and request OMS integration.
        </li>
        <li>
          Paste issued secrets into production env (<code>MYNTRA_*</code>) — see{" "}
          <code>docs/MYNTRA_PARTNER_REGISTRATION.md</code>.
        </li>
        <li>Enable <code>MYNTRA_OMS_ENABLED=true</code> after a single-SKU inventory + test order.</li>
      </ol>
      <p className="rounded-xl bg-amber-50 px-3 py-2 text-xs text-amber-900">
        Status: registration track started — connect UI and live API client ship after credentials arrive.
      </p>
    </section>
  );
}
