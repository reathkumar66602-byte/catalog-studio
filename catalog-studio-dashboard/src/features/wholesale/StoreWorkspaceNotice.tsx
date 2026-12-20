import axios from "axios";
import { Link } from "react-router-dom";
import { isStoreSeatMember, isStoreSeatSession, type WholesaleStore } from "./wholesale";

export function storeHttpStatus(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.status : undefined;
}

export function StoreWorkspaceNotice({
  error,
  store,
  action,
}: {
  error: unknown;
  store?: WholesaleStore | null;
  action: string;
}) {
  const status = storeHttpStatus(error);
  if (status !== 402 && status !== 403) return null;
  const seat = isStoreSeatMember(store) || isStoreSeatSession();
  const title =
    status === 402
      ? "Store plan is inactive"
      : seat
        ? `You do not have access to ${action}`
        : "Supplier plan required";
  const body =
    status === 402
      ? "This store seat uses the owner’s supplier plan. Ask the store owner to recharge."
      : seat
        ? `Your store role cannot open ${action}. Ask the store owner if you need a different role.`
        : "A supplier plan is required to use this store tool.";
  return (
    <div className="mx-auto max-w-2xl space-y-3 rounded-2xl border border-amber-200 bg-amber-50 p-6 text-sm text-amber-950">
      <p className="text-base font-semibold">{title}</p>
      <p>{body}</p>
      {!seat && status !== 402 && (
        <Link to="/subscription" className="inline-block rounded-xl bg-teal-700 px-4 py-2 font-semibold text-white">
          View plans
        </Link>
      )}
    </div>
  );
}
