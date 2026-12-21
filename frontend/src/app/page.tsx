import Link from "next/link";
import {
  ArrowRight,
  GitBranch,
  HelpCircle,
  Lock,
  MapPin,
  Mic,
  ShieldAlert,
  ShieldCheck,
} from "lucide-react";

const mechanisms = [
  {
    icon: MapPin,
    title: "1. Critical Fact Mapping",
    desc: "Maps every critical fact to explicit types, allowed values, workflow dependencies, and approved source citations.",
  },
  {
    icon: GitBranch,
    title: "2. Counterfactual Outcome Evaluation",
    desc: "Tests alternative interpretations of uncertain facts against the same immutable journey spec to detect real output divergence.",
  },
  {
    icon: HelpCircle,
    title: "3. Outcome-Aware Clarification",
    desc: "Asks only the minimum clarification question needed to separate materially different checklists, pathways, or mock fields.",
  },
  {
    icon: Lock,
    title: "4. Selective Workflow Containment",
    desc: "Holds only workflow steps blocked by unresolved critical facts while independent steps continue safely.",
  },
];

export default function HomePage() {
  return (
    <div className="bg-gradient-to-b from-slate-50 via-white to-slate-50">
      <section className="mx-auto max-w-7xl px-4 pb-16 pt-14 sm:px-6 lg:pt-20">
        <div className="mx-auto max-w-3xl text-center">
          <div className="mb-4 inline-flex items-center gap-2 rounded-full border border-blue-200 bg-blue-50 px-3.5 py-1 text-xs font-semibold text-nagrik-blue">
            <ShieldCheck className="h-3.5 w-3.5" />
            EY Techathon 7.0 · Challenge I · TEAM TEKMAAN
          </div>
          <h1 className="text-4xl font-extrabold tracking-tight text-nagrik-navy sm:text-5xl">
            Don&apos;t just understand the citizen.{" "}
            <span className="text-nagrik-blue">
              Verify the consequences before acting.
            </span>
          </h1>
          <p className="mt-5 text-lg leading-relaxed text-slate-600">
            NAGRIK is a voice-first citizen-service preparation engine powered
            by the deterministic{" "}
            <strong className="text-slate-900">Journey-Impact Gate (JIG)</strong>
            . It turns spoken multilingual requests into verified,
            source-grounded service-readiness journeys — never guessing critical
            facts or making unofficial eligibility claims.
          </p>

          <div className="mt-8 flex flex-wrap items-center justify-center gap-3">
            <Link
              href="/journey"
              className="inline-flex items-center gap-2 rounded-xl bg-nagrik-navy px-6 py-3 text-sm font-semibold text-white shadow-md transition hover:bg-nagrik-blue"
            >
              <Mic className="h-4 w-4" />
              Launch Citizen Journey
              <ArrowRight className="h-4 w-4" />
            </Link>
            <Link
              href="/admin"
              className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-6 py-3 text-sm font-semibold text-slate-800 transition hover:bg-slate-100"
            >
              Open Admin Console
            </Link>
          </div>
        </div>

        <div className="mt-14 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {mechanisms.map((m) => (
            <div
              key={m.title}
              className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:border-blue-200 hover:shadow-md"
            >
              <div className="mb-3 flex h-10 w-10 items-center justify-center rounded-xl bg-blue-50 text-nagrik-blue">
                <m.icon className="h-5 w-5" />
              </div>
              <h2 className="text-sm font-bold text-nagrik-navy">{m.title}</h2>
              <p className="mt-2 text-sm leading-relaxed text-slate-600">
                {m.desc}
              </p>
            </div>
          ))}
        </div>

        <div className="mt-10 rounded-2xl border border-amber-200 bg-amber-50/80 p-4 text-sm text-amber-900">
          <div className="flex items-start gap-2.5">
            <ShieldAlert className="mt-0.5 h-5 w-5 shrink-0 text-amber-700" />
            <div>
              <strong>Safety &amp; Fixture Disclosure:</strong> NAGRIK is a
              service-readiness preparation engine, not an official government
              portal. It never submits real government applications or decides
              official eligibility. Synthetic demo fixtures are clearly labelled
              until the EY-approved service information pack is uploaded.
            </div>
          </div>
        </div>
      </section>

      <footer className="border-t border-slate-200 bg-white">
        <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-2 px-4 py-6 text-xs text-slate-500 sm:flex-row sm:px-6">
          <span>
            <strong>NAGRIK</strong> — Decision-Safe Voice Journey Engine
          </span>
          <span>
            TEAM TEKMAAN: Syed Amaan · Md Khaja Fakruddin · Abul Ala Hamza
          </span>
        </div>
      </footer>
    </div>
  );
}
