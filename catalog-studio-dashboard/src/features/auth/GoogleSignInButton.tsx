import { useEffect, useRef, useState } from "react";
import { api, apiErrorCode, apiErrorMessage } from "../../api/client";
import { GSI_DISABLE_AUTOSELECT_KEY } from "../../api/session";
import type { ApiResponse, AuthFlow } from "../../types";
import { GoogleAccountRequiredCard } from "./GoogleAccountRequiredCard";

type AuthProviders = {
  googleEnabled: boolean;
  googleClientId: string;
};

declare global {
  interface Window {
    google?: {
      accounts?: {
        id?: {
          initialize: (config: {
            client_id: string;
            callback: (response: { credential?: string }) => void;
          }) => void;
          renderButton: (
            element: HTMLElement,
            options: Record<string, string | number>,
          ) => void;
          disableAutoSelect?: () => void;
        };
      };
    };
  }
}

let providersPromise: Promise<AuthProviders> | null = null;
let gsiScriptPromise: Promise<void> | null = null;

function fetchProviders(): Promise<AuthProviders> {
  if (!providersPromise) {
    providersPromise = api
      .get<ApiResponse<AuthProviders>>("/auth/providers")
      .then((res) => res.data.data)
      .catch(() => ({ googleEnabled: false, googleClientId: "" }));
  }
  return providersPromise;
}

function loadGsiScript(): Promise<void> {
  if (window.google?.accounts?.id) {
    return Promise.resolve();
  }
  if (!gsiScriptPromise) {
    gsiScriptPromise = new Promise((resolve, reject) => {
      const existing = document.querySelector<HTMLScriptElement>(
        'script[src="https://accounts.google.com/gsi/client"]',
      );
      if (existing) {
        existing.addEventListener("load", () => resolve(), { once: true });
        existing.addEventListener("error", () => reject(new Error("Failed to load Google Sign-In")), {
          once: true,
        });
        return;
      }
      const script = document.createElement("script");
      script.src = "https://accounts.google.com/gsi/client";
      script.async = true;
      script.defer = true;
      script.onload = () => resolve();
      script.onerror = () => reject(new Error("Failed to load Google Sign-In"));
      document.head.appendChild(script);
    });
  }
  return gsiScriptPromise;
}

export function GoogleSignInButton({
  mode = "signin",
  referralCode,
  onSuccess,
  onError,
}: {
  mode?: "signin" | "signup";
  referralCode?: string;
  onSuccess: (flow: AuthFlow) => void;
  onError: (message: string) => void;
}) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const [clientId, setClientId] = useState("");
  const [busy, setBusy] = useState(false);
  const [accountGate, setAccountGate] = useState<"needsAccount" | "completeRegistration" | null>(null);

  const onSuccessRef = useRef(onSuccess);
  const onErrorRef = useRef(onError);
  const referralRef = useRef(referralCode);
  onSuccessRef.current = onSuccess;
  onErrorRef.current = onError;
  referralRef.current = referralCode;

  useEffect(() => {
    let active = true;
    fetchProviders().then((providers) => {
      if (active && providers.googleEnabled && providers.googleClientId) {
        setClientId(providers.googleClientId);
      }
    });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!clientId || !containerRef.current) {
      return;
    }
    let cancelled = false;
    loadGsiScript()
      .then(() => {
        if (cancelled || !containerRef.current || !window.google?.accounts?.id) {
          return;
        }
        window.google.accounts.id.initialize({
          client_id: clientId,
          callback: async (response) => {
            if (!response.credential) {
              onErrorRef.current("Google did not return a sign-in token. Please try again.");
              return;
            }
            setBusy(true);
            onErrorRef.current("");
            setAccountGate(null);
            try {
              const { data } = await api.post<ApiResponse<AuthFlow>>("/auth/google", {
                idToken: response.credential,
                rememberDevice: true,
                deviceName: navigator.userAgent.slice(0, 80),
                referralCode: referralRef.current || undefined,
              });
              onSuccessRef.current(data.data);
            } catch (err) {
              const code = apiErrorCode(err);
              if (code === "GOOGLE_NEEDS_ACCOUNT") {
                setAccountGate("needsAccount");
                onErrorRef.current("");
              } else if (code === "GOOGLE_COMPLETE_REGISTRATION") {
                setAccountGate("completeRegistration");
                onErrorRef.current("");
              } else {
                onErrorRef.current(apiErrorMessage(err, "Google sign-in failed. Please try again."));
              }
            } finally {
              setBusy(false);
            }
          },
        });
        // After sign-out, stop Google from silently re-picking the last account.
        if (localStorage.getItem(GSI_DISABLE_AUTOSELECT_KEY)) {
          window.google.accounts.id.disableAutoSelect?.();
          localStorage.removeItem(GSI_DISABLE_AUTOSELECT_KEY);
        }
        containerRef.current.innerHTML = "";
        const availableWidth = Math.floor(containerRef.current.clientWidth || 0);
        const buttonWidth = availableWidth > 0 ? Math.min(360, Math.max(200, availableWidth)) : 260;
        window.google.accounts.id.renderButton(containerRef.current, {
          theme: "outline",
          size: "large",
          text: mode === "signup" ? "signup_with" : "continue_with",
          shape: "rectangular",
          width: buttonWidth,
        });
      })
      .catch(() => {
        // Leave email/password auth usable even if Google script is blocked.
      });
    return () => {
      cancelled = true;
    };
  }, [clientId, mode]);

  if (!clientId) {
    return null;
  }

  return (
    <div className="space-y-4">
      <div className="relative flex items-center py-1">
        <div className="flex-grow border-t border-slate-200" />
        <span className="mx-3 flex-shrink text-xs uppercase tracking-wide text-slate-400">or</span>
        <div className="flex-grow border-t border-slate-200" />
      </div>
      {accountGate ? (
        <GoogleAccountRequiredCard variant={accountGate} />
      ) : (
        <div className="flex w-full flex-col items-center gap-2 overflow-hidden">
          <div
            ref={containerRef}
            className={`flex w-full justify-center ${busy ? "pointer-events-none opacity-60" : ""}`}
          />
          {busy && <p className="text-xs text-slate-500">Signing in with Google...</p>}
        </div>
      )}
    </div>
  );
}
