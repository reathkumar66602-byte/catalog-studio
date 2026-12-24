import { Link } from "react-router-dom";
import { seoPageForPath } from "./pages";

export function PublicToolGuide({ path }: { path: string }) {
  const page = seoPageForPath(path);
  if (!page.howTo?.length && !page.faqs?.length) return null;

  return (
    <section className="mx-auto mt-8 max-w-3xl space-y-6 px-1 pb-6">
      {page.howTo?.length ? (
        <div className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
          <h2 className="text-lg font-semibold text-slate-900">How it works</h2>
          <ol className="mt-3 list-decimal space-y-2 pl-5 text-sm leading-relaxed text-slate-600">
            {page.howTo.map((step) => (
              <li key={step}>{step}</li>
            ))}
          </ol>
        </div>
      ) : null}
      {page.faqs?.length ? (
        <div className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
          <h2 className="text-lg font-semibold text-slate-900">Questions sellers ask</h2>
          <dl className="mt-4 space-y-4">
            {page.faqs.map((item) => (
              <div key={item.question}>
                <dt className="text-sm font-semibold text-slate-800">{item.question}</dt>
                <dd className="mt-1 text-sm leading-relaxed text-slate-600">{item.answer}</dd>
              </div>
            ))}
          </dl>
        </div>
      ) : null}
      <p className="text-center text-sm text-slate-600">
        Need OMS, AI shoot, or wholesale?{" "}
        <Link to="/register" className="font-semibold text-teal-800 hover:underline">
          Create a free Catalog Studio account
        </Link>
        .
      </p>
    </section>
  );
}
