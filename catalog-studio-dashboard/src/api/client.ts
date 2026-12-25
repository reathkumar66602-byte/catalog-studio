import axios from "axios";
import { accessNeedsRefresh, refreshAccessToken } from "./session";
import { isStoreSeatSession } from "../features/wholesale/wholesale";

function storedAccountRole() {
  try {
    const raw = localStorage.getItem("cs_user");
    if (!raw) return "";
    const parsed = JSON.parse(raw) as { role?: string };
    return parsed.role || "";
  } catch {
    return "";
  }
}

const baseURL = import.meta.env.VITE_API_URL || "/api/v1";

export const api = axios.create({
  baseURL,
  timeout: 120000,
});

api.interceptors.request.use(async (config) => {
  const url = String(config.url || "");
  const publicSite = url === "/site" || url.startsWith("/site/");
  const publicLabelCrop =
    url === "/labels/crop" &&
    typeof window !== "undefined" &&
    !window.location.pathname.startsWith("/tools/");
  const publicAuth =
    url.startsWith("/auth/forgot-password") ||
    url.startsWith("/auth/reset-password") ||
    url.startsWith("/auth/refresh-token") ||
    url.startsWith("/auth/login") ||
    url.startsWith("/auth/register") ||
    url.startsWith("/auth/google") ||
    url.startsWith("/auth/providers") ||
    url.startsWith("/auth/otp/");
  if (!publicSite && !publicAuth && !publicLabelCrop && accessNeedsRefresh() && localStorage.getItem("cs_refresh")) {
    await refreshAccessToken();
  }
  const token = localStorage.getItem("cs_access");
  if (token && !publicSite && !publicAuth && !publicLabelCrop) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  if (publicLabelCrop) {
    delete config.headers.Authorization;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config;
    if (error.response?.status === 401 && !original._retry && localStorage.getItem("cs_refresh")) {
      const url = String(original.url || "");
      if (
        url === "/site" ||
        url.startsWith("/site/") ||
        url.startsWith("/auth/forgot-password") ||
        url.startsWith("/auth/reset-password") ||
        url.startsWith("/auth/register") ||
        url.startsWith("/auth/login") ||
        url.startsWith("/auth/google") ||
        url.startsWith("/auth/providers") ||
        url.startsWith("/auth/otp/") ||
        url === "/labels/crop"
      ) {
        return Promise.reject(error);
      }
      original._retry = true;
      const access = await refreshAccessToken();
      if (access) {
        original.headers.Authorization = `Bearer ${access}`;
        return api(original);
      }
      // Redirect only when the refresh token was actually cleared (auth rejected).
      if (!localStorage.getItem("cs_refresh")) {
        const next = encodeURIComponent(window.location.pathname + window.location.search);
        window.location.href = `/login?next=${next}`;
      }
    }
    if (error.response?.status === 402) {
      const here = window.location.pathname;
      const requestUrl = String(error.config?.url || "");
      const wholesaleCall = requestUrl.includes("/wholesale/");
      if (
        !isStoreSeatSession() &&
        storedAccountRole() !== "TEAM_MEMBER" &&
        !wholesaleCall &&
        !here.startsWith("/subscription") &&
        !here.startsWith("/login") &&
        here !== "/forgot-password" &&
        here !== "/reset-password" &&
        here !== "/register" &&
        !here.startsWith("/transactions") &&
        !here.startsWith("/settings") &&
        !here.startsWith("/billing-address") &&
        !here.startsWith("/support")
      ) {
        window.location.href = "/subscription";
      }
    }
    return Promise.reject(error);
  },
);

export function apiErrorCode(error: unknown): string | undefined {
  if (!axios.isAxiosError(error) || !error.response?.data) {
    return undefined;
  }
  const data = error.response.data as { code?: string };
  return typeof data.code === "string" && data.code.trim() ? data.code.trim() : undefined;
}

export function apiErrorMessage(error: unknown, fallback = "We could not complete this request. Please try again.") {
  if (axios.isAxiosError(error)) {
    if (!error.response) {
      if (error.code === "ECONNABORTED") {
        return "The request timed out. Please try again.";
      }
      return "Could not reach Catalog Studio. Please try again in a moment.";
    }
    const data = error.response.data as {
      message?: string;
      code?: string;
      errors?: { field?: string; message?: string }[];
    };
    if (data?.errors?.length) {
      return data.errors.map((item) => item.message).filter(Boolean).join(" ") || data.message || fallback;
    }
    const raw = data?.message || fallback;
    if (/^something went wrong\.?$/i.test(raw.trim())) {
      return fallback;
    }
    // Never dump raw Meta/MSG91 JSON into the UI.
    if (/OAuthException|Invalid parameter|fbtrace_id|messaging_product/i.test(raw)) {
      return "WhatsApp could not send the OTP. Use SMS for mobile verification (email OTP is separate).";
    }
    if (/HTTP 4\d\d/i.test(raw) && /WhatsApp|MSG91|sms/i.test(raw)) {
      return "The message provider rejected the OTP send. Try SMS, or tap Resend in a minute.";
    }
    return raw;
  }
  return fallback;
}
