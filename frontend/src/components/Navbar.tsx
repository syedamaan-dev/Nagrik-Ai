"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { ShieldCheck, Mic, Settings } from "lucide-react";

export function Navbar() {
  const pathname = usePathname();

  const linkClass = (href: string) =>
    `inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium transition ${
      pathname === href
        ? "bg-nagrik-navy text-white"
        : "text-slate-700 hover:bg-slate-200/70"
    }`;

  return (
    <header className="sticky top-0 z-40 border-b border-slate-200 bg-white/95 backdrop-blur">
      <div className="mx-auto flex max-w-7xl items-center justify-between px-4 py-3 sm:px-6">
        <Link href="/" className="flex items-center gap-2.5">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-nagrik-navy text-white shadow-sm">
            <ShieldCheck className="h-5 w-5" />
          </div>
          <div>
            <div className="text-base font-bold tracking-tight text-nagrik-navy">
              NAGRIK
            </div>
            <div className="text-[11px] font-medium text-slate-500">
              Decision-Safe Voice Journey Engine
            </div>
          </div>
        </Link>

        <nav className="flex items-center gap-1.5">
          <Link href="/" className={linkClass("/")}>
            Home
          </Link>
          <Link href="/journey" className={linkClass("/journey")}>
            <Mic className="h-4 w-4" />
            Citizen Journey
          </Link>
          <Link href="/admin" className={linkClass("/admin")}>
            <Settings className="h-4 w-4" />
            Admin
          </Link>
        </nav>
      </div>
    </header>
  );
}
