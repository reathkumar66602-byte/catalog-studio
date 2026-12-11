import axios from "axios";
import type { ApiResponse, AuthPayload } from "../types";

const baseURL = import.meta.env.VITE_API_URL || "/api/v1";

const ACCESS_EXPIRES_AT_KEY = "cs_access_expires_at";

/** Persist access expiry so the PWA can refresh before the JWT dies. */
export function rememberAccessExpiry(expiresInSeconds: number) {
  const ms = Math.max(30, expiresInSeconds - 60) * 1000;
  localStorage.setItem(ACCESS_EXPIRES_AT_KEY, String(Date.now() + ms));
}

export function clearAccessExpiry() {
  localStorage.removeItem(ACCESS_EXPIRES_AT_KEY);
}

export function accessNeedsRefresh(): boolean {
  if (!localStorage.getItem("cs_refresh")) {
    return false;
  }
  if (!localStorage.getItem("cs_access")) {
    return true;
  }
  const raw = localStorage.getItem(ACCESS_EXPIRES_AT_KEY);
  if (!raw) {
    // Unknown expiry — refresh proactively once rather than wait for 401.
    return true;
  }
  return Date.now() >= Number(raw);
}

/**
 * Set on sign-out. The Google button reads it on the next login screen and calls
 * google.accounts.id.disableAutoSelect(), so the previously used Google account
 * is not silently picked again and the account chooser is shown.
 */
export const GSI_DISABLE_AUTOSELECT_KEY = "cs_gsi_disable_autoselect";

export function clearStoredSession() {
  localStorage.removeItem("cs_access");
  localStorage.removeItem("cs_refresh");
  localStorage.removeItem("cs_user");
  clearAccessExpiry();
  localStorage.setItem(GSI_DISABLE_AUTOSELECT_KEY, "1");
}

let refreshPromise: Promise<string | null> | null = null;

/** Single-flight refresh used by interceptors and proactive timers. */
export async function refreshAccessToken(): Promise<string | null> {
  if (refreshPromise) {
    return refreshPromise;
  }
  const refresh = localStorage.getItem("cs_refresh");
  if (!refresh) {
    return null;
  }
  refreshPromise = (async () => {
    try {
      const { data } = await axios.post<ApiResponse<AuthPayload>>(`${baseURL}/auth/refresh-token`, {
        refreshToken: refresh,
      });
      localStorage.setItem("cs_access", data.data.accessToken);
      localStorage.setItem("cs_refresh", data.data.refreshToken);
      rememberAccessExpiry(data.data.expiresInSeconds);
      if (data.data.user) {
        localStorage.setItem("cs_user", JSON.stringify(data.data.user));
      }
      return data.data.accessToken;
    } catch (err) {
      // Only wipe the 30-day session on definitive auth rejection.
      // Network / 5xx must not force login on page refresh.
      if (axios.isAxiosError(err)) {
        const status = err.response?.status;
        if (status === 401 || status === 403) {
          clearStoredSession();
        }
      }
      return null;
    } finally {
      refreshPromise = null;
    }
  })();
  return refreshPromise;
}
