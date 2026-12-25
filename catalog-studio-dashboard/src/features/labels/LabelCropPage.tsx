import { useEffect, useState, type ReactNode } from "react";
import { Download, Printer } from "lucide-react";
import { printPdfBytes } from "../../utils/printPdf";
import { marketplaceSupportsStoreCard, type LabelMarketplace, type PrinterMode } from "./pdf/cropLabels";
import { cropShippingLabelsViaApi } from "./pdf/cropLabelsApi";
import { cropDownloadName, downloadPdf } from "./pdf/download";
import { marketplaceReviewLabel, normalizeReviewUrl } from "./pdf/thankYouCard";
import { FileRow, ToolCard } from "./LabelToolUi";

const MAX_BYTES = 40 * 1024 * 1024;

type Props = {
  marketplace: LabelMarketplace;
  title: string;
  description: string;
  logo: ReactNode;
  extraLinks: ReactNode;
  defaultPrinter?: PrinterMode;
};

function storeLinkStorageKey(marketplace: LabelMarketplace) {
  return `cs-label-store-url-${marketplace}`;
}

export function LabelCropPage({ marketplace, title, description, logo, extraLinks, defaultPrinter = "label" }: Props) {
  const showStoreLink = marketplaceSupportsStoreCard(marketplace);
  const [file, setFile] = useState<File | null>(null);
  const [printer, setPrinter] = useState<PrinterMode>(defaultPrinter);
  const [storeUrl, setStoreUrl] = useState(() => {
    if (!marketplaceSupportsStoreCard(marketplace)) return "";
    try {
      // Prefer new key; fall back to older review-url key if present.
      return (
        localStorage.getItem(storeLinkStorageKey(marketplace)) ||
        localStorage.getItem(`cs-label-review-url-${marketplace}`) ||
        ""
      );
    } catch {
      return "";
    }
  });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [prepared, setPrepared] = useState<Uint8Array | null>(null);
  const [savedName, setSavedName] = useState("");
  const [printBusy, setPrintBusy] = useState(false);
  const [printError, setPrintError] = useState("");

  function onChoose(list: FileList | null) {
    const next = list?.[0];
    if (!next) return;
    if (next.type !== "application/pdf" && !next.name.toLowerCase().endsWith(".pdf")) {
      setError("Choose a PDF file");
      setFile(null);
      return;
    }
    if (next.size > MAX_BYTES) {
      setError("PDF must be 40MB or smaller");
      setFile(null);
      return;
    }
    setError("");
    setSavedName("");
    setFile(next);
  }

  useEffect(() => {
    if (!showStoreLink) return;
    try {
      if (storeUrl.trim()) {
        localStorage.setItem(storeLinkStorageKey(marketplace), storeUrl.trim());
      } else {
        localStorage.removeItem(storeLinkStorageKey(marketplace));
      }
    } catch {
      // ignore storage failures
    }
  }, [marketplace, showStoreLink, storeUrl]);

  useEffect(() => {
    if (!file) {
      setPrepared(null);
      return;
    }
    let cancelled = false;
    setBusy(true);
    setError("");
    setPrepared(null);
    void (async () => {
      try {
        const normalized = showStoreLink ? normalizeReviewUrl(storeUrl) : null;
        if (showStoreLink && storeUrl.trim() && !normalized) {
          throw new Error("Enter a valid http(s) store link, or leave the field empty");
        }
        const bytes = await cropShippingLabelsViaApi(file, {
          marketplace,
          printer,
          reviewUrl: normalized || undefined,
        });
        if (!cancelled) setPrepared(bytes);
      } catch (err) {
        if (!cancelled) {
          setPrepared(null);
          setError(err instanceof Error ? err.message : "Could not crop this PDF");
        }
      } finally {
        if (!cancelled) setBusy(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [file, marketplace, printer, showStoreLink, storeUrl]);

  function save(bytes: Uint8Array) {
    const name = cropDownloadName();
    downloadPdf(bytes, name);
    setSavedName(name);
  }

  function prepare() {
    if (!prepared) {
      setError("Choose a PDF file");
      return;
    }
    save(prepared);
  }

  async function printPrepared() {
    if (!prepared) {
      setPrintError("Prepare labels first");
      return;
    }
    setPrintError("");
    setPrintBusy(true);
    try {
      await printPdfBytes(prepared);
    } catch (ex) {
      setPrintError(ex instanceof Error ? ex.message : "Print failed. Try Download instead.");
    } finally {
      setPrintBusy(false);
    }
  }

  const platform = marketplaceReviewLabel(marketplace);
  const hasStoreLink = showStoreLink && Boolean(normalizeReviewUrl(storeUrl));

  const buildId =
    typeof window !== "undefined"
      ? (window as Window & { __CS_LABEL_PDF_BUILD__?: string }).__CS_LABEL_PDF_BUILD__
      : undefined;

  return (
    <ToolCard title={title}>
      <p className="mt-3 text-sm leading-relaxed text-slate-600 dark:text-slate-400">{description}</p>
      {buildId ? (
        <p className="mt-1 font-mono text-[11px] text-slate-400" title="Label PDF crop build — must match after deploy">
          crop build: {buildId}
        </p>
      ) : null}
      <p className="mt-4 text-sm text-slate-600 dark:text-slate-400">
        Simply upload a PDF file to use the auto-all label crop tool.
      </p>
      <FileRow logo={logo}>
        <input
          type="file"
          accept="application/pdf,.pdf"
          className="w-full text-sm file:mr-3 file:rounded-lg file:border file:border-slate-300 file:bg-white file:px-3 file:py-1.5"
          onChange={(event) => onChoose(event.target.files)}
        />
      </FileRow>
      <div className="mt-4 flex flex-wrap items-center gap-5 text-sm">
        <label className="flex items-center gap-2">
          <input
            type="radio"
            name={`${marketplace}-printer`}
            checked={printer === "label"}
            onChange={() => setPrinter("label")}
          />
          Label Printer
        </label>
        <label className="flex items-center gap-2">
          <input
            type="radio"
            name={`${marketplace}-printer`}
            checked={printer === "a4"}
            onChange={() => setPrinter("a4")}
          />
          A4 Printer
        </label>
      </div>

      {showStoreLink ? (
        <div className="mt-5 rounded-2xl border border-slate-200 bg-slate-50 p-4 dark:border-slate-700 dark:bg-slate-950/60">
          <label className="block text-sm font-semibold text-slate-800 dark:text-slate-100">
            Store link (optional)
          </label>
          <p className="mt-1 text-xs text-slate-500">
            Paste your {platform} store link. We add a thank-you QR card directly under each bill.
          </p>
          <input
            type="url"
            value={storeUrl}
            onChange={(e) => setStoreUrl(e.target.value)}
            placeholder={`https://… your ${platform.toLowerCase()} store link`}
            className="mt-3 w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-900"
          />
          {hasStoreLink && (
            <p className="mt-2 text-xs font-medium text-teal-800 dark:text-teal-300">
              Thank-you QR cards will be included for {platform}.
            </p>
          )}
        </div>
      ) : null}

      <div className="mt-5 flex flex-wrap items-center gap-2">
        <button
          type="button"
          onClick={prepare}
          disabled={busy || !prepared}
          className="inline-flex items-center gap-2 rounded-xl bg-sky-800 px-5 py-2.5 text-sm font-semibold text-white hover:bg-sky-900 disabled:opacity-50"
        >
          <Download className="h-4 w-4" />
          {busy ? "Preparing..." : "Prepare Shipping Labels"}
        </button>
        {prepared && (
          <button
            type="button"
            onClick={() => void printPrepared()}
            disabled={busy || printBusy}
            title="Opens your device print dialog (choose a connected printer)"
            className="inline-flex items-center gap-2 rounded-xl border border-sky-800 px-5 py-2.5 text-sm font-semibold text-sky-900 hover:bg-sky-50 disabled:opacity-50"
          >
            <Printer className="h-4 w-4" />
            {printBusy ? "Printing…" : "Print"}
          </button>
        )}
      </div>
      {savedName && (
        <p className="mt-3 text-sm text-slate-600 dark:text-slate-400">
          Saved to Downloads as {savedName}.{" "}
          {prepared && (
            <button type="button" className="font-semibold text-sky-800 underline" onClick={() => save(prepared)}>
              Download again
            </button>
          )}
          {hasStoreLink ? (
            <span className="mt-1 block text-xs text-slate-500">Includes thank-you + QR cards for {platform}.</span>
          ) : null}
        </p>
      )}
      {printError && <p className="mt-2 text-sm text-red-600">{printError}</p>}
      {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
      <div className="mt-6 flex flex-wrap gap-3">{extraLinks}</div>
    </ToolCard>
  );
}
