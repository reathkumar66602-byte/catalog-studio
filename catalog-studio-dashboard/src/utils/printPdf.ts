/**
 * Opens the system print dialog for a PDF blob (desktop + mobile).
 * Uses a hidden iframe when possible; falls back to a new tab if the browser blocks it.
 * There is no separate "printer permission" API in browsers — print() is the standard prompt.
 */
export async function printPdfBlob(blob: Blob): Promise<void> {
  const type = blob.type && blob.type.includes("pdf") ? blob.type : "application/pdf";
  const pdfBlob = blob.type === type ? blob : new Blob([blob], { type: "application/pdf" });
  const objectUrl = URL.createObjectURL(pdfBlob);

  const cleanup = () => {
    window.setTimeout(() => URL.revokeObjectURL(objectUrl), 60_000);
  };

  try {
    await printViaIframe(objectUrl);
    cleanup();
    return;
  } catch {
    // fall through
  }

  const win = window.open(objectUrl, "_blank", "noopener,noreferrer");
  if (!win) {
    cleanup();
    throw new Error("Allow pop-ups to print this PDF, or use Download instead.");
  }

  const tryPrint = () => {
    try {
      win.focus();
      win.print();
    } catch {
      // User can print from the opened tab (⋯ → Print).
    }
  };

  // Some mobile browsers fire load late or not at all for blob PDFs.
  win.addEventListener("load", tryPrint);
  window.setTimeout(tryPrint, 700);
  cleanup();
}

export async function printPdfBytes(bytes: Uint8Array): Promise<void> {
  const copy = new Uint8Array(bytes);
  await printPdfBlob(new Blob([copy], { type: "application/pdf" }));
}

function printViaIframe(objectUrl: string): Promise<void> {
  return new Promise((resolve, reject) => {
    const iframe = document.createElement("iframe");
    iframe.setAttribute("title", "Print PDF");
    iframe.style.position = "fixed";
    iframe.style.right = "0";
    iframe.style.bottom = "0";
    iframe.style.width = "0";
    iframe.style.height = "0";
    iframe.style.border = "0";
    iframe.style.opacity = "0";
    iframe.style.pointerEvents = "none";

    const done = (ok: boolean, err?: Error) => {
      window.setTimeout(() => iframe.remove(), 2_000);
      if (ok) resolve();
      else reject(err || new Error("Print failed"));
    };

    iframe.onload = () => {
      try {
        const frameWindow = iframe.contentWindow;
        if (!frameWindow) {
          done(false, new Error("Print frame unavailable"));
          return;
        }
        frameWindow.focus();
        frameWindow.print();
        done(true);
      } catch (ex) {
        done(false, ex instanceof Error ? ex : new Error("Print blocked"));
      }
    };
    iframe.onerror = () => done(false, new Error("Could not load PDF for printing"));

    document.body.appendChild(iframe);
    iframe.src = objectUrl;

    window.setTimeout(() => {
      // If onload never fires (some Android WebViews), reject so caller can fall back.
      if (!iframe.contentDocument && !iframe.contentWindow) {
        done(false, new Error("Print frame timeout"));
      }
    }, 4_000);
  });
}
