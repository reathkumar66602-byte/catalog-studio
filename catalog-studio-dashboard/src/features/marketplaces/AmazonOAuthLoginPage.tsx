import { useEffect, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { useAuth } from "../../store/auth";

/**
 * Amazon SP-API Login URI landing page.
 * Registered as OAuth Login URI so Amazon can bounce sellers here with amazon_callback_uri.
 */
export function AmazonOAuthLoginPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  const amazonCallbackUri = params.get("amazon_callback_uri") || "";
  const amazonState = params.get("amazon_state") || "";
  const sellingPartnerId = params.get("selling_partner_id") || "";
  const version = params.get("version") || "";

  useEffect(() => {
    if (!amazonCallbackUri || !amazonState) {
      setError("Missing Amazon authorization parameters. Start again from Connect with Amazon.");
      return;
    }
    if (!user) {
      const next = `/marketplaces/amazon/oauth?${params.toString()}`;
      navigate(`/login?next=${encodeURIComponent(next)}`, { replace: true });
      return;
    }

    let cancelled = false;
    (async () => {
      setBusy(true);
      setError("");
      try {
        const { data } = await api.post("/marketplaces/amazon/oauth/continue", {
          amazonCallbackUri,
          amazonState,
          sellingPartnerId: sellingPartnerId || undefined,
          version: version || undefined,
        });
        const confirmUrl = data?.data?.confirmUrl as string | undefined;
        if (!confirmUrl) {
          throw new Error("Amazon confirm URL missing");
        }
        if (!cancelled) {
          window.location.assign(confirmUrl);
        }
      } catch (err) {
        if (!cancelled) {
          setError(apiErrorMessage(err));
          setBusy(false);
        }
      }
    })();

    return () => {
      cancelled = true;
    };
  }, [amazonCallbackUri, amazonState, sellingPartnerId, version, user, navigate, params]);

  return (
    <div className="mx-auto max-w-lg px-4 py-16 text-center">
      <h1 className="text-xl font-semibold">Connecting Amazon…</h1>
      <p className="mt-2 text-sm text-slate-500">
        {busy ? "Finishing Seller Central authorization." : "Preparing Amazon OAuth."}
      </p>
      {error && (
        <div className="mt-4 space-y-3">
          <p className="text-sm text-red-600">{error}</p>
          <Link to="/marketplaces" className="text-sm text-teal-700 underline">
            Back to Marketplaces
          </Link>
        </div>
      )}
    </div>
  );
}
