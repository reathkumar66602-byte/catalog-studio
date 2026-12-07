import { useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiErrorMessage } from "../../api/client";
import { promoCampaignApi } from "../promocampaigns/api";
import type { InterestCategory, MarketingConsent, PromoChannel } from "../promocampaigns/types";

function flatten(tree: InterestCategory[], depth = 0): Array<InterestCategory & { depth: number }> {
  return tree.flatMap((item) => [
    { ...item, depth },
    ...flatten(item.children || [], depth + 1),
  ]);
}

export function ShoppingInterestsPage() {
  const qc = useQueryClient();
  const [selected, setSelected] = useState<string[]>([]);
  const [error, setError] = useState("");
  const [saved, setSaved] = useState(false);

  const tree = useQuery({
    queryKey: ["interest-tree"],
    queryFn: () => promoCampaignApi.interests(),
  });

  const mine = useQuery({
    queryKey: ["my-interests"],
    queryFn: async () => {
      const rows = await promoCampaignApi.myInterests();
      setSelected(rows.map((row) => row.uuid));
      return rows;
    },
  });

  const consents = useQuery({
    queryKey: ["marketing-consents"],
    queryFn: () => promoCampaignApi.marketingConsents(),
  });

  const saveInterests = useMutation({
    mutationFn: () => promoCampaignApi.updateMyInterests(selected),
    onSuccess: () => {
      setSaved(true);
      setError("");
      qc.invalidateQueries({ queryKey: ["my-interests"] });
    },
    onError: (err) => setError(apiErrorMessage(err, "Could not save interests")),
  });

  const saveConsent = useMutation({
    mutationFn: ({
      channel,
      status,
    }: {
      channel: PromoChannel;
      status: MarketingConsent["status"];
    }) => promoCampaignApi.updateMarketingConsent(channel, status),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["marketing-consents"] }),
    onError: (err) => setError(apiErrorMessage(err, "Could not update consent")),
  });

  const options = useMemo(() => flatten(tree.data || []), [tree.data]);

  function toggle(uuid: string) {
    setSaved(false);
    setSelected((prev) => (prev.includes(uuid) ? prev.filter((id) => id !== uuid) : [...prev, uuid]));
  }

  return (
    <div className="mx-auto max-w-4xl space-y-8">
      <div>
        <h1 className="text-2xl font-semibold text-slate-900">Shopping interests</h1>
        <p className="mt-1 text-sm text-slate-600">
          Choose categories you care about. Campaign creators can target these interests. You can also
          manage marketing consent per channel.
        </p>
      </div>

      {error && <p className="rounded-xl bg-rose-50 px-3 py-2 text-sm text-rose-700">{error}</p>}
      {saved && <p className="rounded-xl bg-emerald-50 px-3 py-2 text-sm text-emerald-700">Interests saved.</p>}

      <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-6">
        <div className="flex items-center justify-between gap-3">
          <h2 className="text-lg font-semibold">Interest categories</h2>
          <button
            type="button"
            className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
            disabled={saveInterests.isPending || mine.isLoading}
            onClick={() => saveInterests.mutate()}
          >
            {saveInterests.isPending ? "Saving…" : "Save interests"}
          </button>
        </div>
        {(tree.isLoading || mine.isLoading) && <p className="text-sm text-slate-500">Loading…</p>}
        <div className="max-h-[28rem] space-y-1 overflow-y-auto rounded-xl border border-slate-100 p-3">
          {options.map((item) => (
            <label
              key={item.uuid}
              className="flex cursor-pointer items-center gap-2 rounded-lg px-2 py-1.5 text-sm hover:bg-slate-50"
              style={{ paddingLeft: `${0.5 + item.depth * 1.25}rem` }}
            >
              <input
                type="checkbox"
                checked={selected.includes(item.uuid)}
                onChange={() => toggle(item.uuid)}
              />
              <span className={item.depth === 0 ? "font-semibold text-slate-800" : "text-slate-700"}>
                {item.name}
              </span>
            </label>
          ))}
        </div>
        <p className="text-xs text-slate-500">{selected.length} selected</p>
      </section>

      <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-6">
        <h2 className="text-lg font-semibold">Marketing consent</h2>
        <p className="text-sm text-slate-600">
          Opt out of a channel to stop promotional campaigns on that channel. Transactional messages are
          unaffected.
        </p>
        <div className="grid gap-3 sm:grid-cols-3">
          {(consents.data || ([
            { channel: "EMAIL", status: "UNKNOWN" },
            { channel: "WHATSAPP", status: "UNKNOWN" },
            { channel: "SMS", status: "UNKNOWN" },
          ] as MarketingConsent[])).map((row) => (
            <div key={row.channel} className="rounded-xl bg-slate-50 p-3 text-sm">
              <div className="font-semibold text-slate-800">{row.channel}</div>
              <div className="mt-1 text-xs text-slate-500">Current: {row.status}</div>
              <div className="mt-3 flex gap-2">
                <button
                  type="button"
                  className="rounded-lg bg-emerald-700 px-2.5 py-1 text-xs font-semibold text-white"
                  onClick={() => saveConsent.mutate({ channel: row.channel, status: "OPTED_IN" })}
                >
                  Opt in
                </button>
                <button
                  type="button"
                  className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700"
                  onClick={() => saveConsent.mutate({ channel: row.channel, status: "OPTED_OUT" })}
                >
                  Opt out
                </button>
              </div>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
