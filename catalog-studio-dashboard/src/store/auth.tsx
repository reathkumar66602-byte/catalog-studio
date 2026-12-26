import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import {
  accessNeedsRefresh,
  clearAccessExpiry,
  clearStoredSession,
  rememberAccessExpiry,
  refreshAccessToken,
} from "../api/session";
import type { UserSummary } from "../types";
import { unsubscribePushOnLogout } from "../features/notifications/pushClient";

type AuthState = {
  user: UserSummary | null;
  /** False until first session restore / refresh attempt finishes. */
  ready: boolean;
  setSession: (user: UserSummary, access: string, refresh: string, expiresInSeconds?: number) => void;
  updateUser: (user: UserSummary) => void;
  logout: () => void;
};

const AuthContext = createContext<AuthState | null>(null);

function readStoredUser(): UserSummary | null {
  const raw = localStorage.getItem("cs_user");
  if (!raw) return null;
  try {
    return JSON.parse(raw) as UserSummary;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserSummary | null>(() => readStoredUser());
  const [ready, setReady] = useState(false);

  // Restore session on load / keep access JWT warm while the app is open.
  useEffect(() => {
    let cancelled = false;

    async function bootstrap() {
      const hasRefresh = Boolean(localStorage.getItem("cs_refresh"));
      if (hasRefresh && accessNeedsRefresh()) {
        await refreshAccessToken();
      }
      if (!cancelled) {
        setUser(readStoredUser());
        setReady(true);
      }
    }

    void bootstrap();

    const id = window.setInterval(() => {
      if (!localStorage.getItem("cs_refresh")) return;
      if (!accessNeedsRefresh()) return;
      void refreshAccessToken().then(() => {
        if (!cancelled) setUser(readStoredUser());
      });
    }, 5 * 60 * 1000);

    // Multi-tab sync: when another tab rotates tokens, pick up the new session.
    const onStorage = (event: StorageEvent) => {
      if (!event.key || !["cs_user", "cs_access", "cs_refresh", "cs_access_expires_at"].includes(event.key)) {
        return;
      }
      setUser(readStoredUser());
    };
    window.addEventListener("storage", onStorage);

    return () => {
      cancelled = true;
      window.clearInterval(id);
      window.removeEventListener("storage", onStorage);
    };
  }, []);

  const value = useMemo<AuthState>(
    () => ({
      user,
      ready,
      setSession: (next, access, refresh, expiresInSeconds = 900) => {
        localStorage.setItem("cs_access", access);
        localStorage.setItem("cs_refresh", refresh);
        localStorage.setItem("cs_user", JSON.stringify(next));
        rememberAccessExpiry(expiresInSeconds);
        setUser(next);
      },
      updateUser: (next) => {
        localStorage.setItem("cs_user", JSON.stringify(next));
        setUser(next);
      },
      logout: () => {
        void unsubscribePushOnLogout();
        clearStoredSession();
        clearAccessExpiry();
        setUser(null);
      },
    }),
    [user, ready],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("AuthProvider missing");
  }
  return ctx;
}
