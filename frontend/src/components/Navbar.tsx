"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { House, Mic, Settings, ShieldCheck } from "lucide-react";
import { SUPPORTED_LANGUAGES, useLanguage } from "@/lib/i18n";

export function Navbar() {
  const pathname = usePathname();
  const { language, setLanguage, t } = useLanguage();

  const linkClass = (href: string) =>
    `inline-flex items-center gap-1.5 rounded-lg px-2.5 py-2 text-xs font-semibold transition sm:px-3 sm:text-sm ${
      pathname === href
        ? "bg-nagrik-navy text-white shadow-sm"
        : "text-slate-700 hover:bg-slate-200/70"
    }`;

  return (
    <header className="sticky top-0 z-40 border-b border-slate-200 bg-white/95 backdrop-blur">
      <div className="mx-auto flex max-w-7xl items-center justify-between px-4 py-3 sm:px-6">
        <Link href="/" className="flex min-w-0 items-center gap-2.5">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-nagrik-navy text-white shadow-sm">
            <ShieldCheck className="h-5 w-5" />
          </div>
          <div className="min-w-0">
            <div className="text-base font-bold tracking-tight text-nagrik-navy">
              NAGRIK
            </div>
            <div className="hidden text-[11px] font-medium text-slate-500 sm:block">
              {t("Decision-Safe Voice Journey Engine")}
            </div>
          </div>
        </Link>

        <nav aria-label="Main navigation" className="flex items-center gap-1">
          <Link
            href="/"
            className={linkClass("/")}
            aria-label={t("Home")}
            aria-current={pathname === "/" ? "page" : undefined}
          >
            <House className="h-4 w-4" />
            <span className="hidden sm:inline">{t("Home")}</span>
          </Link>
          <Link
            href="/journey"
            className={linkClass("/journey")}
            aria-label={t("Citizen Journey")}
            aria-current={pathname === "/journey" ? "page" : undefined}
          >
            <Mic className="h-4 w-4" />
            <span className="hidden sm:inline">{t("Citizen Journey")}</span>
          </Link>
          <Link
            href="/admin"
            className={linkClass("/admin")}
            aria-label={t("Admin")}
            aria-current={pathname === "/admin" ? "page" : undefined}
          >
            <Settings className="h-4 w-4" />
            <span className="hidden sm:inline">{t("Admin")}</span>
          </Link>
          <label className="sr-only" htmlFor="site-language">
            Language
          </label>
          <select
            id="site-language"
            aria-label="Language"
            value={language}
            onChange={(event) =>
              setLanguage(event.target.value as (typeof SUPPORTED_LANGUAGES)[number]["code"])
            }
            className="ml-1 max-w-28 rounded-lg border border-slate-300 bg-white px-2 py-2 text-xs font-medium text-slate-700"
          >
            {SUPPORTED_LANGUAGES.map((item) => (
              <option key={item.code} value={item.code}>
                {item.label}
              </option>
            ))}
          </select>
        </nav>
      </div>
    </header>
  );
}
