"use client";

import Link from "next/link";
import {
  ArrowRight,
  CheckCircle2,
  FileCheck2,
  GitBranch,
  HelpCircle,
  LockKeyhole,
  Mic,
  ShieldAlert,
  ShieldCheck,
} from "lucide-react";
import { useLanguage } from "@/lib/i18n";

const mechanisms = [
  {
    icon: FileCheck2,
    title: "Ground the journey",
    desc: "Use the active service pack and retain references so citizens can see what is known and what still needs verification.",
  },
  {
    icon: GitBranch,
    title: "Test the impact",
    desc: "The deterministic Journey-Impact Gate compares plausible outcomes when a critical fact is uncertain.",
  },
  {
    icon: HelpCircle,
    title: "Ask only what matters",
    desc: "Clarify the smallest missing detail that could change the pathway, checklist, or next permitted action.",
  },
  {
    icon: LockKeyhole,
    title: "Contain safely",
    desc: "Hold dependent steps when evidence is missing while keeping independent preparation available.",
  },
];

export default function HomePage() {
  const { t } = useLanguage();
  return (
    <div className="overflow-hidden bg-slate-50">
      <section className="mx-auto max-w-7xl px-4 pb-14 pt-8 sm:px-6 lg:pb-20 lg:pt-12">
        <div className="relative overflow-hidden rounded-[2rem] bg-nagrik-navy px-6 py-12 text-white shadow-xl sm:px-10 lg:px-14 lg:py-16">
          <div className="pointer-events-none absolute -right-20 -top-28 h-80 w-80 rounded-full border border-white/10" />
          <div className="pointer-events-none absolute -right-8 -top-16 h-56 w-56 rounded-full border border-white/10" />
          <div className="relative grid items-center gap-12 lg:grid-cols-[1.15fr_0.85fr]">
            <div>
              <div className="mb-6 inline-flex items-center gap-2 rounded-full border border-white/15 bg-white/10 px-3.5 py-1.5 text-xs font-semibold text-blue-100">
                <ShieldCheck className="h-4 w-4" />
                EY Techathon 7.0 · Challenge I · TEAM TEKMAAN
              </div>
              <h1 className="max-w-3xl text-4xl font-extrabold leading-tight tracking-tight sm:text-5xl lg:text-6xl">
                {t("Understand the request.")}
                <span className="mt-1 block text-blue-200">
                  {t("Check what it changes.")}
                </span>
              </h1>
              <p className="mt-6 max-w-2xl text-base leading-relaxed text-blue-100 sm:text-lg">
                {t("NAGRIK is a voice-first service-preparation assistant. Its deterministic Journey-Impact Gate checks whether uncertain details could change a journey—and pauses for clarification or human review when they could.")}
              </p>
              <div className="mt-8 flex flex-wrap gap-3">
                <Link
                  href="/journey"
                  className="inline-flex items-center gap-2 rounded-xl bg-white px-5 py-3 text-sm font-bold text-nagrik-navy shadow-lg transition hover:bg-blue-50 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white"
                >
                  <Mic className="h-4 w-4" />
                  {t("Start a citizen journey")}
                  <ArrowRight className="h-4 w-4" />
                </Link>
                <Link
                  href="/admin"
                  className="inline-flex items-center gap-2 rounded-xl border border-white/25 bg-white/5 px-5 py-3 text-sm font-semibold text-white transition hover:bg-white/10 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white"
                >
                  {t("Open admin console")}
                </Link>
              </div>
              <div className="mt-7 flex flex-wrap gap-x-5 gap-y-2 text-xs font-medium text-blue-100">
                <span className="inline-flex items-center gap-1.5">
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  {t("Citizen confirms their facts")}
                </span>
                <span className="inline-flex items-center gap-1.5">
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  {t("No application is submitted")}
                </span>
              </div>
            </div>

            <div className="mx-auto w-full max-w-md">
              <div className="rounded-2xl border border-white/15 bg-white/10 p-4 shadow-2xl backdrop-blur sm:p-5">
                <div className="flex items-center justify-between border-b border-white/10 pb-4">
                  <div>
                    <div className="text-[10px] font-bold uppercase tracking-[0.18em] text-blue-200">
                      {t("How NAGRIK reasons")}
                    </div>
                    <div className="mt-1 text-sm font-semibold text-white">
                      {t("A safety-first journey")}
                    </div>
                  </div>
                  <div className="rounded-xl bg-blue-300/15 p-2.5 text-blue-100">
                    <GitBranch className="h-5 w-5" />
                  </div>
                </div>
                <ol className="space-y-3 pt-4">
                  {[
                    {
                      step: "01",
                      title: "Listen and extract",
                      description: "Keep new details as unconfirmed candidates.",
                      color: "text-sky-200",
                    },
                    {
                      step: "02",
                      title: "Compare possible outcomes",
                      description: "Use the same service pack and deterministic rules.",
                      color: "text-violet-200",
                    },
                    {
                      step: "03",
                      title: "Clarify or contain",
                      description: "Do not guess when the difference matters.",
                      color: "text-emerald-200",
                    },
                  ].map((item) => (
                    <li
                      key={item.step}
                      className="flex gap-3 rounded-xl border border-white/10 bg-slate-950/15 p-3.5"
                    >
                      <span className={`pt-0.5 font-mono text-xs font-bold ${item.color}`}>
                        {item.step}
                      </span>
                      <div>
                        <div className="text-sm font-semibold text-white">
                          {t(item.title)}
                        </div>
                        <p className="mt-0.5 text-xs leading-relaxed text-blue-100/80">
                          {t(item.description)}
                        </p>
                      </div>
                    </li>
                  ))}
                </ol>
                <div className="mt-4 flex items-start gap-2 rounded-xl border border-amber-200/20 bg-amber-200/10 p-3 text-xs leading-relaxed text-amber-100">
                  <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0" />
                  {t("If official rules are missing or unverified, NAGRIK refers rather than deciding eligibility.")}
                </div>
              </div>
            </div>
          </div>
        </div>

        <div className="py-14 sm:py-16">
          <div className="mx-auto mb-8 max-w-2xl text-center">
            <p className="text-xs font-bold uppercase tracking-[0.18em] text-nagrik-blue">
              {t("Decision-safe by design")}
            </p>
            <h2 className="mt-2 text-2xl font-extrabold tracking-tight text-nagrik-navy sm:text-3xl">
              {t("Helpful preparation, without unsafe assumptions")}
            </h2>
          </div>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {mechanisms.map((mechanism, index) => (
              <article
                key={mechanism.title}
                className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:-translate-y-0.5 hover:border-blue-200 hover:shadow-md"
              >
                <div className="mb-4 flex items-center justify-between">
                  <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-50 text-nagrik-blue">
                    <mechanism.icon className="h-5 w-5" />
                  </div>
                  <span className="font-mono text-xs font-bold text-slate-300">
                    0{index + 1}
                  </span>
                </div>
                <h3 className="text-sm font-bold text-nagrik-navy">
                  {t(mechanism.title)}
                </h3>
                <p className="mt-2 text-sm leading-relaxed text-slate-600">
                  {t(mechanism.desc)}
                </p>
              </article>
            ))}
          </div>
        </div>

        <aside className="rounded-2xl border border-amber-200 bg-amber-50 p-4 sm:p-5">
          <div className="flex items-start gap-3">
            <ShieldAlert className="mt-0.5 h-5 w-5 shrink-0 text-amber-700" />
            <div>
              <h2 className="text-sm font-bold text-amber-950">
                {t("Service-readiness support, not an official decision")}
              </h2>
              <p className="mt-1 text-sm leading-relaxed text-amber-900">
                {t("NAGRIK does not determine eligibility or submit government applications. Source availability can be incomplete; unknown rules remain visible and trigger human review. Synthetic fixtures are labelled as development-only.")}
              </p>
            </div>
          </div>
        </aside>
      </section>

      <footer className="border-t border-slate-200 bg-white">
        <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-2 px-4 py-6 text-xs text-slate-500 sm:flex-row sm:px-6">
          <span>
            <strong className="text-nagrik-navy">NAGRIK</strong> — Decision-Safe
            Voice Journey Engine
          </span>
          <span>TEAM TEKMAAN · EY Techathon 7.0</span>
        </div>
      </footer>
    </div>
  );
}
