import { FormEvent, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, apiErrorMessage } from "../../api/client";

type GstAllowRow = {
  gstin: string;
  note?: string | null;
  storeCount: number;
  createdBy?: number | null;
  createdAt: string;
};

export function GstMultiStoreAdminPage() {
  const qc = useQueryClient();
  const [gstin, setGstin] = useState("");
  const [note, setNote] = useState("");
  const [notice, setNotice] = useState("");

  const list = useQuery({
    queryKey: ["admin-gst-multi-store"],
    queryFn: async () => (await api.get("/wholesale/admin/gst-multi-store")).data.data as GstAllowRow[],
  });

  const save = useMutation({
    mutationFn: async () =>
      (
        await api.post("/wholesale/admin/gst-multi-store", {
          gstin: gstin.trim().toUpperCase(),
          note: note.trim() || undefined,
        })
      ).data,
    onSuccess: async (res) => {
      setNotice(res?.message || "GSTIN saved. Additional supplier accounts can open a store with this GSTIN.");
      setGstin("");
      setNote("");
      await qc.invalidateQueries({ queryKey: ["admin-gst-multi-store"] });
    },
  });

  const revoke = useMutation({
    mutationFn: async (value: string) => api.delete(`/wholesale/admin/gst-multi-store/${encodeURIComponent(value)}`),
    onSuccess: async (res) => {
      setNotice(res.data?.message || "GSTIN removed from the allowlist. Existing stores stay open.");
      await qc.invalidateQueries({ queryKey: ["admin-gst-multi-store"] });
    },
  });

  function submit(event: FormEvent) {
    event.preventDefault();
    setNotice("");
    save.mutate();
  }

  const rows = list.data || [];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">GST multi-store allowlist</h1>
        <p className="mt-1 text-sm text-slate-500">
          Default rule stays one store per GSTIN. Save a GSTIN here, then additional supplier accounts can verify that
          GSTIN and create their own store. Each account still owns only one store. Removing a GSTIN blocks new extra
          stores and leaves existing stores open.
        </p>
      </div>

      <form onSubmit={submit} className="space-y-3 rounded-2xl border bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <label className="block text-sm">
          GSTIN
          <input
            required
            minLength={15}
            maxLength={15}
            value={gstin}
            onChange={(e) => setGstin(e.target.value.toUpperCase())}
            placeholder="27AAPFU0939F1ZV"
            className="mt-1 w-full rounded-xl border px-3 py-2 font-mono text-sm uppercase"
          />
        </label>
        <label className="block text-sm">
          Note (optional)
          <input
            maxLength={500}
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Branch / second brand approved"
            className="mt-1 w-full rounded-xl border px-3 py-2 text-sm"
          />
        </label>
        <button
          type="submit"
          disabled={save.isPending || gstin.trim().length !== 15}
          className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
        >
          {save.isPending ? "Saving..." : "Save GSTIN"}
        </button>
      </form>

      {notice && <p className="rounded-xl bg-teal-50 px-4 py-3 text-sm text-teal-900">{notice}</p>}
      {(save.isError || revoke.isError || list.isError) && (
        <p className="text-sm text-red-600">{apiErrorMessage(save.error || revoke.error || list.error)}</p>
      )}

      <section className="space-y-3">
        <h2 className="text-lg font-semibold">Allowed GSTINs</h2>
        {list.isLoading && <p className="text-sm text-slate-500">Loading allowlist...</p>}
        {!list.isLoading && rows.length === 0 && (
          <p className="text-sm text-slate-500">No GSTIN is allowed for multiple stores yet.</p>
        )}
        {rows.map((row) => (
          <div key={row.gstin} className="rounded-2xl border bg-white p-4 text-sm dark:border-slate-800 dark:bg-slate-900">
            <p className="font-mono font-semibold">{row.gstin}</p>
            <p className="text-slate-500">
              Stores using this GSTIN: {row.storeCount}
              {row.note ? ` · ${row.note}` : ""}
            </p>
            <button
              type="button"
              disabled={revoke.isPending}
              onClick={() => revoke.mutate(row.gstin)}
              className="mt-3 rounded-lg border border-red-300 px-3 py-1.5 text-xs font-semibold text-red-700"
            >
              Remove from allowlist
            </button>
          </div>
        ))}
      </section>
    </div>
  );
}
