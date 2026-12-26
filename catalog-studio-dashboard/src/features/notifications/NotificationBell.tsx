import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Bell, BellOff, BellRing, CheckCheck, Send, Settings2, X } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import {
  disablePushNotifications,
  enablePushNotifications,
  formatRelativeTime,
  getBrowserNotificationPermission,
  isIosSafariNotStandalone,
  isPushSupported,
  syncExistingPushSubscription,
  type NotificationPreferences,
  type PushKeyStatus,
  type UserNotificationItem,
} from "./pushClient";

const CATEGORY_BADGE: Record<string, { label: string; cls: string }> = {
  ORDER_RECEIVED: { label: "Store Order", cls: "bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-200" },
  ORDER_UPDATE: { label: "Order Update", cls: "bg-sky-100 text-sky-800 dark:bg-sky-950/60 dark:text-sky-200" },
  INVENTORY: { label: "Inventory", cls: "bg-amber-100 text-amber-800 dark:bg-amber-950/60 dark:text-amber-200" },
  LIVE_STOCK: { label: "Live Stock", cls: "bg-teal-100 text-teal-800 dark:bg-teal-950/60 dark:text-teal-200" },
  CAMPAIGN: { label: "Promo", cls: "bg-purple-100 text-purple-800 dark:bg-purple-950/60 dark:text-purple-200" },
};

export function NotificationBell({ enabled }: { enabled: boolean }) {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const wrapperRef = useRef<HTMLDivElement | null>(null);
  const syncedRef = useRef(false);

  const [open, setOpen] = useState(false);
  const [showPrefs, setShowPrefs] = useState(false);
  const [busyPush, setBusyPush] = useState(false);
  const [bannerMsg, setBannerMsg] = useState("");
  const [bannerErr, setBannerErr] = useState("");
  const [permission, setPermission] = useState(() => getBrowserNotificationPermission());

  // Silently re-sync existing push subscription after login or SW updates.
  useEffect(() => {
    if (!enabled || syncedRef.current) return;
    syncedRef.current = true;
    void syncExistingPushSubscription().then((synced) => {
      if (synced) {
        void qc.invalidateQueries({ queryKey: ["push-public-key"] });
      }
    });
  }, [enabled, qc]);

  // Close drawer on outside click or Escape key.
  useEffect(() => {
    if (!open) return;
    const onDocClick = (e: MouseEvent) => {
      if (wrapperRef.current && !wrapperRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") setOpen(false);
    };
    document.addEventListener("mousedown", onDocClick);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onDocClick);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  const unreadQuery = useQuery({
    queryKey: ["notifications-unread-count"],
    queryFn: async () =>
      ((await api.get("/me/notifications/unread-count")).data.data?.unreadCount as number) ?? 0,
    enabled,
    refetchInterval: 30_000,
    refetchOnWindowFocus: true,
    retry: false,
  });

  const listQuery = useQuery({
    queryKey: ["notifications-list"],
    queryFn: async () =>
      ((await api.get("/me/notifications", { params: { limit: 40 } })).data.data as UserNotificationItem[]) ?? [],
    enabled: enabled && open,
    staleTime: 10_000,
  });

  const pushKeyQuery = useQuery({
    queryKey: ["push-public-key"],
    queryFn: async () => (await api.get("/me/notifications/push/public-key")).data.data as PushKeyStatus,
    enabled: enabled && open,
    staleTime: 30_000,
    retry: false,
  });

  const prefsQuery = useQuery({
    queryKey: ["notification-preferences"],
    queryFn: async () =>
      (await api.get("/me/notifications/preferences")).data.data as NotificationPreferences,
    enabled: enabled && open && showPrefs,
    staleTime: 30_000,
  });

  const markRead = useMutation({
    mutationFn: (uuid: string) => api.post(`/me/notifications/${uuid}/read`),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ["notifications-list"] });
      void qc.invalidateQueries({ queryKey: ["notifications-unread-count"] });
    },
  });

  const markAllRead = useMutation({
    mutationFn: () => api.post("/me/notifications/read-all"),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ["notifications-list"] });
      void qc.invalidateQueries({ queryKey: ["notifications-unread-count"] });
    },
  });

  const savePrefs = useMutation({
    mutationFn: (patch: Partial<NotificationPreferences>) =>
      api.put("/me/notifications/preferences", patch),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ["notification-preferences"] });
    },
  });

  const sendTest = useMutation({
    mutationFn: async () => (await api.post("/me/notifications/push/test")).data as { message?: string; data?: { delivered?: number } },
    onSuccess: (res) => {
      setBannerErr("");
      setBannerMsg(res.message || "Test notification sent.");
    },
    onError: (err) => {
      setBannerMsg("");
      setBannerErr(apiErrorMessage(err, "Could not send test push"));
    },
  });

  async function onEnablePush() {
    setBusyPush(true);
    setBannerErr("");
    setBannerMsg("");
    try {
      const res = await enablePushNotifications();
      setPermission(getBrowserNotificationPermission());
      if (res.ok) {
        setBannerMsg("Push notifications enabled on this device!");
        await qc.invalidateQueries({ queryKey: ["push-public-key"] });
      } else {
        setBannerErr(res.reason || "Could not enable push notifications.");
      }
    } catch (err) {
      setBannerErr(apiErrorMessage(err, "Could not enable push notifications"));
    } finally {
      setBusyPush(false);
    }
  }

  async function onDisablePush() {
    setBusyPush(true);
    setBannerErr("");
    setBannerMsg("");
    try {
      await disablePushNotifications();
      setBannerMsg("Push alerts turned off on this device.");
      await qc.invalidateQueries({ queryKey: ["push-public-key"] });
    } finally {
      setBusyPush(false);
    }
  }

  if (!enabled) return null;

  const unread = unreadQuery.data ?? 0;
  const activeDevices = pushKeyQuery.data?.activeDevices ?? 0;
  const serverConfigured = pushKeyQuery.data?.configured ?? false;
  const pushActiveHere = permission === "granted" && activeDevices > 0;
  const items = listQuery.data ?? [];

  return (
    <div ref={wrapperRef} className="relative">
      <button
        type="button"
        onClick={() => {
          setOpen((v) => !v);
          setPermission(getBrowserNotificationPermission());
        }}
        aria-label={`Notifications${unread > 0 ? ` (${unread} unread)` : ""}`}
        aria-expanded={open}
        className="relative inline-flex h-9 w-9 items-center justify-center rounded-xl border border-slate-200 bg-white text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
      >
        {pushActiveHere ? <BellRing size={17} className="text-teal-700 dark:text-teal-400" /> : <Bell size={17} />}
        {unread > 0 && (
          <span className="absolute -right-1 -top-1 inline-flex min-w-[18px] items-center justify-center rounded-full bg-red-600 px-1 text-[10px] font-bold leading-[18px] text-white shadow">
            {unread > 99 ? "99+" : unread}
          </span>
        )}
      </button>

      {open && (
        <div
          role="dialog"
          aria-label="Notifications"
          className="fixed inset-x-3 top-16 z-50 flex max-h-[80dvh] flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl dark:border-slate-700 dark:bg-slate-900 sm:absolute sm:inset-x-auto sm:right-0 sm:top-full sm:mt-2 sm:w-96"
        >
          {/* Header */}
          <div className="flex items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 dark:border-slate-800">
            <div className="flex items-center gap-2">
              <p className="text-sm font-semibold">Notifications</p>
              {unread > 0 && (
                <span className="rounded-full bg-teal-50 px-2 py-0.5 text-[11px] font-semibold text-teal-800 dark:bg-teal-950/60 dark:text-teal-200">
                  {unread} new
                </span>
              )}
            </div>
            <div className="flex items-center gap-1">
              {unread > 0 && !showPrefs && (
                <button
                  type="button"
                  disabled={markAllRead.isPending}
                  onClick={() => markAllRead.mutate()}
                  className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-xs font-medium text-teal-700 hover:bg-teal-50 dark:text-teal-300 dark:hover:bg-teal-950/40"
                >
                  <CheckCheck size={14} /> Mark all read
                </button>
              )}
              <button
                type="button"
                aria-label="Notification preferences"
                onClick={() => setShowPrefs((v) => !v)}
                className={`rounded-lg p-1.5 ${
                  showPrefs
                    ? "bg-teal-50 text-teal-800 dark:bg-teal-950/50 dark:text-teal-200"
                    : "text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
                }`}
              >
                <Settings2 size={15} />
              </button>
              <button
                type="button"
                aria-label="Close notifications"
                onClick={() => setOpen(false)}
                className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
              >
                <X size={15} />
              </button>
            </div>
          </div>

          {/* Push status / opt-in bar */}
          <div className="border-b border-slate-100 bg-slate-50/80 px-4 py-2.5 text-xs dark:border-slate-800 dark:bg-slate-950/40">
            {pushActiveHere ? (
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="inline-flex items-center gap-1.5 font-medium text-teal-800 dark:text-teal-300">
                  <BellRing size={13} /> Push alerts active ({activeDevices} {activeDevices === 1 ? "device" : "devices"})
                </span>
                <div className="flex items-center gap-1.5">
                  <button
                    type="button"
                    disabled={sendTest.isPending}
                    onClick={() => sendTest.mutate()}
                    className="inline-flex items-center gap-1 rounded-lg border border-teal-700 bg-white px-2 py-1 text-[11px] font-semibold text-teal-800 hover:bg-teal-50 disabled:opacity-50 dark:bg-slate-900 dark:text-teal-300"
                  >
                    <Send size={11} /> Test
                  </button>
                  <button
                    type="button"
                    disabled={busyPush}
                    onClick={() => void onDisablePush()}
                    className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2 py-1 text-[11px] font-medium text-slate-600 hover:bg-slate-100 disabled:opacity-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300"
                  >
                    <BellOff size={11} /> Off
                  </button>
                </div>
              </div>
            ) : isIosSafariNotStandalone() ? (
              <p className="leading-4 text-slate-600 dark:text-slate-300">
                <strong>iPhone tip:</strong> Tap <strong>Share → Add to Home Screen</strong>, open Catalog Studio from your Home Screen, then enable lock-screen push alerts.
              </p>
            ) : !isPushSupported() ? (
              <p className="text-slate-500">In-app bell alerts are active on this browser.</p>
            ) : serverConfigured ? (
              <div className="flex items-center justify-between gap-2">
                <p className="leading-4 text-slate-600 dark:text-slate-300">
                  Get instant lock-screen alerts for new orders, dispatches &amp; inventory.
                </p>
                <button
                  type="button"
                  disabled={busyPush}
                  onClick={() => void onEnablePush()}
                  className="shrink-0 rounded-lg bg-teal-700 px-3 py-1.5 text-[11px] font-semibold text-white hover:bg-teal-800 disabled:opacity-50"
                >
                  {busyPush ? "Enabling…" : "Enable push"}
                </button>
              </div>
            ) : (
              <p className="text-slate-500">In-app notifications are active.</p>
            )}
            {bannerMsg && <p className="mt-1.5 font-medium text-teal-700 dark:text-teal-300">{bannerMsg}</p>}
            {bannerErr && <p className="mt-1.5 font-medium text-red-600">{bannerErr}</p>}
          </div>

          {/* Preferences panel OR notification list */}
          {showPrefs ? (
            <div className="space-y-3 overflow-y-auto p-4 text-sm">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Alert categories</p>
              {prefsQuery.isLoading || !prefsQuery.data ? (
                <p className="text-xs text-slate-500">Loading preferences…</p>
              ) : (
                <div className="space-y-2.5">
                  <PrefToggle
                    label="OS Push Notifications"
                    hint="Send lock-screen / desktop alerts to your enabled devices"
                    checked={prefsQuery.data.pushEnabled}
                    disabled={savePrefs.isPending}
                    onChange={(v) => savePrefs.mutate({ pushEnabled: v })}
                  />
                  <PrefToggle
                    label="New Store Orders & Returns"
                    hint="Instant alerts when buyers place orders, pay, or request returns"
                    checked={prefsQuery.data.orderReceivedEnabled}
                    disabled={savePrefs.isPending}
                    onChange={(v) => savePrefs.mutate({ orderReceivedEnabled: v })}
                  />
                  <PrefToggle
                    label="Buyer Order Status & Dispatch"
                    hint="Accepted invoices, courier tracking, delivery & refunds"
                    checked={prefsQuery.data.orderUpdatesEnabled}
                    disabled={savePrefs.isPending}
                    onChange={(v) => savePrefs.mutate({ orderUpdatesEnabled: v })}
                  />
                  <PrefToggle
                    label="Inventory & New Live Stock Products"
                    hint="New products added, low stock alerts, and new Live Stock launches"
                    checked={prefsQuery.data.inventoryUpdatesEnabled}
                    disabled={savePrefs.isPending}
                    onChange={(v) => savePrefs.mutate({ inventoryUpdatesEnabled: v })}
                  />
                  <PrefToggle
                    label="Promotions & Announcements"
                    hint="Campaigns and seasonal announcements"
                    checked={prefsQuery.data.promotionsEnabled}
                    disabled={savePrefs.isPending}
                    onChange={(v) => savePrefs.mutate({ promotionsEnabled: v })}
                  />
                </div>
              )}
            </div>
          ) : (
            <div className="min-h-0 flex-1 overflow-y-auto divide-y divide-slate-100 dark:divide-slate-800">
              {listQuery.isLoading ? (
                <p className="p-4 text-center text-xs text-slate-500">Loading notifications…</p>
              ) : items.length === 0 ? (
                <div className="p-8 text-center">
                  <Bell size={24} className="mx-auto text-slate-300 dark:text-slate-600" />
                  <p className="mt-2 text-sm font-medium text-slate-600 dark:text-slate-300">You&apos;re all caught up</p>
                  <p className="mt-0.5 text-xs text-slate-500">
                    New store orders, dispatch updates, and inventory alerts will appear here.
                  </p>
                </div>
              ) : (
                items.map((item) => {
                  const badge = CATEGORY_BADGE[item.category] || {
                    label: item.category || "Update",
                    cls: "bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
                  };
                  const isUnread = !item.readAt;
                  return (
                    <button
                      key={item.uuid}
                      type="button"
                      onClick={() => {
                        if (isUnread) markRead.mutate(item.uuid);
                        setOpen(false);
                        if (item.deepLink) navigate(item.deepLink);
                      }}
                      className={`block w-full px-4 py-3 text-left transition hover:bg-slate-50 dark:hover:bg-slate-800/60 ${
                        isUnread ? "bg-teal-50/40 dark:bg-teal-950/20" : ""
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className={`rounded-full px-2 py-0.5 text-[10px] font-semibold ${badge.cls}`}>
                          {badge.label}
                        </span>
                        <span className="flex items-center gap-1.5 text-[11px] text-slate-400">
                          {formatRelativeTime(item.createdAt)}
                          {isUnread && <span className="h-2 w-2 rounded-full bg-teal-600" />}
                        </span>
                      </div>
                      <p className="mt-1 text-sm font-semibold text-slate-900 dark:text-slate-100">{item.title}</p>
                      {item.body && (
                        <p className="mt-0.5 line-clamp-2 text-xs leading-4 text-slate-600 dark:text-slate-300">
                          {item.body}
                        </p>
                      )}
                    </button>
                  );
                })
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
}

function PrefToggle({
  label,
  hint,
  checked,
  disabled,
  onChange,
}: {
  label: string;
  hint: string;
  checked: boolean;
  disabled: boolean;
  onChange: (next: boolean) => void;
}) {
  return (
    <label className="flex cursor-pointer items-start justify-between gap-3 rounded-xl border border-slate-200 p-2.5 dark:border-slate-700">
      <div>
        <span className="block text-xs font-semibold text-slate-800 dark:text-slate-100">{label}</span>
        <span className="block text-[11px] leading-4 text-slate-500">{hint}</span>
      </div>
      <input
        type="checkbox"
        checked={checked}
        disabled={disabled}
        onChange={(e) => onChange(e.target.checked)}
        className="mt-1 h-4 w-4 accent-teal-700"
      />
    </label>
  );
}
