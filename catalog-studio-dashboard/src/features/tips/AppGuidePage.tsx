import { Link } from "react-router-dom";
import { isStaff } from "../../routes/roles";
import { useAuth } from "../../store/auth";
import { VideoLibraryPage } from "./VideoLibraryPage";

export function AppGuidePage() {
  const { user } = useAuth();
  const staff = isStaff(user?.role);

  return (
    <div className="space-y-6">
      {staff && (
        <div className="mx-auto max-w-5xl px-4 pt-4 md:px-6 md:pt-6">
          <div className="rounded-2xl border border-teal-200 bg-teal-50 px-5 py-4 text-sm text-teal-950">
            <p className="font-semibold">Upload App guide videos</p>
            <p className="mt-1 text-teal-900/80">
              Add MP4 / WebM / MOV walkthroughs for every signed-in user. Prefer one lesson per topic and add
              Hindi/Bengali AI-dubbed versions under the same series.
            </p>
            <Link
              to="/admin/tips"
              className="mt-3 inline-flex rounded-xl bg-teal-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-800"
            >
              Open Video libraries admin
            </Link>
          </div>
        </div>
      )}
      <VideoLibraryPage
        apiPath="/app-guide"
        titleKey="appGuide.title"
        subtitleKey="appGuide.subtitle"
        queryKey="app-guide"
        emptyHintKey="appGuide.emptyHint"
      />
    </div>
  );
}
