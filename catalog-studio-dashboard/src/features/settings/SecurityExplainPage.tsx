import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ShieldCheck } from "lucide-react";
import { useState } from "react";
import { Link } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { useI18n } from "../../i18n/LanguageProvider";

type AccountSecurity = {
  passwordStorage: string;
  passwordReversible: boolean;
  dedicatedDataKey: boolean;
  secretManagerEnabled: boolean;
  marketplaceConnections: number;
  marketplaceSecretsProtected: number;
};

type StoreSecurity = {
  hasStore: boolean;
  panSaved: boolean;
  panEncrypted: boolean;
  bankSaved: boolean;
  bankEncrypted: boolean;
  bankAccountMasked: string | null;
  dedicatedDataKey: boolean;
  quantitiesEncrypted: boolean;
  gstTotalsEncrypted: boolean;
  passwordStorage: string;
  vaultSealingEnabled?: boolean;
  vaultUnlocked?: boolean;
  sealedBills?: number;
};

type VaultStatus = {
  hasStore: boolean;
  owner: boolean;
  vaultStarted: boolean;
  sealingEnabled: boolean;
  unlocked: boolean;
  sealedBills: number;
  pendingPlaintextBills: number;
  numericTotalsCleared: boolean;
  proofHint: string;
};

export function SecurityExplainPage() {
  const { t } = useI18n();
  const queryClient = useQueryClient();
  const [shownKey, setShownKey] = useState("");
  const [confirmKey, setConfirmKey] = useState("");
  const [unlockKey, setUnlockKey] = useState("");
  const [rotateKey, setRotateKey] = useState("");
  const account = useQuery({
    queryKey: ["me-security"],
    queryFn: async () => (await api.get("/me/security")).data.data as AccountSecurity,
  });
  const store = useQuery({
    queryKey: ["store-security"],
    queryFn: async () => (await api.get("/wholesale/supplier/security")).data.data as StoreSecurity,
    retry: false,
  });
  const vault = useQuery({
    queryKey: ["store-vault"],
    queryFn: async () => (await api.get("/wholesale/supplier/vault")).data.data as VaultStatus,
    retry: false,
  });

  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: ["store-vault"] });
    await queryClient.invalidateQueries({ queryKey: ["store-security"] });
    await queryClient.invalidateQueries({ queryKey: ["ws-bills"] });
    await queryClient.invalidateQueries({ queryKey: ["ws-supplier-orders"] });
  };

  const setup = useMutation({
    mutationFn: async () => (await api.post("/wholesale/supplier/vault/setup")).data.data as { vaultKey: string },
    onSuccess: async (data) => {
      setShownKey(data.vaultKey);
      await refresh();
    },
  });
  const confirm = useMutation({
    mutationFn: async () => api.post("/wholesale/supplier/vault/confirm", { vaultKey: confirmKey }),
    onSuccess: async () => {
      setConfirmKey("");
      setShownKey("");
      await refresh();
    },
  });
  const unlock = useMutation({
    mutationFn: async () => api.post("/wholesale/supplier/vault/unlock", { vaultKey: unlockKey }),
    onSuccess: async () => {
      setUnlockKey("");
      await refresh();
    },
  });
  const lock = useMutation({
    mutationFn: async () => api.post("/wholesale/supplier/vault/lock"),
    onSuccess: refresh,
  });
  const rotate = useMutation({
    mutationFn: async () =>
      (await api.post("/wholesale/supplier/vault/rotate", { currentKey: rotateKey })).data.data as { vaultKey: string },
    onSuccess: async (data) => {
      setRotateKey("");
      setShownKey(data.vaultKey);
      await refresh();
    },
  });

  const bankLabel = store.data?.bankSaved
    ? store.data.bankEncrypted
      ? t("security.bankEncrypted", { mask: store.data.bankAccountMasked || "****" })
      : t("security.bankPending")
    : t("security.bankEmpty");

  const vaultProof = !vault.data?.hasStore
    ? t("security.noStore")
    : vault.data.sealingEnabled
      ? vault.data.unlocked
        ? t("security.vaultProofUnlocked", { count: vault.data.sealedBills })
        : t("security.vaultProofLocked", { count: vault.data.sealedBills })
      : t("security.vaultProofOff");

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wide text-teal-800">{t("security.kicker")}</p>
        <h1 className="mt-1 text-2xl font-semibold text-slate-900">{t("security.title")}</h1>
        <p className="mt-2 text-sm leading-6 text-slate-600">{t("security.intro")}</p>
      </div>

      <section className="rounded-2xl border border-teal-100 bg-teal-50/60 p-5">
        <div className="flex items-start gap-3">
          <ShieldCheck className="mt-0.5 text-teal-800" size={22} />
          <div>
            <h2 className="font-medium text-teal-950">{t("security.proofTitle")}</h2>
            <p className="mt-1 text-sm text-teal-900/80">{t("security.proofHint")}</p>
          </div>
        </div>
        <ul className="mt-4 space-y-2 text-sm text-slate-800">
          <li>{t("security.passwordProof", { algo: account.data?.passwordStorage || "BCrypt" })}</li>
          <li>
            {account.data
              ? t("security.marketplaceProof", {
                  protected: account.data.marketplaceSecretsProtected,
                  total: account.data.marketplaceConnections,
                })
              : t("security.loading")}
          </li>
          <li>{store.data?.hasStore ? bankLabel : t("security.noStore")}</li>
          <li>
            {store.data?.panSaved
              ? store.data.panEncrypted
                ? t("security.panEncrypted")
                : t("security.panPending")
              : t("security.panEmpty")}
          </li>
          <li>{vault.isLoading ? t("security.loading") : vaultProof}</li>
        </ul>
      </section>

      {vault.data?.hasStore && (
        <section className="rounded-2xl border border-slate-200 bg-white p-5">
          <h2 className="font-medium">{t("security.vaultTitle")}</h2>
          <p className="mt-2 text-sm leading-6 text-slate-600">{t("security.vaultIntro")}</p>
          <p className="mt-2 text-sm leading-6 text-slate-700">{vault.data.proofHint}</p>
          <ol className="mt-3 list-decimal space-y-2 pl-5 text-sm leading-6 text-slate-700">
            <li>{t("security.vaultProofStep1")}</li>
            <li>{t("security.vaultProofStep2")}</li>
            <li>{t("security.vaultProofStep3")}</li>
          </ol>

          {shownKey && (
            <div className="mt-4 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-950">
              <p className="font-semibold">{t("security.vaultKeyOnce")}</p>
              <p className="mt-2 break-all font-mono text-base">{shownKey}</p>
            </div>
          )}

          {vault.data.owner && !vault.data.sealingEnabled && (
            <div className="mt-4 space-y-3">
              <button
                type="button"
                onClick={() => setup.mutate()}
                disabled={setup.isPending}
                className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
              >
                {vault.data.vaultStarted ? t("security.vaultRecreate") : t("security.vaultCreate")}
              </button>
              {setup.isError && <p className="text-sm text-red-600">{apiErrorMessage(setup.error)}</p>}
              {vault.data.vaultStarted && (
                <form
                  className="flex flex-wrap gap-2"
                  onSubmit={(event) => {
                    event.preventDefault();
                    confirm.mutate();
                  }}
                >
                  <input
                    value={confirmKey}
                    onChange={(event) => setConfirmKey(event.target.value)}
                    placeholder={t("security.vaultKeyPlaceholder")}
                    className="min-w-[16rem] flex-1 rounded-xl border px-3 py-2 text-sm"
                    autoComplete="off"
                  />
                  <button
                    type="submit"
                    disabled={confirm.isPending || !confirmKey.trim()}
                    className="rounded-xl border border-teal-700 px-4 py-2 text-sm font-semibold text-teal-800 disabled:opacity-50"
                  >
                    {t("security.vaultConfirm")}
                  </button>
                </form>
              )}
              {confirm.isError && <p className="text-sm text-red-600">{apiErrorMessage(confirm.error)}</p>}
            </div>
          )}

          {vault.data.sealingEnabled && (
            <div className="mt-4 space-y-3">
              {!vault.data.unlocked && (
                <form
                  className="flex flex-wrap gap-2"
                  onSubmit={(event) => {
                    event.preventDefault();
                    unlock.mutate();
                  }}
                >
                  <input
                    value={unlockKey}
                    onChange={(event) => setUnlockKey(event.target.value)}
                    placeholder={t("security.vaultKeyPlaceholder")}
                    className="min-w-[16rem] flex-1 rounded-xl border px-3 py-2 text-sm"
                    autoComplete="off"
                  />
                  <button
                    type="submit"
                    disabled={unlock.isPending || !unlockKey.trim()}
                    className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
                  >
                    {t("security.vaultUnlock")}
                  </button>
                </form>
              )}
              {unlock.isError && <p className="text-sm text-red-600">{apiErrorMessage(unlock.error)}</p>}
              {vault.data.unlocked && (
                <button
                  type="button"
                  onClick={() => lock.mutate()}
                  disabled={lock.isPending}
                  className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-800"
                >
                  {t("security.vaultLock")}
                </button>
              )}
              {vault.data.owner && (
                <form
                  className="flex flex-wrap gap-2"
                  onSubmit={(event) => {
                    event.preventDefault();
                    rotate.mutate();
                  }}
                >
                  <input
                    value={rotateKey}
                    onChange={(event) => setRotateKey(event.target.value)}
                    placeholder={t("security.vaultCurrentKey")}
                    className="min-w-[16rem] flex-1 rounded-xl border px-3 py-2 text-sm"
                    autoComplete="off"
                  />
                  <button
                    type="submit"
                    disabled={rotate.isPending || !rotateKey.trim()}
                    className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold"
                  >
                    {t("security.vaultRotate")}
                  </button>
                </form>
              )}
              {rotate.isError && <p className="text-sm text-red-600">{apiErrorMessage(rotate.error)}</p>}
            </div>
          )}
          <p className="mt-3 text-xs leading-5 text-slate-500">{t("security.vaultSupportNote")}</p>
        </section>
      )}

      <section className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="font-medium">{t("security.locksTitle")}</h2>
        <ol className="mt-3 list-decimal space-y-3 pl-5 text-sm leading-6 text-slate-700">
          <li>{t("security.lockPassword")}</li>
          <li>{t("security.lockBank")}</li>
          <li>{t("security.lockMarket")}</li>
          <li>{t("security.lockGst")}</li>
        </ol>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-5">
        <h2 className="font-medium">{t("security.whoTitle")}</h2>
        <ul className="mt-3 space-y-2 text-sm leading-6 text-slate-700">
          <li>{t("security.whoOwner")}</li>
          <li>{t("security.whoStaff")}</li>
          <li>{t("security.whoAdmin")}</li>
          <li>{t("security.whoSupport")}</li>
        </ul>
      </section>

      <section className="rounded-2xl border border-amber-100 bg-amber-50/70 p-5">
        <h2 className="font-medium text-amber-950">{t("security.sayTitle")}</h2>
        <p className="mt-2 text-sm leading-6 text-amber-950/90">{t("security.sayBody")}</p>
      </section>

      <p className="text-sm text-slate-600">
        {t("security.help")}{" "}
        <Link className="font-medium text-teal-800 underline" to="/support">
          {t("nav.support")}
        </Link>
      </p>
    </div>
  );
}
