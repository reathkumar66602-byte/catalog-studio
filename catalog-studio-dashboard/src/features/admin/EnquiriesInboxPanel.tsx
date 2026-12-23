import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useState } from "react";
import { api, apiErrorMessage } from "../../api/client";
import type { EnquiryAdminItem, EnquiryInboxPage } from "../site/types";

const STATUSES = ["NEW", "READ", "REPLIED", "ARCHIVED"] as const;
type InboxStatus = (typeof STATUSES)[number] | "ALL";

function statusTone(status: string) {
  if (status === "NEW") return "bg-amber-50 text-amber-800 border-amber-200";
  if (status === "READ") return "bg-sky-50 text-sky-800 border-sky-200";
  if (status === "REPLIED") return "bg-emerald-50 text-emerald-800 border-emerald-200";
  return "bg-slate-100 text-slate-600 border-slate-200";
}

function formatWhen(value?: string | null) {
  if (!value) return "";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString("en-IN");
}

export function EnquiriesInboxPanel() {
  const qc = useQueryClient();
  const [status, setStatus] = useState<InboxStatus>("NEW");
  const [query, setQuery] = useState("");
  const [debounced, setDebounced] = useState("");
  const [page, setPage] = useState(0);
  const [openId, setOpenId] = useState<string | null>(null);
  const [replyDrafts, setReplyDrafts] = useState<Record<string, string>>({});
  const [openReplyId, setOpenReplyId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState("");

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebounced(query.trim());
      setPage(0);
    }, 300);
    return () => window.clearTimeout(timer);
  }, [query]);

  const inbox = useQuery({
    queryKey: ["admin-enquiries", status, debounced, page],
    queryFn: async () =>
      (
        await api.get("/admin/site/enquiries", {
          params: { status, q: debounced || undefined, page, size: 20 },
        })
      ).data.data as EnquiryInboxPage,
    staleTime: 15_000,
  });

  const refresh = () => {
    qc.invalidateQueries({ queryKey: ["admin-enquiries"] });
  };

  const update = useMutation({
    mutationFn: ({ id, nextStatus }: { id: string; nextStatus: string }) =>
      api.post(`/admin/site/enquiries/${id}/status`, { status: nextStatus }),
    onSuccess: refresh,
  });

  const reply = useMutation({
    mutationFn: ({ id, replyBody }: { id: string; replyBody: string }) =>
      api.post(`/admin/site/enquiries/${id}/reply`, { replyBody }),
    onSuccess: async () => {
      setFeedback("Reply sent from support email.");
      setOpenReplyId(null);
      refresh();
    },
    onError: (err) => setFeedback(apiErrorMessage(err, "Could not send reply")),
  });

  const counts = inbox.data?.counts;
  const chips = useMemo(
    () => [
      { id: "NEW" as const, label: "New", count: counts?.newCount },
      { id: "READ" as const, label: "Read", count: counts?.readCount },
      { id: "REPLIED" as const, label: "Replied", count: counts?.repliedCount },
      { id: "ARCHIVED" as const, label: "Archived", count: counts?.archivedCount },
      { id: "ALL" as const, label: "All", count: counts?.all },
    ],
    [counts]
  );

  const rows = inbox.data?.content || [];

  function openEnquiry(item: EnquiryAdminItem) {
    setOpenId((current) => (current === item.id ? null : item.id));
    setFeedback("");
  }

  return (
    <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-medium">Enquiries</h2>
          <p className="mt-1 text-sm text-slate-500">
            New mail is shown first. Filter, search, then reply from the support inbox.
          </p>
        </div>
        <p className="text-sm text-slate-500">
          {inbox.data ? `${inbox.data.totalElements} in this view` : "Loading inbox…"}
        </p>
      </div>

      <div className="flex flex-wrap gap-2">
        {chips.map((chip) => {
          const active = status === chip.id;
          return (
            <button
              key={chip.id}
              type="button"
              onClick={() => {
                setStatus(chip.id);
                setPage(0);
                setOpenId(null);
              }}
              className={`rounded-full border px-3 py-1.5 text-sm ${
                active ? "border-teal-700 bg-teal-700 text-white" : "border-slate-200 bg-white text-slate-700 hover:bg-slate-50"
              }`}
            >
              {chip.label}
              <span className={`ml-1.5 tabular-nums ${active ? "text-teal-50" : "text-slate-400"}`}>
                {chip.count ?? "–"}
              </span>
            </button>
          );
        })}
      </div>

      <input
        value={query}
        onChange={(event) => setQuery(event.target.value)}
        placeholder="Search name, email, store, subject, or message"
        className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm sm:max-w-md"
      />

      {feedback && <p className="text-sm text-teal-800">{feedback}</p>}
      {inbox.isError && <p className="text-sm text-red-600">{apiErrorMessage(inbox.error, "Could not load enquiries")}</p>}
      {inbox.isLoading && <p className="text-sm text-slate-500">Loading enquiries…</p>}
      {!inbox.isLoading && rows.length === 0 && (
        <p className="text-sm text-slate-500">
          {status === "NEW" ? "No new enquiries. Switch to All to review older mail." : "No enquiries match these filters."}
        </p>
      )}

      <div className="space-y-2">
        {rows.map((item) => {
          const expanded = openId === item.id;
          return (
            <article key={item.id} className="rounded-xl border border-slate-200">
              <button
                type="button"
                onClick={() => openEnquiry(item)}
                className="flex w-full flex-wrap items-start justify-between gap-3 px-4 py-3 text-left hover:bg-slate-50"
              >
                <div className="min-w-0">
                  <p className="font-medium text-slate-900">
                    {item.name} · {item.email}
                  </p>
                  <p className="mt-0.5 truncate text-sm text-slate-600">
                    {item.subject || "No subject"} · {item.message}
                  </p>
                  <p className="mt-1 text-xs text-slate-400">
                    {item.storeName || "No store"} · {formatWhen(item.createdAt)}
                  </p>
                </div>
                <span className={`rounded-full border px-2.5 py-0.5 text-xs font-medium ${statusTone(item.status)}`}>
                  {item.status}
                </span>
              </button>

              {expanded && (
                <div className="border-t border-slate-100 px-4 py-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="text-xs text-slate-500">
                      {item.phone ? `Phone ${item.phone}` : "No phone"} · {item.email}
                    </p>
                    <select
                      value={item.status}
                      className="rounded-lg border px-2 py-1 text-sm"
                      onChange={(e) => update.mutate({ id: item.id, nextStatus: e.target.value })}
                    >
                      {STATUSES.map((value) => (
                        <option key={value}>{value}</option>
                      ))}
                    </select>
                  </div>
                  <p className="mt-3 whitespace-pre-wrap text-sm text-slate-700">{item.message}</p>
                  {item.replyBody && (
                    <div className="mt-3 rounded-lg bg-slate-50 px-3 py-2 text-sm text-slate-700">
                      <p className="text-xs font-medium text-slate-500">Last reply {formatWhen(item.repliedAt)}</p>
                      <p className="mt-1 whitespace-pre-wrap">{item.replyBody}</p>
                    </div>
                  )}
                  <div className="mt-3">
                    {openReplyId === item.id ? (
                      <div className="space-y-2">
                        <textarea
                          value={replyDrafts[item.id] || ""}
                          onChange={(e) => setReplyDrafts((prev) => ({ ...prev, [item.id]: e.target.value }))}
                          rows={5}
                          className="w-full rounded-xl border px-3 py-2 text-sm"
                          placeholder="Type the reply the visitor should receive…"
                        />
                        <div className="flex flex-wrap gap-2">
                          <button
                            type="button"
                            disabled={reply.isPending || !(replyDrafts[item.id] || "").trim()}
                            onClick={() => {
                              setFeedback("");
                              reply.mutate({ id: item.id, replyBody: (replyDrafts[item.id] || "").trim() });
                            }}
                            className="rounded-xl bg-teal-700 px-4 py-2 text-sm text-white disabled:opacity-60"
                          >
                            {reply.isPending ? "Sending…" : "Send reply email"}
                          </button>
                          <button
                            type="button"
                            onClick={() => setOpenReplyId(null)}
                            className="rounded-xl border px-4 py-2 text-sm"
                          >
                            Cancel
                          </button>
                        </div>
                      </div>
                    ) : (
                      <button
                        type="button"
                        onClick={() => {
                          setOpenReplyId(item.id);
                          setFeedback("");
                          setReplyDrafts((prev) => ({ ...prev, [item.id]: prev[item.id] || "" }));
                        }}
                        className="rounded-xl border border-teal-200 px-3 py-1.5 text-sm text-teal-800 hover:bg-teal-50"
                      >
                        Reply by email
                      </button>
                    )}
                  </div>
                </div>
              )}
            </article>
          );
        })}
      </div>

      {(inbox.data?.totalPages || 0) > 1 && (
        <div className="flex items-center justify-end gap-3 text-sm text-slate-600">
          <span>
            Page {(inbox.data?.number || 0) + 1} of {inbox.data?.totalPages}
          </span>
          <button
            type="button"
            disabled={page <= 0}
            onClick={() => setPage((current) => Math.max(0, current - 1))}
            className="rounded-lg border px-3 py-1.5 disabled:opacity-50"
          >
            Previous
          </button>
          <button
            type="button"
            disabled={page + 1 >= (inbox.data?.totalPages || 0)}
            onClick={() => setPage((current) => current + 1)}
            className="rounded-lg border px-3 py-1.5 disabled:opacity-50"
          >
            Next
          </button>
        </div>
      )}
    </section>
  );
}
