import { useEffect, useMemo, useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { Search, UserPlus, X } from "lucide-react";
import { promoCampaignApi } from "./api";
import type { AudienceUserHit } from "./types";

type Props = {
  selected: AudienceUserHit[];
  onChange: (next: AudienceUserHit[]) => void;
  max?: number;
};

export function AudiencePeoplePicker({ selected, onChange, max = 2000 }: Props) {
  const [q, setQ] = useState("");
  const [debounced, setDebounced] = useState("");
  const [paste, setPaste] = useState("");
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    const t = window.setTimeout(() => setDebounced(q.trim()), 300);
    return () => window.clearTimeout(t);
  }, [q]);

  const search = useQuery({
    queryKey: ["promo-audience-users", debounced],
    enabled: debounced.length >= 2,
    queryFn: () => promoCampaignApi.searchAudienceUsers(debounced, 0, 20),
  });

  const resolve = useMutation({
    mutationFn: (lines: string[]) => promoCampaignApi.resolveAudienceContacts(lines),
    onSuccess: (res) => {
      const merged = mergeHits(selected, res.content, max);
      onChange(merged.list);
      setNotice(
        merged.added === 0
          ? "No new matches found for that paste."
          : `Added ${merged.added} people (${merged.list.length} selected).`,
      );
      setPaste("");
    },
  });

  const selectedIds = useMemo(() => new Set(selected.map((s) => s.id)), [selected]);

  function toggle(hit: AudienceUserHit) {
    if (selectedIds.has(hit.id)) {
      onChange(selected.filter((s) => s.id !== hit.id));
      return;
    }
    if (selected.length >= max) {
      setNotice(`You can select up to ${max} people.`);
      return;
    }
    onChange([...selected, hit]);
  }

  function remove(id: number) {
    onChange(selected.filter((s) => s.id !== id));
  }

  return (
    <div className="space-y-4 rounded-2xl border border-slate-200 bg-slate-50/80 p-4">
      <div>
        <p className="text-sm font-semibold text-slate-900">Pick specific people</p>
        <p className="mt-1 text-xs text-slate-500">
          Search by name, email, or mobile. Or paste a list of emails / mobiles (one per line or comma-separated).
          Perfect for sending to exactly 20 people.
        </p>
      </div>

      <label className="block text-sm">
        <span className="text-slate-600">Search</span>
        <div className="relative mt-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
          <input
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="Type at least 2 characters…"
            className="w-full rounded-xl border border-slate-200 bg-white py-2 pl-9 pr-3 text-sm"
          />
        </div>
      </label>

      {debounced.length >= 2 && (
        <div className="max-h-56 overflow-y-auto rounded-xl border border-slate-200 bg-white">
          {search.isLoading && <p className="p-3 text-sm text-slate-500">Searching…</p>}
          {!search.isLoading && (search.data?.content || []).length === 0 && (
            <p className="p-3 text-sm text-slate-500">No matches.</p>
          )}
          {(search.data?.content || []).map((hit) => {
            const on = selectedIds.has(hit.id);
            return (
              <button
                key={hit.id}
                type="button"
                onClick={() => toggle(hit)}
                className={`flex w-full items-start justify-between gap-3 border-b border-slate-100 px-3 py-2 text-left text-sm last:border-0 hover:bg-slate-50 ${
                  on ? "bg-teal-50" : ""
                }`}
              >
                <span>
                  <span className="font-medium text-slate-900">{hit.name}</span>
                  <span className="mt-0.5 block text-xs text-slate-500">
                    {hit.email}
                    {hit.mobile ? ` · ${hit.mobile}` : ""} · {hit.role}
                  </span>
                </span>
                <span className={`shrink-0 text-xs font-semibold ${on ? "text-teal-800" : "text-slate-400"}`}>
                  {on ? "Selected" : "Add"}
                </span>
              </button>
            );
          })}
        </div>
      )}

      <label className="block text-sm">
        <span className="text-slate-600">Paste emails / mobiles</span>
        <textarea
          rows={3}
          value={paste}
          onChange={(e) => setPaste(e.target.value)}
          placeholder={"seller1@shop.com\n9876543210\nbuyer@example.com"}
          className="mt-1 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm"
        />
      </label>
      <button
        type="button"
        disabled={!paste.trim() || resolve.isPending}
        onClick={() => resolve.mutate(paste.split(/\r?\n/))}
        className="inline-flex items-center gap-2 rounded-xl border border-teal-700 px-3 py-2 text-sm font-semibold text-teal-800 disabled:opacity-50"
      >
        <UserPlus className="h-4 w-4" />
        {resolve.isPending ? "Matching…" : "Add from paste"}
      </button>

      {notice ? <p className="text-xs text-teal-800">{notice}</p> : null}

      <div>
        <div className="mb-2 flex items-center justify-between gap-2">
          <p className="text-sm font-medium text-slate-800">
            Selected · {selected.length}
            {selected.length > 0 ? ` (will bill for ${selected.length})` : ""}
          </p>
          {selected.length > 0 && (
            <button
              type="button"
              onClick={() => onChange([])}
              className="text-xs font-medium text-slate-500 hover:text-rose-700"
            >
              Clear all
            </button>
          )}
        </div>
        {selected.length === 0 ? (
          <p className="rounded-xl border border-dashed border-slate-200 bg-white p-4 text-center text-sm text-slate-500">
            No one selected yet. Search or paste contacts above.
          </p>
        ) : (
          <div className="flex max-h-48 flex-wrap gap-2 overflow-y-auto rounded-xl border border-slate-200 bg-white p-2">
            {selected.map((hit) => (
              <span
                key={hit.id}
                className="inline-flex max-w-full items-center gap-1 rounded-full border border-slate-200 bg-slate-50 py-1 pl-2.5 pr-1 text-xs text-slate-800"
              >
                <span className="truncate">{hit.name || hit.email}</span>
                <button
                  type="button"
                  onClick={() => remove(hit.id)}
                  className="rounded-full p-0.5 text-slate-400 hover:bg-slate-200 hover:text-slate-700"
                  aria-label={`Remove ${hit.name}`}
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              </span>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

function mergeHits(existing: AudienceUserHit[], incoming: AudienceUserHit[], max: number) {
  const map = new Map<number, AudienceUserHit>();
  for (const hit of existing) map.set(hit.id, hit);
  let added = 0;
  for (const hit of incoming) {
    if (map.has(hit.id)) continue;
    if (map.size >= max) break;
    map.set(hit.id, hit);
    added += 1;
  }
  return { list: Array.from(map.values()), added };
}
