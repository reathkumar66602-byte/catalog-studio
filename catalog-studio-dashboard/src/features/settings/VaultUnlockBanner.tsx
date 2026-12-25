import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { useI18n } from "../../i18n/LanguageProvider";

type VaultStatus = {
  hasStore: boolean;
  sealingEnabled: boolean;
  unlocked: boolean;
};

export function vaultLockedError(error: unknown) {
  if (!error || typeof error !== "object" || !("response" in error)) return false;
  const status = (error as { response?: { status?: number } }).response?.status;
  return status === 423;
}

export function VaultUnlockBanner({ force }: { force?: boolean }) {
  const { t } = useI18n();
  const queryClient = useQueryClient();
  const [key, setKey] = useState("");
  const vault = useQuery({
    queryKey: ["store-vault"],
    queryFn: async () => (await api.get("/wholesale/supplier/vault")).data.data as VaultStatus,
    retry: false,
  });
  const unlock = useMutation({
    mutationFn: async () => (await api.post("/wholesale/supplier/vault/unlock", { vaultKey: key })).data.data,
    onSuccess: async () => {
      setKey("");
      await queryClient.invalidateQueries();
    },
  });

  if (!force && (!vault.data?.sealingEnabled || vault.data.unlocked)) {
    return null;
  }
  if (!force && vault.isError) {
    return null;
  }

  return (
    <section className="rounded-2xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-950">
      <p className="font-semibold">{t("security.vaultLockedTitle")}</p>
      <p className="mt-1 leading-6">{t("security.vaultLockedBody")}</p>
      <form
        className="mt-3 flex flex-wrap gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          if (key.trim()) unlock.mutate();
        }}
      >
        <input
          value={key}
          onChange={(event) => setKey(event.target.value)}
          placeholder={t("security.vaultKeyPlaceholder")}
          className="min-w-[16rem] flex-1 rounded-xl border border-amber-300 bg-white px-3 py-2"
          autoComplete="off"
        />
        <button
          type="submit"
          disabled={unlock.isPending || !key.trim()}
          className="rounded-xl bg-teal-700 px-4 py-2 font-semibold text-white disabled:opacity-50"
        >
          {unlock.isPending ? t("security.vaultUnlocking") : t("security.vaultUnlock")}
        </button>
      </form>
      {unlock.isError && <p className="mt-2 text-red-700">{apiErrorMessage(unlock.error)}</p>}
      <Link className="mt-2 inline-block font-medium text-teal-800 underline" to="/settings/security">
        {t("security.open")}
      </Link>
    </section>
  );
}
