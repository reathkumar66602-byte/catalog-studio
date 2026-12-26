import { useEffect, useRef, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router-dom";
import { ArrowRight, Camera, Download, Sparkles, Upload, X } from "lucide-react";
import { api, apiErrorMessage } from "../../api/client";
import type { AnalysisResult, ApiResponse, SubscriptionStatus } from "../../types";
import { useI18n } from "../../i18n/LanguageProvider";
import { CameraCaptureModal } from "../../components/CameraCaptureModal";
import { useCameraCapture } from "../../components/useCameraCapture";
import { optimizeUploadImage, preferNativeCamera } from "../../components/imageOptimize";

type Preview = { file: File; url: string };
type CameraSlot = "front" | "back" | "combo";

type ShootImage = {
  id: string;
  kind: string;
  url: string;
  downloadable: boolean;
  sortOrder: number;
};

type ShootQuota = {
  plan: string;
  accessEntitled: boolean;
  unlimited: boolean;
  shootPhotosUsed: number;
  shootPhotosLimit: number;
  shootPhotosRemaining: number;
  aiAnalysesUsed: number;
  aiAnalysesLimit: number;
  aiAnalysesRemaining: number;
};

type ShootResult = {
  id: string;
  mode: string;
  modelAge: string;
  marketplace: boolean;
  trialLimited: boolean;
  status: string;
  errorMessage?: string;
  images: ShootImage[];
  createdAt: string;
};

const AGE_GROUPS = [
  {
    label: "Baby & kids",
    ages: [
      ["0-1", "0–1 yrs"],
      ["1-2", "1–2 yrs"],
      ["3-4", "3–4 yrs"],
      ["5-6", "5–6 yrs"],
      ["7-8", "7–8 yrs"],
      ["9-10", "9–10 yrs"],
      ["11-12", "11–12 yrs"],
    ],
  },
  {
    label: "Teen",
    ages: [
      ["13-15", "13–15 yrs"],
      ["16-19", "16–19 yrs"],
    ],
  },
  {
    label: "Adult",
    ages: [
      ["20-25", "20–25 yrs"],
      ["26-32", "26–32 yrs"],
      ["33-40", "33–40 yrs"],
      ["41-50", "41–50 yrs"],
      ["50+", "50+ yrs"],
    ],
  },
] as const;

const ANGLES = [
  { id: "FRONT", label: "Front" },
  { id: "BACK", label: "Back" },
  { id: "SIDE", label: "Side" },
  { id: "SHOP", label: "Shop shot" },
] as const;

export const MODEL_GENDERS = [
  { id: "FEMALE", label: "Female", hint: "Women / Girls" },
  { id: "MALE", label: "Male", hint: "Men / Boys" },
  { id: "AUTO", label: "Auto", hint: "Match from photo" },
] as const;

export const MEESHO_BACKGROUNDS = [
  {
    id: "AUTO",
    label: "Auto",
    hint: "Default — AI picks a beautiful scene that matches this cloth and style",
  },
  {
    id: "FESTIVE_HOME",
    label: "Festive home",
    hint: "Marigolds, brass lamp, fairy lights — best for ethnic & kidswear",
  },
  {
    id: "LIVING_ROOM",
    label: "Living room",
    hint: "Cream sofa, plants, soft daylight",
  },
  {
    id: "COURTYARD",
    label: "Courtyard",
    hint: "Bright veranda with plants and natural light",
  },
] as const;

export const DEFAULT_MEESHO_BACKGROUND = MEESHO_BACKGROUNDS[0].id;

const KIND_LABEL: Record<string, string> = {
  FRONT: "Front",
  BACK: "Back",
  SIDE: "Side",
  SHOP: "Shop shot",
  MARKETPLACE: "Flipkart / Amazon",
  MEESHO: "Meesho",
};

export function plannedImageCount(input: {
  angles: string[];
  flipkart: boolean;
  mode: "SINGLE" | "COMBO";
  productCount: number;
  trial: boolean;
}) {
  const total = input.angles.length;
  if (input.trial) return Math.min(total, 1);
  return total;
}

export function ShootPage() {
  const { t } = useI18n();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const access = useQuery({
    queryKey: ["sub"],
    queryFn: async () => (await api.get("/subscriptions/current")).data.data as SubscriptionStatus,
  });
  const recentShoots = useQuery({
    queryKey: ["shoots-recent"],
    queryFn: async () => (await api.get("/shoots")).data.data as ShootResult[],
    staleTime: 30_000,
  });
  const shootQuota = useQuery({
    queryKey: ["shoot-quota"],
    queryFn: async () => (await api.get("/shoots/quota")).data.data as ShootQuota,
    staleTime: 15_000,
    retry: false,
  });

  const [mode, setMode] = useState<"SINGLE" | "COMBO">("SINGLE");
  const [front, setFront] = useState<Preview | null>(null);
  const [back, setBack] = useState<Preview | null>(null);
  const [products, setProducts] = useState<Preview[]>([]);
  const [modelGender, setModelGender] = useState<string>("");
  const [modelAge, setModelAge] = useState("");
  const [angles, setAngles] = useState<string[]>(["FRONT"]);
  const [flipkart, setFlipkart] = useState(false);
  const [meeshoBackground, setMeeshoBackground] = useState<string>(DEFAULT_MEESHO_BACKGROUND);
  const [loading, setLoading] = useState(false);
  const [progress, setProgress] = useState(0);
  const [error, setError] = useState("");
  const [result, setResult] = useState<ShootResult | null>(null);
  const [analyzingShootId, setAnalyzingShootId] = useState<string | null>(null);
  const [analyzeMarketplace, setAnalyzeMarketplace] = useState("MEESHO");
  const [cameraSlot, setCameraSlot] = useState<CameraSlot | null>(null);
  const camera = useCameraCapture();
  const nativeCameraInputRef = useRef<HTMLInputElement | null>(null);
  const nativeCameraTargetRef = useRef<CameraSlot>("front");

  const trial = Boolean(access.data?.trialActive);

  useEffect(() => {
    if (!loading) return;
    setProgress(8);
    const ticks = [18, 28, 38, 48, 58, 68, 76, 84, 90, 94];
    let index = 0;
    const timer = window.setInterval(() => {
      if (index >= ticks.length) {
        window.clearInterval(timer);
        return;
      }
      setProgress(ticks[index]);
      index += 1;
    }, 1400);
    return () => window.clearInterval(timer);
  }, [loading]);

  const backUnlocked = mode === "SINGLE" && Boolean(back);
  const imageCount = plannedImageCount({
    angles,
    flipkart,
    mode,
    productCount: mode === "COMBO" ? products.length : 1,
    trial,
  });

  function toggleAngle(id: string) {
    if (id === "BACK" && !backUnlocked) return;
    setAngles((current) => (current.includes(id) ? current.filter((item) => item !== id) : [...current, id]));
  }

  function replacePreview(current: Preview | null, file: File | null) {
    if (current) URL.revokeObjectURL(current.url);
    return file ? { file, url: URL.createObjectURL(file) } : null;
  }

  async function applyFileToSlot(slot: CameraSlot, rawFile: File | null) {
    if (!rawFile) {
      if (slot === "front") setFront((curr) => replacePreview(curr, null));
      if (slot === "back") {
        setBack((curr) => replacePreview(curr, null));
        setAngles((current) => current.filter((item) => item !== "BACK"));
      }
      return;
    }
    const file = await optimizeUploadImage(rawFile, { maxEdge: 1440, quality: 0.86 });
    if (slot === "front") {
      setFront((curr) => replacePreview(curr, file));
    } else if (slot === "back") {
      setBack((curr) => replacePreview(curr, file));
    } else {
      setProducts((curr) => {
        if (curr.length >= 6) return curr;
        return [...curr, { file, url: URL.createObjectURL(file) }];
      });
    }
  }

  function openFastCamera(slot: CameraSlot) {
    if (slot === "combo" && products.length >= 6) return;
    // On phones, native hardware camera opens instantaneously with autofocus and zero WebRTC warm-up delay.
    if (preferNativeCamera() && nativeCameraInputRef.current) {
      nativeCameraTargetRef.current = slot;
      nativeCameraInputRef.current.click();
      return;
    }
    setCameraSlot(slot);
    void camera.openCamera();
  }

  async function generate() {
    if (!modelGender) {
      setError("Choose model gender (Female, Male, or Auto)");
      return;
    }
    if (!modelAge) {
      setError(t("shoot.chooseAge"));
      return;
    }
    if (mode === "SINGLE" && !front) {
      setError(t("shoot.frontRequiredErr"));
      return;
    }
    if (mode === "COMBO" && products.length === 0) {
      setError(t("shoot.frontRequiredErr"));
      return;
    }
    if (angles.length === 0) {
      setError("Choose at least one photo to generate");
      return;
    }
    setLoading(true);
    setProgress(5);
    setError("");
    const form = new FormData();
    form.append("mode", mode);
    form.append("modelGender", modelGender);
    form.append("modelAge", modelAge);
    form.append("flipkart", String(flipkart));
    if (!flipkart) form.append("meeshoBackground", meeshoBackground);
    angles.forEach((angle) => form.append("angles", angle));
    if (mode === "SINGLE" && front) form.append("front", front.file);
    if (mode === "SINGLE" && back) form.append("back", back.file);
    if (mode === "COMBO") products.forEach((item) => form.append("products", item.file));
    try {
      const { data } = await api.post<ApiResponse<ShootResult>>("/shoots", form, { timeout: 300000 });
      setProgress(100);
      setResult(data.data);
      void qc.invalidateQueries({ queryKey: ["shoots-recent"] });
      void qc.invalidateQueries({ queryKey: ["shoot-quota"] });
    } catch (err) {
      setError(apiErrorMessage(err, "Could not generate catalog photos"));
    } finally {
      setLoading(false);
    }
  }

  async function analyzeShootOnce(shoot: ShootResult) {
    setError("");
    setAnalyzingShootId(shoot.id);
    try {
      const { data } = await api.post<ApiResponse<AnalysisResult>>(
        `/shoots/${shoot.id}/analyze`,
        null,
        { params: { marketplace: analyzeMarketplace }, timeout: 120000 },
      );
      sessionStorage.setItem("cs_analysis", JSON.stringify(data.data));
      navigate(`/products/${data.data.productId}/review#go-live`);
    } catch (err) {
      setError(apiErrorMessage(err, "Could not analyze shoot photos"));
    } finally {
      setAnalyzingShootId(null);
    }
  }

  const cameraRemainingSlots =
    cameraSlot === "combo" ? Math.max(0, 6 - products.length) : 1;

  const recentReady = (recentShoots.data || []).filter(
    (s) => s.images.length > 0 && s.id !== result?.id,
  );

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold">{t("shoot.title")}</h1>
          <p className="text-slate-500">{t("shoot.subtitle")}</p>
        </div>
        {shootQuota.data && !shootQuota.data.unlimited && shootQuota.data.accessEntitled && (
          <div
            className={`rounded-2xl border px-3.5 py-2 text-xs font-medium ${
              shootQuota.data.shootPhotosRemaining === 0
                ? "border-amber-300 bg-amber-50 text-amber-900 dark:border-amber-800 dark:bg-amber-950/40 dark:text-amber-200"
                : "border-slate-200 bg-white text-slate-700 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-200"
            }`}
          >
            <span>
              Shoot photos this month: <strong>{shootQuota.data.shootPhotosUsed}</strong> /{" "}
              <strong>{shootQuota.data.shootPhotosLimit}</strong>
            </span>
            <span className="ml-2 text-teal-700 dark:text-teal-400">
              · {shootQuota.data.shootPhotosRemaining} left
            </span>
          </div>
        )}
      </div>

      <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <Step n={1} title={t("shoot.upload")} hint={t("shoot.frontRequired")} />
        <div className="mt-4 flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => setMode("SINGLE")}
            className={mode === "SINGLE" ? "rounded-full bg-teal-700 px-4 py-2 text-sm font-medium text-white" : "rounded-full border border-slate-200 px-4 py-2 text-sm font-medium"}
          >
            Single product
          </button>
          <button
            type="button"
            onClick={() => setMode("COMBO")}
            className={mode === "COMBO" ? "rounded-full bg-teal-700 px-4 py-2 text-sm font-medium text-white" : "rounded-full border border-slate-200 px-4 py-2 text-sm font-medium"}
          >
            Combo · up to 6
          </button>
        </div>
        {mode === "SINGLE" ? (
          <div className="mt-4 grid gap-3 sm:grid-cols-2">
            <Drop
              label="Front photo"
              required
              preview={front}
              onFile={(file) => void applyFileToSlot("front", file)}
              onCamera={() => openFastCamera("front")}
              useCameraLabel={t("analyze.useCamera")}
            />
            <Drop
              label="Back photo"
              hint="Optional"
              preview={back}
              onFile={(file) => void applyFileToSlot("back", file)}
              onCamera={() => openFastCamera("back")}
              useCameraLabel={t("analyze.useCamera")}
            />
          </div>
        ) : (
          <div className="mt-4">
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
              {products.map((item, index) => (
                <div key={item.url} className="relative overflow-hidden rounded-2xl border border-slate-200">
                  <img src={item.url} alt="" className="h-36 w-full bg-slate-50 object-contain" />
                  <button
                    type="button"
                    className="absolute right-2 top-2 rounded-full bg-white px-2 py-1 text-xs shadow-sm"
                    onClick={() => {
                      URL.revokeObjectURL(item.url);
                      setProducts(products.filter((_, i) => i !== index));
                    }}
                  >
                    Remove
                  </button>
                </div>
              ))}
              {products.length < 6 && (
                <div className="flex h-36 flex-col items-center justify-center gap-2 rounded-2xl border border-dashed border-slate-300 bg-slate-50 p-3 text-center text-sm text-slate-600 dark:border-slate-700 dark:bg-slate-950/40">
                  <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-xl bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-teal-800">
                    <Upload size={14} /> Add photo
                    <input
                      type="file"
                      accept="image/jpeg,image/png,image/webp"
                      multiple
                      className="hidden"
                      onChange={async (event) => {
                        const list = Array.from(event.target.files || []);
                        event.target.value = "";
                        for (const f of list.slice(0, Math.max(0, 6 - products.length))) {
                          await applyFileToSlot("combo", f);
                        }
                      }}
                    />
                  </label>
                  <button
                    type="button"
                    onClick={() => openFastCamera("combo")}
                    className="inline-flex items-center gap-1.5 rounded-xl border border-teal-700 bg-white px-3 py-1.5 text-xs font-semibold text-teal-800 hover:bg-teal-50 dark:bg-slate-900 dark:text-teal-300"
                  >
                    <Camera size={14} /> {t("analyze.useCamera")}
                  </button>
                </div>
              )}
            </div>
            <p className="mt-2 text-xs text-slate-500">{products.length} of 6 photos</p>
          </div>
        )}
      </section>

      <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <Step n={2} title="Model gender & age" hint="Pick Female or Male so menswear always gets a male model and womenswear gets a female model." />

        <p className="mt-4 text-sm font-medium">
          Model gender <span className="text-red-600">*</span>
        </p>
        <div className="mt-2 grid grid-cols-3 gap-2">
          {MODEL_GENDERS.map((g) => {
            const active = modelGender === g.id;
            return (
              <button
                key={g.id}
                type="button"
                onClick={() => setModelGender(g.id)}
                className={
                  active
                    ? "rounded-2xl border-2 border-teal-700 bg-teal-50 px-3 py-2.5 text-left transition dark:bg-teal-950/50"
                    : "rounded-2xl border border-slate-200 px-3 py-2.5 text-left transition hover:border-slate-300 dark:border-slate-700"
                }
              >
                <span className={`block text-sm font-semibold ${active ? "text-teal-900 dark:text-teal-100" : ""}`}>
                  {g.label}
                </span>
                <span className="block text-[11px] text-slate-500">{g.hint}</span>
              </button>
            );
          })}
        </div>

        <p className="mt-4 text-sm font-medium">Model age <span className="text-red-600">*</span> <span className="font-normal text-slate-500">match the size you sell</span></p>
        <div className="mt-3 space-y-3">
          {AGE_GROUPS.map((group) => (
            <div key={group.label}>
              <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-500">{group.label}</p>
              <div className="mt-2 flex flex-wrap gap-2">
                {group.ages.map(([value, label]) => (
                  <button
                    key={value}
                    type="button"
                    onClick={() => setModelAge(value)}
                    className={
                      modelAge === value
                        ? "rounded-full border border-teal-700 bg-teal-50 px-3 py-1.5 text-sm font-medium text-teal-900"
                        : "rounded-full border border-slate-200 px-3 py-1.5 text-sm"
                    }
                  >
                    {label}
                  </button>
                ))}
              </div>
            </div>
          ))}
        </div>
      </section>

      <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <Step n={3} title="What you'll get" hint={trial ? "Your free trial makes 1 image. A paid plan makes the full set." : "Every selected angle is generated from your garment photo."} />
        <div className="mt-4 flex flex-wrap gap-2">
          {ANGLES.map((angle) => {
            const locked = angle.id === "BACK" && !backUnlocked;
            const on = angles.includes(angle.id);
            return (
              <button
                key={angle.id}
                type="button"
                disabled={locked}
                onClick={() => toggleAngle(angle.id)}
                className={`rounded-full border px-3 py-1.5 text-sm ${
                  locked
                    ? "cursor-not-allowed border-slate-200 text-slate-400"
                    : on
                      ? "border-teal-700 bg-teal-50 font-medium text-teal-900"
                      : "border-slate-200"
                }`}
              >
                {on && !locked ? "✓ " : ""}
                {angle.label}
              </button>
            );
          })}
        </div>
        <p className="mt-3 text-sm text-slate-600">
          Product only is the same garment shot without any model — same background, same light, 100% the same product.
        </p>
        {!backUnlocked && mode === "SINGLE" && (
          <p className="mt-1 text-sm text-slate-500">Upload a back photo to unlock the back angle.</p>
        )}

        <label className="mt-4 flex cursor-pointer items-start gap-3 rounded-2xl border border-slate-200 px-4 py-3">
          <input
            type="checkbox"
            className="mt-1 h-4 w-4"
            checked={flipkart}
            onChange={(event) => setFlipkart(event.target.checked)}
          />
          <span>
            <span className="font-medium">Flipkart / Amazon</span>
            <span className="mt-1 block text-sm text-slate-500">
              White background on every photo. These images are for Flipkart and Amazon.
            </span>
          </span>
        </label>
        {!flipkart && (
          <div className="mt-4 space-y-3">
            <div>
              <p className="font-medium">Meesho background</p>
              <p className="mt-1 text-sm text-slate-500">
                Styled scene for Meesho — not a plain white backdrop. Auto matches the scene to the garment.
              </p>
            </div>
            <div className="grid gap-2 sm:grid-cols-2">
              {MEESHO_BACKGROUNDS.map((bg) => {
                const selected = meeshoBackground === bg.id;
                return (
                  <button
                    key={bg.id}
                    type="button"
                    onClick={() => setMeeshoBackground(bg.id)}
                    className={
                      selected
                        ? "rounded-2xl border-2 border-teal-700 bg-teal-50 px-3 py-3 text-left dark:bg-teal-950/40"
                        : "rounded-2xl border border-slate-200 px-3 py-3 text-left hover:border-slate-300"
                    }
                  >
                    <span className="block text-sm font-medium">{bg.label}</span>
                    <span className="mt-1 block text-xs text-slate-500">{bg.hint}</span>
                  </button>
                );
              })}
            </div>
          </div>
        )}

        <div className="mt-4 flex items-center justify-between rounded-2xl bg-slate-50 px-4 py-3 text-sm dark:bg-slate-800">
          <span>
            <span className="font-semibold">{imageCount} image{imageCount === 1 ? "" : "s"}</span>
            <span className="text-violet-700"> · {imageCount} credit{imageCount === 1 ? "" : "s"}</span>
          </span>
          {trial && <span className="text-slate-500">1 left on trial</span>}
        </div>
      </section>

      {error && <p className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">{error}</p>}
      {result?.errorMessage && result.status === "PARTIAL" && (
        <p className="text-sm text-amber-800">{result.errorMessage}</p>
      )}
      {result?.trialLimited && (
        <p className="text-sm text-slate-600">Free trial generated 1 image. A paid plan generates every angle you select.</p>
      )}

      {loading && (
        <div className="space-y-2 rounded-2xl border border-slate-200 bg-white px-4 py-3">
          <div className="flex items-center justify-between text-sm">
            <span className="font-medium text-slate-800">{t("shoot.generating")}</span>
            <span className="tabular-nums font-semibold text-teal-800">{progress}%</span>
          </div>
          <div className="h-2.5 overflow-hidden rounded-full bg-slate-100">
            <div
              className="h-full rounded-full bg-teal-600 transition-[width] duration-500 ease-out"
              style={{ width: `${Math.min(progress, 100)}%` }}
            />
          </div>
          <p className="text-xs text-slate-500">{t("shoot.progressHint")}</p>
        </div>
      )}

      <button
        type="button"
        onClick={generate}
        disabled={loading || imageCount === 0}
        className="w-full rounded-2xl bg-slate-800 px-5 py-3 font-semibold text-white disabled:opacity-60"
      >
        {loading ? t("shoot.generatingPct", { pct: progress }) : t("shoot.generate")}
      </button>

      {(result?.images.length ?? 0) > 0 && result && (
        <section className="space-y-4 rounded-3xl border border-teal-200 bg-white p-5 shadow-sm dark:border-teal-900 dark:bg-slate-900">
          <ShootNextStepsBar
            marketplace={analyzeMarketplace}
            onMarketplaceChange={setAnalyzeMarketplace}
            analyzing={analyzingShootId === result.id}
            onAnalyze={() => void analyzeShootOnce(result)}
          />
          <div className="grid gap-3 sm:grid-cols-2">
            {result.images.map((image) => (
              <figure key={image.id} className="overflow-hidden rounded-2xl border border-slate-200 bg-white dark:border-slate-700 dark:bg-slate-950">
                <img src={image.url} alt={KIND_LABEL[image.kind] || "Catalog photo"} className="max-h-[720px] w-full bg-slate-50 object-contain" />
                <figcaption className="flex items-center justify-between px-3 py-2 text-sm">
                  <span>{KIND_LABEL[image.kind] || image.kind}</span>
                  <button type="button" className="inline-flex items-center gap-1 font-medium text-teal-800" onClick={() => downloadShootImage(result.id, image)}>
                    <Download size={14} /> {t("shoot.download")}
                  </button>
                </figcaption>
              </figure>
            ))}
          </div>
        </section>
      )}

      {recentReady.length > 0 && (
        <section className="space-y-3 rounded-3xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-800 dark:bg-slate-900">
          <div>
            <h2 className="font-semibold">Recent shoots — reuse anytime</h2>
            <p className="text-xs text-slate-500">
              Analyze any shoot once to save a master product and publish to Meesho, Flipkart, Amazon, Myntra, and Wholesale Store.
            </p>
          </div>
          <div className="space-y-3">
            {recentReady.slice(0, 6).map((shoot) => (
              <div
                key={shoot.id}
                className="flex flex-wrap items-center gap-3 rounded-2xl border border-slate-200 p-3 dark:border-slate-700"
              >
                <div className="flex gap-1.5">
                  {shoot.images.slice(0, 3).map((img) => (
                    <img
                      key={img.id}
                      src={img.url}
                      alt=""
                      className="h-14 w-12 rounded-lg border border-slate-100 bg-slate-50 object-cover"
                    />
                  ))}
                </div>
                <div className="min-w-0 flex-1 text-sm">
                  <p className="font-medium">
                    {shoot.images.length} photo{shoot.images.length === 1 ? "" : "s"} · Age {shoot.modelAge}
                  </p>
                  <p className="text-xs text-slate-500">
                    {shoot.createdAt ? new Date(shoot.createdAt).toLocaleString("en-IN") : ""}
                  </p>
                </div>
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    disabled={analyzingShootId !== null}
                    onClick={() => void analyzeShootOnce(shoot)}
                    className="inline-flex items-center gap-1.5 rounded-xl bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-teal-800 disabled:opacity-60"
                  >
                    <Sparkles size={13} />
                    {analyzingShootId === shoot.id ? "Analyzing…" : "Analyze once → Central Inventory"}
                  </button>
                </div>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* Fast native phone camera input (instant launch on Android/iOS without WebRTC init delay) */}
      <input
        ref={nativeCameraInputRef}
        type="file"
        accept="image/*"
        capture="environment"
        className="hidden"
        onChange={(event) => {
          const file = event.target.files?.[0] || null;
          event.target.value = "";
          if (file) void applyFileToSlot(nativeCameraTargetRef.current, file);
        }}
      />

      <CameraCaptureModal
        open={camera.open}
        stream={camera.stream}
        startError={camera.startError}
        remainingSlots={cameraRemainingSlots}
        onClose={() => {
          camera.close();
          setCameraSlot(null);
        }}
        onRetryLive={camera.retryLive}
        onCapture={(file) => {
          if (cameraSlot) void applyFileToSlot(cameraSlot, file);
        }}
      />
    </div>
  );
}

function ShootNextStepsBar({
  marketplace,
  onMarketplaceChange,
  analyzing,
  onAnalyze,
}: {
  marketplace: string;
  onMarketplaceChange: (value: string) => void;
  analyzing: boolean;
  onAnalyze: () => void;
}) {
  return (
    <div className="space-y-3 rounded-2xl border border-teal-200 bg-teal-50/60 p-4 dark:border-teal-900 dark:bg-teal-950/30">
      <div>
        <h2 className="text-sm font-semibold text-teal-950 dark:text-teal-100">
          Analyze once → Central Inventory (All Channels)
        </h2>
        <p className="mt-0.5 text-xs text-slate-600 dark:text-slate-300">
          Analyze these photos once to create one master product, then publish stock to Meesho, Flipkart, Amazon,
          Myntra, and your Wholesale Store without ever re-analyzing.
        </p>
      </div>
      <div className="flex flex-wrap items-center gap-2">
        <select
          value={marketplace}
          onChange={(e) => onMarketplaceChange(e.target.value)}
          aria-label="Primary SEO style"
          className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-medium dark:border-slate-700 dark:bg-slate-900"
        >
          <option value="MEESHO">SEO style: Meesho</option>
          <option value="FLIPKART">SEO style: Flipkart</option>
          <option value="AMAZON">SEO style: Amazon</option>
        </select>
        <button
          type="button"
          disabled={analyzing}
          onClick={onAnalyze}
          className="inline-flex items-center gap-1.5 rounded-xl bg-teal-700 px-3.5 py-2 text-xs font-semibold text-white hover:bg-teal-800 disabled:opacity-60"
        >
          <Sparkles size={14} />
          {analyzing ? "Analyzing photos…" : "Analyze once → Central Inventory & Channels"}
          <ArrowRight size={14} />
        </button>
      </div>
    </div>
  );
}

function Step({ n, title, hint }: { n: number; title: string; hint: string }) {
  return (
    <div className="flex items-start gap-3">
      <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-teal-700 text-sm font-semibold text-white">{n}</span>
      <div>
        <h2 className="font-semibold">{title}</h2>
        <p className="text-sm text-slate-500">{hint}</p>
      </div>
    </div>
  );
}

function Drop({
  label,
  hint,
  required,
  preview,
  onFile,
  onCamera,
  useCameraLabel,
}: {
  label: string;
  hint?: string;
  required?: boolean;
  preview: Preview | null;
  onFile: (file: File | null) => void;
  onCamera: () => void;
  useCameraLabel: string;
}) {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  return (
    <div className="relative isolate flex min-h-48 flex-col items-center justify-center overflow-hidden rounded-2xl border border-dashed border-slate-300 bg-slate-50 p-4 text-center dark:border-slate-700 dark:bg-slate-950/40">
      {preview ? (
        <>
          <img src={preview.url} alt="" className="absolute inset-0 h-full w-full bg-slate-50 object-contain" />
          <button
            type="button"
            onClick={() => onFile(null)}
            aria-label={`Remove ${label}`}
            className="absolute right-2 top-2 z-[2] rounded-full bg-white/95 p-1.5 text-slate-700 shadow-sm hover:bg-white"
          >
            <X size={14} />
          </button>
          <div className="relative z-[1] mt-auto flex flex-wrap items-center justify-center gap-2 pt-24">
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              className="inline-flex items-center gap-1 rounded-full bg-white/95 px-2.5 py-1 text-xs font-medium text-slate-800 shadow-sm hover:bg-white"
            >
              <Upload size={12} /> Replace
            </button>
            <button
              type="button"
              onClick={onCamera}
              className="inline-flex items-center gap-1 rounded-full bg-teal-700/95 px-2.5 py-1 text-xs font-medium text-white shadow-sm hover:bg-teal-800"
            >
              <Camera size={12} /> Retake
            </button>
          </div>
        </>
      ) : (
        <>
          <Upload className="text-teal-700" size={20} />
          <span className="mt-2 text-sm font-medium">
            {label} {required && <span className="text-red-600">*</span>}
          </span>
          <span className="text-xs text-slate-500">{required ? "Required" : hint}</span>
          <div className="mt-3 flex flex-wrap items-center justify-center gap-2">
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              className="inline-flex items-center gap-1.5 rounded-xl bg-teal-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-teal-800"
            >
              <Upload size={13} /> Tap to upload
            </button>
            <button
              type="button"
              onClick={onCamera}
              className="inline-flex items-center gap-1.5 rounded-xl border border-teal-700 bg-white px-3 py-1.5 text-xs font-semibold text-teal-800 hover:bg-teal-50 dark:bg-slate-900 dark:text-teal-300"
            >
              <Camera size={13} /> {useCameraLabel}
            </button>
          </div>
        </>
      )}
      <input
        ref={fileInputRef}
        type="file"
        accept="image/jpeg,image/png,image/webp"
        className="hidden"
        onChange={(event) => {
          const file = event.target.files?.[0] || null;
          event.target.value = "";
          onFile(file);
        }}
      />
    </div>
  );
}

async function downloadShootImage(shootId: string, image: ShootImage) {
  const response = await api.get(`/shoots/${shootId}/images/${image.id}/download`, { responseType: "blob" });
  const header = response.headers["content-type"];
  const type = typeof header === "string" ? header : "image/png";
  const ext = type.includes("jpeg") || type.includes("jpg") ? "jpg" : type.includes("webp") ? "webp" : "png";
  const blob = new Blob([response.data], { type });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = image.kind === "MARKETPLACE"
    ? `flipkart-amazon-${image.sortOrder}.${ext}`
    : image.kind === "MEESHO"
      ? `meesho-${image.sortOrder}.${ext}`
      : `${image.kind.toLowerCase()}.${ext}`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}
