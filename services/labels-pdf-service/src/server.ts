import express from "express";
import multer from "multer";
import { pathToFileURL } from "node:url";
import path from "node:path";

const PORT = Number(process.env.PORT || 8092);
const PLATFORM_API_URL = (process.env.PLATFORM_API_URL || "http://127.0.0.1:8082").replace(/\/$/, "");
const MAX_BYTES = 40 * 1024 * 1024;
const MAX_CONCURRENT = Number(process.env.LABELS_PDF_MAX_CONCURRENT || 3);
const RATE_LIMIT_PER_MINUTE = Number(process.env.LABELS_PDF_RATE_LIMIT_PER_MINUTE || 20);
const GUEST_RATE_LIMIT_PER_MINUTE = Number(process.env.LABELS_PDF_GUEST_RATE_LIMIT_PER_MINUTE || 8);
const SKIP_AUTH =
  process.env.NODE_ENV !== "production" && process.env.LABELS_PDF_SKIP_AUTH === "1";

const MARKETPLACES = new Set(["flipkart", "meesho", "amazon"]);
const PRINTERS = new Set(["label", "a4"]);

type CropModule = {
  cropShippingLabels: (
    fileBytes: ArrayBuffer | Uint8Array,
    options: { marketplace: "flipkart" | "meesho" | "amazon"; printer: "label" | "a4"; reviewUrl?: string },
  ) => Promise<Uint8Array>;
};

const cropModuleUrl = pathToFileURL(
  process.env.CROP_MODULE ||
    path.resolve(process.cwd(), "../../catalog-studio-dashboard/src/features/labels/pdf/cropLabels.ts"),
).href;

const upload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: MAX_BYTES, files: 1 },
});

const hits = new Map<string, number[]>();
let activeJobs = 0;

function jsonError(res: express.Response, status: number, message: string) {
  res.status(status).json({ message });
}

function clientKey(req: express.Request, userId: string) {
  return userId || req.ip || "anon";
}

function allowRate(key: string, limit = RATE_LIMIT_PER_MINUTE) {
  const now = Date.now();
  const windowStart = now - 60_000;
  const recent = (hits.get(key) || []).filter((ts) => ts > windowStart);
  if (recent.length >= limit) {
    hits.set(key, recent);
    return false;
  }
  recent.push(now);
  hits.set(key, recent);
  return true;
}

function clientIp(req: express.Request) {
  const forwarded = String(req.headers["x-forwarded-for"] || "")
    .split(",")[0]
    .trim();
  return forwarded || req.ip || "anon";
}

async function requireSeller(req: express.Request, res: express.Response) {
  if (SKIP_AUTH) {
    return { id: "local-dev", guest: false };
  }
  const auth = String(req.headers.authorization || "");
  if (!auth.startsWith("Bearer ")) {
    jsonError(res, 401, "Sign in to crop shipping labels");
    return null;
  }
  let response: Response;
  try {
    response = await fetch(`${PLATFORM_API_URL}/api/v1/me`, {
      headers: { Authorization: auth },
    });
  } catch {
    jsonError(res, 503, "Could not verify your session. Try again in a moment.");
    return null;
  }
  if (response.status === 401) {
    jsonError(res, 401, "Sign in to crop shipping labels");
    return null;
  }
  if (!response.ok) {
    jsonError(res, 503, "Could not verify your session. Try again in a moment.");
    return null;
  }
  const body = (await response.json()) as {
    data?: {
      id?: string;
      requiresRecharge?: boolean;
      accessEntitled?: boolean;
      enabledFeatures?: string[];
    };
  };
  const me = body.data;
  if (!me?.id) {
    jsonError(res, 401, "Sign in to crop shipping labels");
    return null;
  }
  if (me.requiresRecharge || me.accessEntitled === false) {
    jsonError(res, 402, "Recharge a plan to crop shipping labels");
    return null;
  }
  if (Array.isArray(me.enabledFeatures) && me.enabledFeatures.length > 0 && !me.enabledFeatures.includes("labels")) {
    jsonError(res, 403, "Label tools are not enabled for this account");
    return null;
  }
  return { id: String(me.id), guest: false };
}

async function requireSellerOrGuest(req: express.Request, res: express.Response) {
  const auth = String(req.headers.authorization || "");
  if (!auth.startsWith("Bearer ")) {
    return { id: `guest:${clientIp(req)}`, guest: true };
  }
  return requireSeller(req, res);
}

const app = express();
app.disable("x-powered-by");
app.set("trust proxy", 1);

app.get(["/health", "/api/v1/labels/health"], (_req, res) => {
  res.json({ status: "UP", service: "labels-pdf-service" });
});

app.post("/api/v1/labels/crop", upload.single("file"), async (req, res) => {
  const user = await requireSellerOrGuest(req, res);
  if (!user) return;

  const rateLimit = user.guest ? GUEST_RATE_LIMIT_PER_MINUTE : RATE_LIMIT_PER_MINUTE;
  if (!allowRate(clientKey(req, user.id), rateLimit)) {
    jsonError(res, 429, "Too many crop requests. Wait a minute and try again.");
    return;
  }
  if (activeJobs >= MAX_CONCURRENT) {
    jsonError(res, 503, "Crop service is busy. Try again in a moment.");
    return;
  }

  const file = req.file;
  if (!file?.buffer?.length) {
    jsonError(res, 400, "Choose a PDF file");
    return;
  }
  const name = (file.originalname || "").toLowerCase();
  const mime = (file.mimetype || "").toLowerCase();
  if (mime && mime !== "application/pdf" && mime !== "application/octet-stream" && !name.endsWith(".pdf")) {
    jsonError(res, 400, "Choose a PDF file");
    return;
  }
  if (!name.endsWith(".pdf") && mime !== "application/pdf") {
    jsonError(res, 400, "Choose a PDF file");
    return;
  }

  const marketplace = String(req.body?.marketplace || "").toLowerCase();
  const printer = String(req.body?.printer || "").toLowerCase();
  const reviewUrl = String(req.body?.reviewUrl || "").trim();
  if (!MARKETPLACES.has(marketplace)) {
    jsonError(res, 400, "Choose Flipkart, Meesho, or Amazon");
    return;
  }
  if (!PRINTERS.has(printer)) {
    jsonError(res, 400, "Choose a label printer or A4 printer");
    return;
  }

  activeJobs += 1;
  try {
    const crop = (await import(cropModuleUrl)) as CropModule;
    const pdf = await crop.cropShippingLabels(file.buffer, {
      marketplace: marketplace as "flipkart" | "meesho" | "amazon",
      printer: printer as "label" | "a4",
      reviewUrl: marketplace === "meesho" ? reviewUrl || undefined : undefined,
    });
    res.setHeader("Content-Type", "application/pdf");
    res.setHeader("Content-Disposition", "attachment; filename=\"catalogStudioCrop.pdf\"");
    res.setHeader("Cache-Control", "no-store");
    res.setHeader("X-CS-Label-Pdf-Build", process.env.CS_LABEL_PDF_BUILD || "labels-pdf-service");
    res.send(Buffer.from(pdf));
  } catch (err) {
    const message = err instanceof Error ? err.message : "Could not crop this PDF";
    jsonError(res, 400, message);
  } finally {
    activeJobs = Math.max(0, activeJobs - 1);
  }
});

app.use((err: unknown, _req: express.Request, res: express.Response, _next: express.NextFunction) => {
  if (err && typeof err === "object" && "code" in err && (err as { code?: string }).code === "LIMIT_FILE_SIZE") {
    jsonError(res, 400, "PDF must be 40MB or smaller");
    return;
  }
  jsonError(res, 400, "Could not crop this PDF");
});

app.listen(PORT, "0.0.0.0", () => {
  console.log(`labels-pdf-service listening on ${PORT}`);
});
