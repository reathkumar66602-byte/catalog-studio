import { useState, type ReactNode } from "react";
import { Download, Printer } from "lucide-react";
import { printPdfBlob } from "../../utils/printPdf";
import { downloadBillPdf, fetchBillPdfBlob } from "./wholesale";

type Props = {
  url: string;
  orderNumber?: string | null;
  /** Applied to both Download and Print buttons. */
  className?: string;
  /** Download button label/content. Defaults to "Download bill PDF". */
  children?: ReactNode;
  /** Compact table style (icons + short labels). */
  compact?: boolean;
};

/**
 * Company-standard PDF actions: Download + Print side-by-side (gap-2).
 * Print opens the device print dialog (laptop / phone) — only shown when a PDF URL exists.
 */
export function BillPdfButton({ url, orderNumber, className, children, compact }: Props) {
  const [busy, setBusy] = useState<"download" | "print" | null>(null);
  const [error, setError] = useState("");

  const baseClass =
    className ||
    "inline-flex items-center gap-1.5 rounded-xl border border-teal-700 px-4 py-2 text-sm font-semibold text-teal-800 hover:bg-teal-50 disabled:opacity-50";

  const onDownload = async () => {
    setError("");
    setBusy("download");
    try {
      await downloadBillPdf(url, orderNumber);
    } catch {
      setError("Download failed. Try again.");
      window.open(url, "_blank", "noopener,noreferrer");
    } finally {
      setBusy(null);
    }
  };

  const onPrint = async () => {
    setError("");
    setBusy("print");
    try {
      const blob = await fetchBillPdfBlob(url);
      await printPdfBlob(blob);
    } catch (ex) {
      setError(ex instanceof Error ? ex.message : "Print failed. Try Download PDF.");
    } finally {
      setBusy(null);
    }
  };

  return (
    <div className="space-y-1">
      <div className="inline-flex flex-wrap items-center gap-2">
        <button type="button" disabled={busy != null} onClick={onDownload} className={baseClass}>
          {busy === "download" ? (
            "Downloading…"
          ) : children ? (
            children
          ) : compact ? (
            <>
              <Download size={12} /> PDF
            </>
          ) : (
            <>
              <Download size={14} /> Download bill PDF
            </>
          )}
        </button>
        <button
          type="button"
          disabled={busy != null}
          onClick={onPrint}
          title="Opens your device print dialog (choose a connected printer)"
          className={baseClass}
        >
          {busy === "print" ? (
            "Printing…"
          ) : (
            <>
              <Printer size={compact ? 12 : 14} /> Print
            </>
          )}
        </button>
      </div>
      {error && <p className="text-xs text-red-600">{error}</p>}
    </div>
  );
}
