import { Link } from "react-router-dom";

export function PlanReadOnlyBanner() {
  return (
    <div className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-950">
      <p className="font-semibold">Plan ended — view only</p>
      <p className="mt-1 leading-relaxed">
        You can open store bills, orders, inventory, khata, and products, and download GST bill PDFs and Excel.
        Update, delete, stock changes, and new bills stay locked until you recharge.
      </p>
      <Link to="/subscription" className="mt-2 inline-block font-semibold text-teal-800 underline">
        Recharge plan
      </Link>
    </div>
  );
}
