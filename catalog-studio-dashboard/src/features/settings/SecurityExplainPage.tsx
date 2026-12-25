import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Check, Copy, KeyRound, Lock, ShieldCheck } from "lucide-react";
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
  const [showAdvanced, setShowAdvanced] = useState(false);
  const [copied, setCopied] = useState("");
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
    enabled: Boolean(showAdvanced && vault.data?.owner && vault.data?.vaultStarted),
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

  async function copyText(label: string, value: string) {
    try {
      await navigator.clipboard.writeText(value);
      setCopied(label);
      window.setTimeout(() => setCopied(""), 2000);
    } catch {
      setCopied("");
    }
  }

  const billsStatus = !vault.data?.hasStore
    ? t("security.noStoreShort")
    : vault.data.sealingEnabled
      ? vault.data.unlocked
        ? t("security.billsUnlocked")
        : t("security.billsLocked")
      : t("security.billsOpen");

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wide text-teal-800">{t("security.kicker")}</p>
        <h1 className="mt-1 text-2xl font-semibold text-slate-900">{t("security.pageTitle")}</h1>
        <p className="mt-2 text-sm text-slate-600">{t("security.pageIntro")}</p>
      </div>

      <section className="rounded-2xl border border-slate-200 bg-white p-5">
        <div className="flex items-center gap-2">
          <ShieldCheck className="text-teal-800" size={20} />
          <h2 className="font-medium">{t("security.proofTitle")}</h2>
        </div>
        <div className="mt-4 grid gap-2 sm:grid-cols-2">
          <StatusChip ok label={t("security.chipPassword")} detail={t("security.chipPasswordDetail")} />
          <StatusChip
            ok={Boolean(account.data && (account.data.marketplaceConnections === 0 || account.data.marketplaceSecretsProtected > 0))}
            label={t("security.chipMarket")}
            detail={
              account.data
                ? account.data.marketplaceConnections > 0
                  ? t("security.marketplaceOn")
                  : t("security.marketplaceOff")
                : t("security.loading")
            }
          />
          {store.data?.hasStore && (
            <StatusChip
              ok={Boolean(store.data.bankSaved)}
              label={t("security.chipBank")}
              detail={
                store.data.bankSaved
                  ? t("security.bankOn", { mask: store.data.bankAccountMasked ? ` (${store.data.bankAccountMasked})` : "" })
                  : t("security.bankEmpty")
              }
            />
          )}
          {store.data?.hasStore && (
            <StatusChip
              ok={Boolean(store.data.panSaved)}
              label={t("security.chipPan")}
              detail={store.data.panSaved ? t("security.panOn") : t("security.panEmpty")}
            />
          )}
          <StatusChip
            ok={Boolean(vault.data?.sealingEnabled)}
            label={t("security.chipBills")}
            detail={vault.isLoading ? t("security.loading") : billsStatus}
          />
        </div>
      </section>

      {vault.data?.hasStore && (
        <section className="rounded-2xl border border-slate-200 bg-white p-5">
          <div className="flex items-start gap-3">
            <KeyRound className="mt-0.5 text-teal-800" size={20} />
            <div>
              <h2 className="font-medium">{t("security.billLockTitle")}</h2>
              <p className="mt-1 text-sm text-slate-600">{t("security.billLockIntro")}</p>
            </div>
          </div>

          {shownKey && (
            <div className="mt-4 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-950">
              <p className="font-semibold">{t("security.vaultKeyOnce")}</p>
              <div className="mt-2 flex flex-wrap items-center gap-2">
                <p className="break-all font-mono text-base">{shownKey}</p>
                <button
                  type="button"
                  onClick={() => copyText("key", shownKey)}
                  className="inline-flex items-center gap-1 rounded-lg border border-amber-300 bg-white px-2.5 py-1 text-xs font-semibold"
                >
                  {copied === "key" ? <Check size={14} /> : <Copy size={14} />}
                  {copied === "key" ? t("security.copied") : t("security.copyKey")}
                </button>
              </div>
            </div>
          )}
          {shownCodes.length > 0 && (
            <div className="mt-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-950">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="font-semibold">{t("security.vaultRecoveryOnce")}</p>
                <button
                  type="button"
                  onClick={() => copyText("codes", shownCodes.join("\n"))}
                  className="inline-flex items-center gap-1 rounded-lg border border-amber-300 bg-white px-2.5 py-1 text-xs font-semibold"
                >
                  {copied === "codes" ? <Check size={14} /> : <Copy size={14} />}
                  {copied === "codes" ? t("security.copied") : t("security.copyCodes")}
                </button>
              </div>
              <ul className="mt-2 grid gap-1 font-mono text-sm sm:grid-cols-2">
                {shownCodes.map((code) => (
                  <li key={code}>{code}</li>
                ))}
              </ul>
            </div>
          )}
          {shownGrant && (
            <div className="mt-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-950">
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
              {!vault.data.vaultStarted && (
                <ol className="list-decimal space-y-1 pl-5 text-sm text-slate-600">
                  <li>{t("security.billLockStep1")}</li>
                  <li>{t("security.billLockStep2")}</li>
                  <li>{t("security.billLockStep3")}</li>
                </ol>
              )}
              <button
                type="button"
                onClick={() => setup.mutate()}
                disabled={setup.isPending}
                className="rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
              >
                {vault.data.vaultStarted ? t("security.vaultRecreate") : t("security.turnOnBillLock")}
              </button>
              {setup.isError && <p className="text-sm text-red-600">{apiErrorMessage(setup.error)}</p>}
              {vault.data.vaultStarted && (
                <form
                  className="space-y-3 rounded-xl border border-slate-200 p-4"
                  onSubmit={(event) => {
                    event.preventDefault();
                    confirm.mutate();
                  }}
                >
                  <p className="text-sm font-medium text-slate-800">{t("security.confirmBillLock")}</p>
                  <p className="text-sm text-amber-900">{t("security.vaultLostKeyWarning")}</p>
                  <label className="flex items-start gap-2 text-sm text-slate-700">
                    <input
                      type="checkbox"
                      checked={savedAck}
                      onChange={(event) => setSavedAck(event.target.checked)}
                      className="mt-1"
                    />
                    <span>{t("security.vaultSavedAck")}</span>
                  </label>
                  <label className="block text-sm">
                    <span className="font-medium">{t("security.pasteBillKey")}</span>
                    <input
                      value={confirmKey}
                      onChange={(event) => setConfirmKey(event.target.value)}
                      placeholder={t("security.vaultKeyPlaceholder")}
                      className="mt-1 w-full rounded-xl border px-3 py-2 text-sm"
                      autoComplete="off"
                    />
                  </label>
                  <button
                    type="submit"
                    disabled={confirm.isPending || !confirmKey.trim() || !savedAck}
                    className="rounded-xl bg-teal-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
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
              <p className="inline-flex items-center gap-1.5 rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-700">
                <Lock size={12} /> {vault.data.unlocked ? t("security.billsUnlocked") : t("security.billsLocked")}
              </p>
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
                <button
                  type="button"
                  onClick={() => setShowAdvanced((value) => !value)}
                  className="text-sm font-medium text-teal-800 underline"
                >
                  {showAdvanced ? t("security.hideKeyOptions") : t("security.keyOptions")}
                </button>
              )}
              {vault.data.owner && showAdvanced && (
                <div className="space-y-3 rounded-xl border border-slate-200 p-3">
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
                  {rotate.isError && <p className="text-sm text-red-600">{apiErrorMessage(rotate.error)}</p>}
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
                  {issueRecovery.isError && <p className="text-sm text-red-600">{apiErrorMessage(issueRecovery.error)}</p>}
                  <form
                    className="space-y-2"
                    onSubmit={(event) => {
                      event.preventDefault();
                      issueGrant.mutate();
                    }}
                  >
                    <p className="text-sm text-slate-600">{t("security.grantHint")}</p>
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
                  {issueGrant.isError && <p className="text-sm text-red-600">{apiErrorMessage(issueGrant.error)}</p>}
                  {vault.data.breakGlassActive && (
                    <button
                      type="button"
                      onClick={() => revokeGrant.mutate()}
                      disabled={revokeGrant.isPending}
                      className="rounded-xl border border-red-300 px-4 py-2 text-sm font-semibold text-red-700"
                    >
                      {t("security.vaultRevokeGrant")}
                    </button>
                  )}
                  <div>
                    <p className="text-sm font-medium">{t("security.vaultAuditTitle")}</p>
                    <p className="mt-1 text-xs text-slate-500">
                      {t("security.vaultRecoveryLeft", { count: vault.data.recoveryCodesRemaining || 0 })}
                    </p>
                    <ul className="mt-2 max-h-48 space-y-1 overflow-auto text-xs text-slate-600">
                      {(audit.data || []).map((row) => (
                        <li key={`${row.createdAt}-${row.action}`}>
                          {new Date(row.createdAt).toLocaleString("en-IN")} · {row.action}
                        </li>
                      ))}
                      {!audit.isLoading && (audit.data || []).length === 0 && <li>{t("security.vaultAuditEmpty")}</li>}
                    </ul>
                  </div>
                </div>
              )}
            </div>
          )}
        </section>
      )}

      <p className="text-sm text-slate-600">
        {t("security.needHelp")}{" "}
        <Link className="font-medium text-teal-800 underline" to="/support">
          {t("nav.support")}
        </Link>
      </p>
    </div>
  );
}

function StatusChip({ ok, label, detail }: { ok: boolean; label: string; detail: string }) {
  return (
    <div className="rounded-xl border border-slate-100 bg-slate-50 px-3 py-2.5">
      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
      <p className={`mt-1 text-sm ${ok ? "text-teal-900" : "text-slate-700"}`}>{detail}</p>
    </div>
  );
}
