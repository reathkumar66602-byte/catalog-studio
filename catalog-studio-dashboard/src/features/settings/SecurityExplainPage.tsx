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
  recoveryCodesRemaining?: number;
  rotationRequired?: boolean;
  rotationReason?: string | null;
  breakGlassActive?: boolean;
  breakGlassExpiresAt?: string | null;
  sharedUnlockCache?: boolean;
};

type VaultSecrets = {
  vaultKey?: string | null;
  warning?: string;
  recoveryCodes?: string[];
};

type VaultAuditRow = {
  action: string;
  actorUserId?: number | null;
  actorRole?: string | null;
  detail?: string | null;
  createdAt: string;
};

export function SecurityExplainPage() {
  const { t } = useI18n();
  const queryClient = useQueryClient();
  const [shownKey, setShownKey] = useState("");
  const [shownCodes, setShownCodes] = useState<string[]>([]);
  const [shownGrant, setShownGrant] = useState("");
  const [confirmKey, setConfirmKey] = useState("");
  const [savedAck, setSavedAck] = useState(false);
  const [unlockKey, setUnlockKey] = useState("");
  const [recoverCode, setRecoverCode] = useState("");
  const [rotateKey, setRotateKey] = useState("");
  const [recoveryIssueKey, setRecoveryIssueKey] = useState("");
  const [breakGlassKey, setBreakGlassKey] = useState("");
  const [ticketRef, setTicketRef] = useState("");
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
  const audit = useQuery({
    queryKey: ["store-vault-audit"],
    queryFn: async () => (await api.get("/wholesale/supplier/vault/audit")).data.data as VaultAuditRow[],
    enabled: Boolean(vault.data?.owner && vault.data?.vaultStarted),
    retry: false,
  });

  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: ["store-vault"] });
    await queryClient.invalidateQueries({ queryKey: ["store-vault-audit"] });
    await queryClient.invalidateQueries({ queryKey: ["store-security"] });
    await queryClient.invalidateQueries({ queryKey: ["ws-bills"] });
    await queryClient.invalidateQueries({ queryKey: ["ws-supplier-orders"] });
    await queryClient.invalidateQueries({ queryKey: ["ws-supplier-parties"] });
  };

  const showSecrets = (data: VaultSecrets) => {
    setShownKey(data.vaultKey || "");
    setShownCodes(data.recoveryCodes || []);
  };

  const setup = useMutation({
    mutationFn: async () => (await api.post("/wholesale/supplier/vault/setup")).data.data as VaultSecrets,
    onSuccess: async (data) => {
      showSecrets(data);
      await refresh();
    },
  });
  const confirm = useMutation({
    mutationFn: async () =>
      api.post("/wholesale/supplier/vault/confirm", { vaultKey: confirmKey, savedAcknowledged: savedAck }),
    onSuccess: async () => {
      setConfirmKey("");
      setSavedAck(false);
      setShownKey("");
      setShownCodes([]);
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
      (await api.post("/wholesale/supplier/vault/rotate", { currentKey: rotateKey.trim() || null })).data.data as VaultSecrets,
    onSuccess: async (data) => {
      setRotateKey("");
      showSecrets(data);
      await refresh();
    },
  });
  const recover = useMutation({
    mutationFn: async () => api.post("/wholesale/supplier/vault/recover", { recoveryCode: recoverCode }),
    onSuccess: async () => {
      setRecoverCode("");
      await refresh();
    },
  });
  const issueRecovery = useMutation({
    mutationFn: async () =>
      (await api.post("/wholesale/supplier/vault/recovery-codes", { vaultKey: recoveryIssueKey })).data.data as VaultSecrets,
    onSuccess: async (data) => {
      setRecoveryIssueKey("");
      showSecrets(data);
      await refresh();
    },
  });
  const issueGrant = useMutation({
    mutationFn: async () =>
      (
        await api.post("/wholesale/supplier/vault/break-glass", {
          vaultKey: breakGlassKey,
          ticketRef: ticketRef.trim() || null,
          hours: 2,
        })
      ).data.data as { grantCode: string },
    onSuccess: async (data) => {
      setBreakGlassKey("");
      setShownGrant(data.grantCode);
      await refresh();
    },
  });
  const revokeGrant = useMutation({
    mutationFn: async () => api.post("/wholesale/supplier/vault/break-glass/revoke"),
    onSuccess: async () => {
      setShownGrant("");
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
          {shownCodes.length > 0 && (
            <div className="mt-3 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-950">
              <p className="font-semibold">{t("security.vaultRecoveryOnce")}</p>
              <ul className="mt-2 space-y-1 font-mono text-sm">
                {shownCodes.map((code) => (
                  <li key={code}>{code}</li>
                ))}
              </ul>
            </div>
          )}
          {shownGrant && (
            <div className="mt-3 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-950">
              <p className="font-semibold">{t("security.vaultGrantOnce")}</p>
              <p className="mt-2 break-all font-mono text-base">{shownGrant}</p>
            </div>
          )}
          {vault.data.rotationRequired && (
            <p className="mt-3 rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-red-800">
              {t("security.vaultRotateRequired")}
            </p>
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
                  className="space-y-3"
                  onSubmit={(event) => {
                    event.preventDefault();
                    confirm.mutate();
                  }}
                >
                  <p className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-950">
                    {t("security.vaultLostKeyWarning")}
                  </p>
                  <label className="flex items-start gap-2 text-sm text-slate-700">
                    <input
                      type="checkbox"
                      checked={savedAck}
                      onChange={(event) => setSavedAck(event.target.checked)}
                      className="mt-1"
                    />
                    <span>{t("security.vaultSavedAck")}</span>
                  </label>
                  <div className="flex flex-wrap gap-2">
                    <input
                      value={confirmKey}
                      onChange={(event) => setConfirmKey(event.target.value)}
                      placeholder={t("security.vaultKeyPlaceholder")}
                      className="min-w-[16rem] flex-1 rounded-xl border px-3 py-2 text-sm"
                      autoComplete="off"
                    />
                    <button
                      type="submit"
                      disabled={confirm.isPending || !confirmKey.trim() || !savedAck}
                      className="rounded-xl border border-teal-700 px-4 py-2 text-sm font-semibold text-teal-800 disabled:opacity-50"
                    >
                      {t("security.vaultConfirm")}
                    </button>
                  </div>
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
              {vault.data.owner && !vault.data.unlocked && (
                <form
                  className="flex flex-wrap gap-2"
                  onSubmit={(event) => {
                    event.preventDefault();
                    recover.mutate();
                  }}
                >
                  <input
                    value={recoverCode}
                    onChange={(event) => setRecoverCode(event.target.value)}
                    placeholder={t("security.vaultRecoveryPlaceholder")}
                    className="min-w-[16rem] flex-1 rounded-xl border px-3 py-2 text-sm"
                    autoComplete="off"
                  />
                  <button
                    type="submit"
                    disabled={recover.isPending || !recoverCode.trim()}
                    className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold"
                  >
                    {t("security.vaultRecover")}
                  </button>
                </form>
              )}
              {recover.isError && <p className="text-sm text-red-600">{apiErrorMessage(recover.error)}</p>}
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
                  {vault.data.rotationRequired && vault.data.unlocked && (
                    <p className="w-full text-sm text-slate-600">{t("security.vaultRotateAfterRecovery")}</p>
                  )}
                  <input
                    value={rotateKey}
                    onChange={(event) => setRotateKey(event.target.value)}
                    placeholder={t("security.vaultCurrentKey")}
                    className="min-w-[16rem] flex-1 rounded-xl border px-3 py-2 text-sm"
                    autoComplete="off"
                  />
                  <button
                    type="submit"
                    disabled={rotate.isPending || (!rotateKey.trim() && !(vault.data.rotationRequired && vault.data.unlocked))}
                    className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold"
                  >
                    {t("security.vaultRotate")}
                  </button>
                </form>
              )}
              {rotate.isError && <p className="text-sm text-red-600">{apiErrorMessage(rotate.error)}</p>}
              {vault.data.owner && (
                <form
                  className="flex flex-wrap gap-2"
                  onSubmit={(event) => {
                    event.preventDefault();
                    issueRecovery.mutate();
                  }}
                >
                  <input
                    value={recoveryIssueKey}
                    onChange={(event) => setRecoveryIssueKey(event.target.value)}
                    placeholder={t("security.vaultCurrentKey")}
                    className="min-w-[16rem] flex-1 rounded-xl border px-3 py-2 text-sm"
                    autoComplete="off"
                  />
                  <button
                    type="submit"
                    disabled={issueRecovery.isPending || !recoveryIssueKey.trim()}
                    className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold"
                  >
                    {t("security.vaultNewRecovery")}
                  </button>
                </form>
              )}
              {issueRecovery.isError && <p className="text-sm text-red-600">{apiErrorMessage(issueRecovery.error)}</p>}
              {vault.data.owner && (
                <form
                  className="space-y-2"
                  onSubmit={(event) => {
                    event.preventDefault();
                    issueGrant.mutate();
                  }}
                >
                  <p className="text-sm text-slate-600">{t("security.vaultBreakGlassHint")}</p>
                  <div className="flex flex-wrap gap-2">
                    <input
                      value={breakGlassKey}
                      onChange={(event) => setBreakGlassKey(event.target.value)}
                      placeholder={t("security.vaultCurrentKey")}
                      className="min-w-[16rem] flex-1 rounded-xl border px-3 py-2 text-sm"
                      autoComplete="off"
                    />
                    <input
                      value={ticketRef}
                      onChange={(event) => setTicketRef(event.target.value)}
                      placeholder={t("security.vaultTicketPlaceholder")}
                      className="min-w-[10rem] rounded-xl border px-3 py-2 text-sm"
                    />
                    <button
                      type="submit"
                      disabled={issueGrant.isPending || !breakGlassKey.trim()}
                      className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold"
                    >
                      {t("security.vaultIssueGrant")}
                    </button>
                  </div>
                </form>
              )}
              {issueGrant.isError && <p className="text-sm text-red-600">{apiErrorMessage(issueGrant.error)}</p>}
              {vault.data.owner && vault.data.breakGlassActive && (
                <button
                  type="button"
                  onClick={() => revokeGrant.mutate()}
                  disabled={revokeGrant.isPending}
                  className="rounded-xl border border-red-300 px-4 py-2 text-sm font-semibold text-red-700"
                >
                  {t("security.vaultRevokeGrant")}
                </button>
              )}
              {vault.data.owner && (
                <div className="rounded-xl border border-slate-200 p-3">
                  <p className="text-sm font-medium">{t("security.vaultAuditTitle")}</p>
                  <p className="mt-1 text-xs text-slate-500">
                    {t("security.vaultRecoveryLeft", { count: vault.data.recoveryCodesRemaining || 0 })}
                    {vault.data.sharedUnlockCache ? ` · ${t("security.vaultSharedCache")}` : ""}
                  </p>
                  <ul className="mt-2 max-h-48 space-y-1 overflow-auto text-xs text-slate-600">
                    {(audit.data || []).map((row) => (
                      <li key={`${row.createdAt}-${row.action}`}>
                        {new Date(row.createdAt).toLocaleString("en-IN")} · {row.action}
                        {row.actorRole ? ` · ${row.actorRole}` : ""}
                        {row.detail ? ` · ${row.detail}` : ""}
                      </li>
                    ))}
                    {!audit.isLoading && (audit.data || []).length === 0 && <li>{t("security.vaultAuditEmpty")}</li>}
                  </ul>
                </div>
              )}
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
