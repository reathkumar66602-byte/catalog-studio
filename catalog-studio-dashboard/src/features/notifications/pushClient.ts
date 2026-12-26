import { api } from "../../api/client";

export type PushKeyStatus = {
  configured: boolean;
  publicKey: string;
  activeDevices: number;
};

export type NotificationPreferences = {
  pushEnabled: boolean;
  orderReceivedEnabled: boolean;
  orderUpdatesEnabled: boolean;
  inventoryUpdatesEnabled: boolean;
  promotionsEnabled: boolean;
};

export type UserNotificationItem = {
  uuid: string;
  category: string;
  title: string;
  body?: string;
  deepLink?: string;
  readAt?: string | null;
  createdAt: string;
};

export function isPushSupported(): boolean {
  return (
    typeof window !== "undefined" &&
    "serviceWorker" in navigator &&
    "PushManager" in window &&
    "Notification" in window
  );
}

export function isIosSafariNotStandalone(): boolean {
  if (typeof window === "undefined" || typeof navigator === "undefined") return false;
  const ua = navigator.userAgent || "";
  const isIos = /iPhone|iPad|iPod/i.test(ua);
  const standalone =
    window.matchMedia?.("(display-mode: standalone)")?.matches ||
    Boolean((navigator as Navigator & { standalone?: boolean }).standalone);
  return isIos && !standalone;
}

export function getBrowserNotificationPermission(): NotificationPermission | "unsupported" {
  if (!isPushSupported()) return "unsupported";
  return Notification.permission;
}

export function urlBase64ToUint8Array(base64String: string): Uint8Array {
  const padding = "=".repeat((4 - (base64String.length % 4)) % 4);
  const base64 = (base64String + padding).replace(/-/g, "+").replace(/_/g, "/");
  const rawData = window.atob(base64);
  const outputArray = new Uint8Array(rawData.length);
  for (let i = 0; i < rawData.length; i += 1) {
    outputArray[i] = rawData.charCodeAt(i);
  }
  return outputArray;
}

export function detectDeviceLabel(): string {
  if (typeof navigator === "undefined") return "Browser";
  const ua = navigator.userAgent || "";
  const os = /Android/i.test(ua)
    ? "Android"
    : /iPhone|iPad/i.test(ua)
      ? "iOS"
      : /Windows/i.test(ua)
        ? "Windows"
        : /Mac/i.test(ua)
          ? "macOS"
          : "Device";
  const browser = /Edg\//i.test(ua)
    ? "Edge"
    : /Chrome\//i.test(ua)
      ? "Chrome"
      : /Firefox\//i.test(ua)
        ? "Firefox"
        : /Safari\//i.test(ua)
          ? "Safari"
          : "Browser";
  return `${os} · ${browser}`;
}

function serializeSubscription(sub: PushSubscription) {
  const json = sub.toJSON();
  const p256dh = json.keys?.p256dh || "";
  const auth = json.keys?.auth || "";
  return {
    endpoint: sub.endpoint,
    p256dh,
    auth,
    deviceLabel: detectDeviceLabel(),
  };
}

async function getReadyRegistration(): Promise<ServiceWorkerRegistration | null> {
  if (!isPushSupported()) return null;
  try {
    return await navigator.serviceWorker.ready;
  } catch {
    return null;
  }
}

/**
 * Prompts the user for OS notification permission (if needed), subscribes to PushManager
 * with the server's VAPID public key, and registers the encrypted keys with platform-api.
 */
export async function enablePushNotifications(): Promise<{ ok: boolean; reason?: string }> {
  if (!isPushSupported()) {
    return {
      ok: false,
      reason: isIosSafariNotStandalone()
        ? "On iPhone, tap Share → Add to Home Screen first, then open the installed app to enable push alerts."
        : "This browser does not support Web Push notifications.",
    };
  }
  const keyRes = (await api.get("/me/notifications/push/public-key")).data.data as PushKeyStatus;
  if (!keyRes?.configured || !keyRes.publicKey) {
    return { ok: false, reason: "Push notifications are being configured on the server. In-app bell alerts are active." };
  }

  let permission = Notification.permission;
  if (permission === "default") {
    permission = await Notification.requestPermission();
  }
  if (permission !== "granted") {
    return {
      ok: false,
      reason: "Notifications were blocked in browser settings. Allow notifications for catalogstudio.in and tap again.",
    };
  }

  const reg = await getReadyRegistration();
  if (!reg) {
    return { ok: false, reason: "Service worker is still starting. Reload the page and try again." };
  }

  let sub = await reg.pushManager.getSubscription();
  if (!sub) {
    const keyBytes = urlBase64ToUint8Array(keyRes.publicKey);
    sub = await reg.pushManager.subscribe({
      userVisibleOnly: true,
      applicationServerKey: keyBytes.buffer as ArrayBuffer,
    });
  }

  const payload = serializeSubscription(sub);
  if (!payload.p256dh || !payload.auth) {
    return { ok: false, reason: "Browser did not return push encryption keys. Please try again." };
  }
  await api.post("/me/notifications/push/subscribe", payload);
  return { ok: true };
}

/**
 * Silently ensures an already-granted browser push subscription is synced with the backend
 * (recovers automatically after PWA service worker updates or account switches).
 */
export async function syncExistingPushSubscription(): Promise<boolean> {
  if (!isPushSupported() || Notification.permission !== "granted") return false;
  try {
    const keyRes = (await api.get("/me/notifications/push/public-key")).data.data as PushKeyStatus;
    if (!keyRes?.configured || !keyRes.publicKey) return false;
    const reg = await getReadyRegistration();
    if (!reg) return false;
    let sub = await reg.pushManager.getSubscription();
    if (!sub) {
      const keyBytes = urlBase64ToUint8Array(keyRes.publicKey);
      sub = await reg.pushManager.subscribe({
        userVisibleOnly: true,
        applicationServerKey: keyBytes.buffer as ArrayBuffer,
      });
    }
    const payload = serializeSubscription(sub);
    if (!payload.p256dh || !payload.auth) return false;
    await api.post("/me/notifications/push/subscribe", payload);
    return true;
  } catch {
    return false;
  }
}

export async function disablePushNotifications(): Promise<void> {
  if (!isPushSupported()) return;
  try {
    const reg = await getReadyRegistration();
    const sub = await reg?.pushManager.getSubscription();
    if (sub) {
      await api.delete("/me/notifications/push/subscribe", { data: { endpoint: sub.endpoint } });
      await sub.unsubscribe();
    }
  } catch {
    /* ignore */
  }
}

/** Unlinks this device's push endpoint from the current account on logout so shared devices never leak alerts. */
export async function unsubscribePushOnLogout(): Promise<void> {
  if (!isPushSupported()) return;
  const token = typeof localStorage !== "undefined" ? localStorage.getItem("cs_access") : null;
  if (!token) return;
  try {
    const reg = await navigator.serviceWorker.getRegistration();
    const sub = await reg?.pushManager.getSubscription();
    if (sub?.endpoint) {
      await api.delete("/me/notifications/push/subscribe", {
        data: { endpoint: sub.endpoint },
        headers: { Authorization: `Bearer ${token}` },
      });
    }
  } catch {
    /* ignore best-effort cleanup */
  }
}

export function formatRelativeTime(iso: string): string {
  const then = new Date(iso).getTime();
  if (!Number.isFinite(then)) return "";
  const diffSec = Math.max(0, Math.floor((Date.now() - then) / 1000));
  if (diffSec < 60) return "Just now";
  const mins = Math.floor(diffSec / 60);
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  const days = Math.floor(hrs / 24);
  if (days < 7) return `${days}d ago`;
  return new Date(then).toLocaleDateString();
}
