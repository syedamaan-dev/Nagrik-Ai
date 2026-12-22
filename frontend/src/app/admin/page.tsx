"use client";

import { useCallback, useEffect, useState } from "react";
import {
  Database,
  FileCheck2,
  Lock,
  Plus,
  RefreshCw,
  ShieldCheck,
} from "lucide-react";
import { nagrikApi } from "@/lib/api";
import type {
  AuditEvent,
  ServicePack,
  ServiceReadinessCase,
  SessionRecord,
} from "@/lib/types";
import { useLanguage } from "@/lib/i18n";

export default function AdminConsolePage() {
  const { t } = useLanguage();
  const [adminKey, setAdminKey] = useState("");
  const [packs, setPacks] = useState<ServicePack[]>([]);
  const [sessions, setSessions] = useState<SessionRecord[]>([]);
  const [cases, setCases] = useState<ServiceReadinessCase[]>([]);
  const [audits, setAudits] = useState<AuditEvent[]>([]);
  const [loading, setLoading] = useState(false);
  const [hasLoadedData, setHasLoadedData] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [tab, setTab] = useState<"packs" | "sessions" | "cases" | "audit">(
    "packs"
  );

  const [newPackKey, setNewPackKey] = useState("");
  const [newPackName, setNewPackName] = useState("");
  const [newPackSynthetic, setNewPackSynthetic] = useState(true);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [p, s, c, a] = await Promise.all([
        nagrikApi.admin.listPacks(adminKey || undefined),
        nagrikApi.admin.listSessions(adminKey || undefined),
        nagrikApi.admin.listCases(adminKey || undefined),
        nagrikApi.admin.listAuditEvents(adminKey || undefined),
      ]);
      setPacks(p);
      setSessions(s);
      setCases(c);
      setAudits(a);
      setHasLoadedData(true);
    } catch (e) {
      setError(
        `Admin access failed (${(e as Error).message}). Ensure the backend is running and NAGRIK_ADMIN_API_KEY / dev-admin access is configured.`
      );
    } finally {
      setLoading(false);
    }
  }, [adminKey]);

  useEffect(() => {
    void loadAll();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleCreatePack = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newPackKey.trim() || !newPackName.trim()) return;
    setError(null);
    try {
      await nagrikApi.admin.createPack(
        {
          packKey: newPackKey.trim(),
          version: 1,
          name: newPackName.trim(),
          description: "Created via NAGRIK Admin Console",
          serviceCategory: "CITIZEN_SERVICE",
          synthetic: newPackSynthetic,
          approvalStatus: newPackSynthetic ? "SYNTHETIC_DEMO" : "DRAFT",
          sourceAuthority: newPackSynthetic
            ? "Synthetic Fixture"
            : "Pending EY Approval",
        },
        adminKey || undefined
      );
      setNewPackKey("");
      setNewPackName("");
      await loadAll();
    } catch (err) {
      setError((err as Error).message);
    }
  };

  return (
    <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6">
      <div className="mb-5 flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="flex items-center gap-2.5">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-nagrik-navy text-white">
            <Lock className="h-5 w-5" />
          </div>
          <div>
            <h1 className="text-lg font-bold text-nagrik-navy">
              {t("Administrative Console")}
            </h1>
            <p className="text-xs text-slate-500">
              Restricted to ROLE_ADMIN · Service packs, sessions, cases &amp;
              immutable audit log
            </p>
          </div>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <input
            type="password"
            value={adminKey}
            onChange={(e) => setAdminKey(e.target.value)}
            placeholder="X-Admin-Key (optional in dev)"
            className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
          />
          <button
            onClick={() => void loadAll()}
            disabled={loading}
            className="inline-flex items-center gap-1.5 rounded-lg bg-nagrik-navy px-3.5 py-1.5 text-sm font-semibold text-white hover:bg-nagrik-blue disabled:opacity-50"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            {t("Refresh")}
          </button>
        </div>
      </div>

      {error && (
        <div className="mb-4 rounded-xl border border-rose-200 bg-rose-50 p-3.5 text-sm text-rose-900">
          {error}
        </div>
      )}

      <div className="mb-4 grid gap-3 sm:grid-cols-4">
        {[
          { label: t("Service Packs"), value: packs.length, icon: Database },
          { label: t("Sessions"), value: sessions.length, icon: ShieldCheck },
          { label: t("Case Files"), value: cases.length, icon: FileCheck2 },
          { label: t("Audit Events"), value: audits.length, icon: Lock },
        ].map((card) => (
          <div
            key={card.label}
            className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm"
          >
            <div className="flex items-center justify-between text-xs text-slate-500">
              <span>{card.label}</span>
              <card.icon className="h-4 w-4 text-nagrik-blue" />
            </div>
            <div className="mt-1 text-2xl font-bold text-nagrik-navy">
              {hasLoadedData ? card.value : loading ? "…" : "—"}
            </div>
          </div>
        ))}
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white shadow-sm">
        <div className="flex gap-1 border-b border-slate-200 p-2">
          {(["packs", "sessions", "cases", "audit"] as const).map((id) => (
            <button
              key={id}
              onClick={() => setTab(id)}
              className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold uppercase tracking-wide transition ${
                tab === id
                  ? "bg-nagrik-navy text-white"
                  : "text-slate-600 hover:bg-slate-100"
              }`}
            >
              {id}
            </button>
          ))}
        </div>

        <div className="p-4">
          {tab === "packs" && (
            <div className="space-y-4">
              <form
                onSubmit={(e) => void handleCreatePack(e)}
                className="flex flex-wrap items-center gap-2 rounded-xl border border-slate-200 bg-slate-50 p-3"
              >
                <input
                  value={newPackKey}
                  onChange={(e) => setNewPackKey(e.target.value)}
                  placeholder="pack-key (e.g. ey-approved-v1)"
                  className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs"
                />
                <input
                  value={newPackName}
                  onChange={(e) => setNewPackName(e.target.value)}
                  placeholder="Service pack name"
                  className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs"
                />
                <label className="flex items-center gap-1.5 text-xs text-slate-700">
                  <input
                    type="checkbox"
                    checked={newPackSynthetic}
                    onChange={(e) => setNewPackSynthetic(e.target.checked)}
                  />
                  Synthetic
                </label>
                <button
                  type="submit"
                  className="inline-flex items-center gap-1 rounded-lg bg-nagrik-blue px-3 py-1.5 text-xs font-semibold text-white hover:bg-nagrik-navy"
                >
                  <Plus className="h-3.5 w-3.5" />
                  Create Pack
                </button>
              </form>

              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="bg-slate-50 text-[10px] uppercase text-slate-500">
                    <tr>
                      <th className="px-3 py-2">Key</th>
                      <th className="px-3 py-2">Name</th>
                      <th className="px-3 py-2">Ver</th>
                      <th className="px-3 py-2">Origin</th>
                      <th className="px-3 py-2">Publication Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {packs.map((p) => (
                      <tr key={p.id}>
                        <td className="px-3 py-2 font-mono">{p.packKey}</td>
                        <td className="px-3 py-2 font-medium text-slate-900">
                          {p.name}
                        </td>
                        <td className="px-3 py-2">v{p.version}</td>
                        <td className="px-3 py-2">
                          <span
                            className={`rounded px-2 py-0.5 text-[10px] font-bold ${
                              p.synthetic
                                ? "bg-amber-100 text-amber-800"
                                : "bg-blue-100 text-nagrik-navy"
                            }`}
                          >
                            {p.synthetic ? "DEVELOPMENT ONLY" : "SOURCE-GROUNDED"}
                          </span>
                        </td>
                        <td className="px-3 py-2">
                          <span
                            className={`rounded px-2 py-0.5 text-[10px] font-bold ${
                              p.synthetic
                                ? "bg-amber-50 text-amber-900 border border-amber-200"
                                : "bg-emerald-100 text-emerald-800"
                            }`}
                          >
                            {p.publicationStatus || "DRAFT"}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {tab === "sessions" && (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 text-[10px] uppercase text-slate-500">
                  <tr>
                    <th className="px-3 py-2">Session ID</th>
                    <th className="px-3 py-2">Lang</th>
                    <th className="px-3 py-2">Status</th>
                    <th className="px-3 py-2">Pathway</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {sessions.map((s) => (
                    <tr key={s.id}>
                      <td className="px-3 py-2 font-mono">{s.id.slice(0, 12)}</td>
                      <td className="px-3 py-2">{s.preferredLanguage}</td>
                      <td className="px-3 py-2 font-semibold">{s.status}</td>
                      <td className="px-3 py-2 font-mono text-[11px]">
                        {s.currentPathway || "—"}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {tab === "cases" && (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 text-[10px] uppercase text-slate-500">
                  <tr>
                    <th className="px-3 py-2">Reference</th>
                    <th className="px-3 py-2">Status</th>
                    <th className="px-3 py-2">Pathway</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {cases.map((c) => (
                    <tr key={c.id}>
                      <td className="px-3 py-2 font-mono font-bold">
                        {c.caseReference}
                      </td>
                      <td className="px-3 py-2">{c.readinessStatus}</td>
                      <td className="px-3 py-2 font-mono text-[11px]">
                        {c.pathway || "—"}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {tab === "audit" && (
            <div className="max-h-96 space-y-2 overflow-y-auto">
              {audits.map((a) => (
                <div
                  key={a.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-slate-200 px-3 py-2 text-xs"
                >
                  <div>
                    <span className="font-bold text-nagrik-navy">
                      {a.eventCategory}.{a.eventAction}
                    </span>{" "}
                    <span className="text-slate-500">
                      ({a.resourceType}: {a.resourceId})
                    </span>
                  </div>
                  <span className="font-mono text-[10px] text-slate-500">
                    {a.actorRole} · {a.createdAt}
                  </span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
