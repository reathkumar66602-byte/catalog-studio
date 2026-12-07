import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import axios from "axios";
import { Lock, MessageCircle, PlayCircle, Send } from "lucide-react";
import { useEffect, useMemo, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { api, apiErrorMessage } from "../../api/client";
import { useI18n } from "../../i18n/LanguageProvider";
import type { LocaleCode } from "../../i18n/catalog";
import { isStaff } from "../../routes/roles";
import { useAuth } from "../../store/auth";
import type { SubscriptionStatus } from "../../types";

type VideoLang = "EN" | "HI" | "BN";

type TipVideo = {
  id: string;
  title: string;
  kind?: string;
  language?: string;
  seriesKey?: string;
  publicUrl: string;
  contentType: string;
  sizeBytes: number;
  createdAt: string;
};

type TipComment = {
  id: string;
  tipVideoId: string;
  parentId?: string | null;
  body: string;
  userName: string;
  staffReply?: boolean;
  createdAt: string;
};

type LessonGroup = {
  seriesKey: string;
  title: string;
  variants: Partial<Record<VideoLang, TipVideo>>;
};

const LANG_ORDER: VideoLang[] = ["EN", "HI", "BN"];

function formatBytes(n: number) {
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(0)} KB`;
  return `${(n / (1024 * 1024)).toFixed(1)} MB`;
}

function normalizeLang(raw?: string): VideoLang {
  const value = (raw || "EN").toUpperCase();
  if (value === "HI" || value === "BN") return value;
  return "EN";
}

function preferredLang(locale: LocaleCode): VideoLang {
  if (locale === "hi") return "HI";
  if (locale === "bn") return "BN";
  return "EN";
}

function groupLessons(videos: TipVideo[]): LessonGroup[] {
  const map = new Map<string, LessonGroup>();
  for (const video of videos) {
    const seriesKey = video.seriesKey || video.id;
    const language = normalizeLang(video.language);
    const existing = map.get(seriesKey);
    if (existing) {
      existing.variants[language] = video;
      if (!existing.title) existing.title = video.title;
      continue;
    }
    map.set(seriesKey, {
      seriesKey,
      title: video.title,
      variants: { [language]: video },
    });
  }
  return [...map.values()];
}

function pickInitialLang(group: LessonGroup, locale: LocaleCode): VideoLang {
  const preferred = preferredLang(locale);
  if (group.variants[preferred]) return preferred;
  return LANG_ORDER.find((lang) => group.variants[lang]) || "EN";
}

function planIncludesTutorials(sub?: SubscriptionStatus | null) {
  if (!sub?.accessEntitled) return false;
  const plan = (sub.plan || "").toUpperCase();
  if (plan.startsWith("TUTORIAL_")) return true;
  const flag = sub.features?.ecommerceTutorials;
  return flag === true || flag === "true" || (typeof flag === "string" && flag.trim().length > 0);
}

function isAccessDeniedError(error: unknown) {
  if (!axios.isAxiosError(error) || !error.response) return false;
  const status = error.response.status;
  if (status === 401 || status === 403 || status === 402) return true;
  const message = String((error.response.data as { message?: string })?.message || "").toLowerCase();
  return message.includes("unauthorized") || message.includes("forbidden") || message.includes("₹499");
}

export function VideoLibraryPage({
  apiPath,
  titleKey,
  subtitleKey,
  queryKey,
  embedded = false,
  emptyHintKey,
}: {
  apiPath: "/app-guide" | "/tutorials";
  titleKey: string;
  subtitleKey: string;
  queryKey: string;
  /** When true, render as a section under a parent page (no outer page chrome). */
  embedded?: boolean;
  emptyHintKey?: string;
}) {
  const { t } = useI18n();
  const { user } = useAuth();
  const staff = isStaff(user?.role);
  const needsPlan = apiPath === "/tutorials" && !staff;

  const subscription = useQuery({
    queryKey: ["sub"],
    queryFn: async () => (await api.get("/subscriptions/current")).data.data as SubscriptionStatus,
    enabled: needsPlan,
    staleTime: 30_000,
  });

  const lockedByPlan =
    needsPlan && subscription.isSuccess && !planIncludesTutorials(subscription.data);

  const videos = useQuery({
    queryKey: [queryKey],
    queryFn: async () => (await api.get(apiPath)).data.data as TipVideo[],
    enabled: !lockedByPlan && (!needsPlan || subscription.isSuccess || subscription.isError),
    retry: false,
    staleTime: 30_000,
  });

  const lessons = useMemo(() => groupLessons(videos.data || []), [videos.data]);
  const emptyCopy = emptyHintKey ? t(emptyHintKey) : t("tips.empty");
  const showLocked =
    lockedByPlan || (videos.isError && apiPath === "/tutorials" && isAccessDeniedError(videos.error));
  const showGenericError = videos.isError && !showLocked;
  const showLoading =
    !showLocked && (videos.isLoading || (needsPlan && subscription.isLoading && !subscription.isFetched));

  const body = (
    <>
      <div>
        {embedded ? (
          <>
            <h2 className="text-lg font-semibold text-slate-900">{t(titleKey)}</h2>
            <p className="mt-1 text-sm text-slate-500">{t(subtitleKey)}</p>
          </>
        ) : (
          <>
            <h1 className="text-2xl font-semibold text-slate-900">{t(titleKey)}</h1>
            <p className="mt-1 text-sm text-slate-500">{t(subtitleKey)}</p>
          </>
        )}
        <p className="mt-2 text-xs text-slate-500">{t("tips.langHint")}</p>
      </div>

      {showLoading && (
        <div className="space-y-3" aria-busy="true" aria-label={t("tips.loading")}>
          <div className="h-40 animate-pulse rounded-2xl bg-slate-100" />
          <div className="h-40 animate-pulse rounded-2xl bg-slate-100" />
        </div>
      )}

      {showLocked && (
        <div className="rounded-2xl border border-teal-200 bg-teal-50 px-5 py-6 text-teal-950">
          <div className="flex items-start gap-3">
            <span className="mt-0.5 flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-white text-teal-700 shadow-sm">
              <Lock size={18} />
            </span>
            <div>
              <p className="text-base font-semibold">{t("tips.lockedTitle")}</p>
              <p className="mt-2 text-sm leading-relaxed text-teal-900/90">{t("tips.subscribeHint")}</p>
              <Link
                to="/subscription"
                className="mt-4 inline-flex rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-800"
              >
                {t("tips.subscribeCta")}
              </Link>
            </div>
          </div>
        </div>
      )}

      {showGenericError && (
        <div className="rounded-2xl border border-slate-200 bg-white px-5 py-4 text-slate-800">
          <p className="text-sm font-medium">{t("tips.loadError")}</p>
          <p className="mt-1 text-xs text-slate-500">{apiErrorMessage(videos.error)}</p>
          <button
            type="button"
            className="mt-3 text-sm font-medium text-teal-700 hover:underline"
            onClick={() => void videos.refetch()}
          >
            Try again
          </button>
        </div>
      )}

      {!showLoading && !showLocked && !showGenericError && lessons.length === 0 && (
        <div className="rounded-2xl border border-dashed border-slate-200 bg-white px-6 py-12 text-center text-sm text-slate-500">
          {emptyCopy}
        </div>
      )}

      {!showLocked && (
        <div className="grid gap-5">
          {lessons.map((lesson) => (
            <LessonCard key={lesson.seriesKey} lesson={lesson} apiPath={apiPath} queryKey={queryKey} />
          ))}
        </div>
      )}
    </>
  );

  if (embedded) {
    return <section className="space-y-6">{body}</section>;
  }

  return <div className="mx-auto max-w-5xl space-y-6 p-4 md:p-6">{body}</div>;
}

function LessonCard({
  lesson,
  apiPath,
  queryKey,
}: {
  lesson: LessonGroup;
  apiPath: "/app-guide" | "/tutorials";
  queryKey: string;
}) {
  const { t, locale } = useI18n();
  const qc = useQueryClient();
  const [lang, setLang] = useState<VideoLang>(() => pickInitialLang(lesson, locale));
  const [draft, setDraft] = useState("");
  const [open, setOpen] = useState(false);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const wakeLockRef = useRef<WakeLockSentinel | null>(null);

  const available = LANG_ORDER.filter((code) => lesson.variants[code]);
  const active = lesson.variants[lang] || lesson.variants[available[0]];

  useEffect(() => {
    if (!lesson.variants[lang] && available[0]) {
      setLang(available[0]);
    }
    // Only re-sync when the active language disappears from the series.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [lesson.seriesKey, lang, lesson.variants.EN?.id, lesson.variants.HI?.id, lesson.variants.BN?.id]);

  async function requestWakeLock() {
    try {
      if (!("wakeLock" in navigator)) return;
      wakeLockRef.current = await navigator.wakeLock.request("screen");
      wakeLockRef.current.addEventListener("release", () => {
        wakeLockRef.current = null;
      });
    } catch {
      // Browser may deny wake lock (battery, permissions).
    }
  }

  async function releaseWakeLock() {
    try {
      await wakeLockRef.current?.release();
    } catch {
      // ignore
    } finally {
      wakeLockRef.current = null;
    }
  }

  useEffect(() => {
    const onVisibility = () => {
      const el = videoRef.current;
      if (document.visibilityState === "visible" && el && !el.paused && !el.ended) {
        void requestWakeLock();
      }
    };
    document.addEventListener("visibilitychange", onVisibility);
    return () => {
      document.removeEventListener("visibilitychange", onVisibility);
      void releaseWakeLock();
    };
  }, []);

  const comments = useQuery({
    queryKey: [queryKey, "comments", active?.id],
    queryFn: async () => (await api.get(`${apiPath}/${active!.id}/comments`)).data.data as TipComment[],
    enabled: open && Boolean(active?.id),
    retry: false,
  });

  const post = useMutation({
    mutationFn: async () => api.post(`${apiPath}/${active!.id}/comments`, { body: draft.trim() }),
    onSuccess: async () => {
      setDraft("");
      await qc.invalidateQueries({ queryKey: [queryKey, "comments", active?.id] });
    },
  });

  if (!active) return null;

  return (
    <article className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 px-4 py-3">
        <div className="flex items-center gap-2">
          <PlayCircle className="text-teal-700" size={18} />
          <h2 className="font-semibold text-slate-900">{lesson.title}</h2>
        </div>
        <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500">
          <span>{t("tips.playIn")}</span>
          {available.map((code) => (
            <button
              key={code}
              type="button"
              onClick={() => setLang(code)}
              className={`rounded-full px-2.5 py-1 font-medium ${
                lang === code ? "bg-teal-700 text-white" : "bg-slate-100 text-slate-700 hover:bg-slate-200"
              }`}
            >
              {code === "EN" ? t("tips.langEn") : code === "HI" ? t("tips.langHi") : t("tips.langBn")}
            </button>
          ))}
          <span>{formatBytes(active.sizeBytes)}</span>
        </div>
      </div>
      <video
        ref={videoRef}
        key={active.id}
        className="aspect-video w-full bg-black"
        controls
        playsInline
        controlsList="nodownload"
        onContextMenu={(e) => e.preventDefault()}
        onPlay={() => void requestWakeLock()}
        onPause={() => void releaseWakeLock()}
        onEnded={() => void releaseWakeLock()}
        src={active.publicUrl}
      >
        {t("tips.unsupported")}
      </video>
      <div className="border-t border-slate-100 px-4 py-3">
        <button
          type="button"
          className="inline-flex items-center gap-2 text-sm font-medium text-teal-700 hover:underline"
          onClick={() => setOpen((v) => !v)}
        >
          <MessageCircle size={16} />
          {open ? t("tips.hideComments") : t("tips.showComments")}
        </button>
        {open && (
          <div className="mt-3 space-y-3">
            {comments.isLoading && <p className="text-xs text-slate-500">{t("tips.loadingComments")}</p>}
            {!comments.isLoading && (comments.data || []).length === 0 && (
              <p className="text-xs text-slate-500">{t("tips.noComments")}</p>
            )}
            <ul className="space-y-2">
              {(comments.data || []).map((c) => (
                <li key={c.id} className="rounded-xl bg-slate-50 px-3 py-2 text-sm text-slate-700">
                  <p className="text-xs font-semibold text-slate-500">
                    {c.userName}
                    {c.staffReply ? " · Staff" : ""}
                  </p>
                  <p className="mt-1 whitespace-pre-wrap">{c.body}</p>
                </li>
              ))}
            </ul>
            <form
              className="flex gap-2"
              onSubmit={(e) => {
                e.preventDefault();
                if (draft.trim()) post.mutate();
              }}
            >
              <input
                value={draft}
                onChange={(e) => setDraft(e.target.value)}
                placeholder={t("tips.commentPlaceholder")}
                className="flex-1 rounded-xl border border-slate-200 px-3 py-2 text-sm"
              />
              <button
                type="submit"
                disabled={post.isPending || !draft.trim()}
                className="inline-flex items-center gap-1 rounded-xl bg-teal-700 px-3 py-2 text-sm font-semibold text-white disabled:opacity-60"
              >
                <Send size={14} />
                {t("tips.postComment")}
              </button>
            </form>
          </div>
        )}
      </div>
    </article>
  );
}
