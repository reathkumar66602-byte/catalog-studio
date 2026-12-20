import { useMutation, useQueryClient } from "@tanstack/react-query";
import { AlertTriangle } from "lucide-react";
import { api, apiErrorMessage } from "../../api/client";
import { formatDateTime, type WholesaleStore } from "./wholesale";

type Props = {
  store: WholesaleStore;
};

export function StoreLifecycleBanner({ store }: Props) {
  const qc = useQueryClient();
  const revoke = useMutation({
    mutationFn: async () => (await api.post("/wholesale/supplier/store/deletion-revoke")).data.data as WholesaleStore,
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ["ws-supplier-store"] });
    },
  });

  if (store.dataHidden) {
    return (
      <div className="mb-4 rounded-2xl border border-slate-300 bg-slate-50 px-4 py-3 text-sm text-slate-700 dark:border-slate-700 dark:bg-slate-900/60 dark:text-slate-200">
        <p className="font-semibold">Store closed</p>
        <p className="mt-1">
          Your store data is no longer available in the app. It will be permanently deleted from our systems
          {store.purgeAfter ? ` on ${formatDateTime(store.purgeAfter)}` : " after the retention period"}.
        </p>
      </div>
    );
  }

  if (store.status !== "CLOSING" && !store.readOnly) {
    return null;
  }

  return (
    <div className="mb-4 rounded-2xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-950 dark:border-amber-800 dark:bg-amber-950/40 dark:text-amber-100">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex gap-2">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <div>
            <p className="font-semibold">Store scheduled for deletion</p>
            <p className="mt-1">
              You can view data but cannot make changes.
              {store.deletionVisibleUntil
                ? ` Revoke until ${formatDateTime(store.deletionVisibleUntil)}.`
                : null}{" "}
              After that the store is hidden; all store data is purged
              {store.purgeAfter ? ` on ${formatDateTime(store.purgeAfter)}` : " after 90 days"}.
            </p>
            {revoke.isError && <p className="mt-1 text-red-700">{apiErrorMessage(revoke.error)}</p>}
          </div>
        </div>
        {store.deletionRevocable && (
          <button
            type="button"
            disabled={revoke.isPending}
            onClick={() => revoke.mutate()}
            className="rounded-xl bg-amber-800 px-3 py-1.5 text-xs font-semibold text-white hover:bg-amber-900 disabled:opacity-50"
          >
            {revoke.isPending ? "Revoking…" : "Revoke deletion"}
          </button>
        )}
      </div>
    </div>
  );
}
