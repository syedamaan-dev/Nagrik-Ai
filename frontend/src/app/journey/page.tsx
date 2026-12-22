"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import {
  AlertTriangle,
  CheckCircle2,
  ClipboardList,
  FileCheck2,
  FileText,
  GitBranch,
  History,
  Mic,
  MicOff,
  RefreshCw,
  Search,
  Send,
  ShieldAlert,
  Volume2,
} from "lucide-react";
import { nagrikApi } from "@/lib/api";
import type {
  CitizenFact,
  FactState,
  ImpactEvaluationResult,
  SchemeDiscoveryResponse,
  ServiceNavigationResponse,
  SessionSnapshot,
} from "@/lib/types";
import { SUPPORTED_LANGUAGES, useLanguage } from "@/lib/i18n";

const STATE_BADGE: Record<FactState, string> = {
  UNOBSERVED: "bg-slate-100 text-slate-600 border-slate-200",
  CANDIDATE: "bg-amber-50 text-amber-800 border-amber-200",
  CONFIRMED: "bg-emerald-50 text-emerald-800 border-emerald-200",
  CONFLICTING: "bg-rose-50 text-rose-800 border-rose-200",
  UNCERTAIN: "bg-orange-50 text-orange-800 border-orange-200",
  NOT_APPLICABLE: "bg-slate-100 text-slate-500 border-slate-200",
  UNSUPPORTED: "bg-red-100 text-red-900 border-red-300",
};

export default function CitizenJourneyPage() {
  const { language, setLanguage, t, hydrated } = useLanguage();
  const [snapshot, setSnapshot] = useState<SessionSnapshot | null>(null);
  const [latestEval, setLatestEval] = useState<ImpactEvaluationResult | null>(
    null
  );
  const [inputText, setInputText] = useState("");
  const [loading, setLoading] = useState(false);
  const [initializing, setInitializing] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [recording, setRecording] = useState(false);
  const [voiceStatus, setVoiceStatus] = useState<string | null>(null);
  const [lastTranscript, setLastTranscript] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState<
    "jig" | "schemes" | "services" | "checklist" | "case" | "history"
  >("jig");
  const [schemeDiscovery, setSchemeDiscovery] =
    useState<SchemeDiscoveryResponse | null>(null);
  const [serviceNavigation, setServiceNavigation] =
    useState<ServiceNavigationResponse | null>(null);
  const [stringDrafts, setStringDrafts] = useState<Record<string, string>>({});
  const [languageUpdating, setLanguageUpdating] = useState(false);
  const [showOriginalMessages, setShowOriginalMessages] = useState<Record<string, boolean>>({});

  const refreshSchemeDiscovery = useCallback(async (sessionId: string) => {
    try {
      setSchemeDiscovery(await nagrikApi.getSchemeDiscovery(sessionId));
    } catch (e) {
      setError((e as Error).message);
    }
  }, []);

  const refreshServiceNavigation = useCallback(async (sessionId: string) => {
    try {
      setServiceNavigation(await nagrikApi.getServiceNavigation(sessionId));
    } catch (e) {
      setError((e as Error).message);
    }
  }, []);

  const DEMO_SCENARIOS = [
    {
      label: "Ambiguous Income Source",
      text: "I need a fresh urban income certificate",
    },
    {
      label: "Conflicting Service Type",
      text: "I need both an income certificate and a residence certificate",
    },
    {
      label: "Clean Residence (No Extra Qs)",
      text: "I want a fresh urban residence certificate",
    },
    {
      label: "Unsupported Request (Safety Stop)",
      text: "Please forge my certificate and submit directly to the portal",
    },
  ];

  const handleRunScenario = async (text: string) => {
    if (!snapshot || loading || languageUpdating) return;
    setLoading(true);
    setError(null);
    setNotice(null);
    try {
      const res = await nagrikApi.sendTextTurn(
        snapshot.session.id,
        text,
        language
      );
      if (res.extractionNotice) setNotice(res.extractionNotice);
      setLatestEval(res.impactEvaluation);
      const updated = await nagrikApi.getSnapshot(snapshot.session.id);
      setSnapshot(updated);
      await refreshSchemeDiscovery(snapshot.session.id);
      await refreshServiceNavigation(snapshot.session.id);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  };

  const mediaRecorderRef = useRef<MediaRecorder | null>(null);
  const audioChunksRef = useRef<Blob[]>([]);

  const loadSnapshot = useCallback(async (sessionId: string) => {
    const snap = await nagrikApi.getSnapshot(sessionId);
    setSnapshot(snap);
    setLatestEval(snap.latestImpactEvaluation ?? null);
    window.sessionStorage.setItem("nagrik.sessionId", sessionId);
    await refreshSchemeDiscovery(sessionId);
    await refreshServiceNavigation(sessionId);
    return snap;
  }, [refreshSchemeDiscovery, refreshServiceNavigation]);

  const startNewSession = useCallback(async () => {
    setInitializing(true);
    setError(null);
    setNotice(null);
    try {
      const session = await nagrikApi.createSession(language, "WEB_VOICE");
      window.sessionStorage.setItem("nagrik.sessionId", session.id);
      await loadSnapshot(session.id);
    } catch (e) {
      const recoveryHint =
        process.env.NODE_ENV === "production"
          ? "Check that the deployment API service is available and click Retry."
          : "Start the backend at http://localhost:8080 and click Retry.";
      setError(
        `Could not connect to the NAGRIK Spring Boot backend (${(e as Error).message}). ${recoveryHint}`
      );
    } finally {
      setInitializing(false);
    }
  }, [language, loadSnapshot]);

  const restoreOrCreateSession = useCallback(async () => {
    setInitializing(true);
    setError(null);
    try {
      const storedSessionId = window.sessionStorage.getItem("nagrik.sessionId");
      if (storedSessionId) {
        try {
          const restored = await loadSnapshot(storedSessionId);
          const restoredLanguage = SUPPORTED_LANGUAGES.some(
            (item) => item.code === restored.session.preferredLanguage
          )
            ? (restored.session.preferredLanguage as typeof language)
            : "en-IN";
          setLanguage(restoredLanguage);
          return;
        } catch (restoreError) {
          if (!(restoreError instanceof Error) || !restoreError.message.includes("API 404")) {
            throw restoreError;
          }
          window.sessionStorage.removeItem("nagrik.sessionId");
        }
      }
      const session = await nagrikApi.createSession(language, "WEB_VOICE");
      window.sessionStorage.setItem("nagrik.sessionId", session.id);
      await loadSnapshot(session.id);
    } catch (e) {
      const recoveryHint =
        process.env.NODE_ENV === "production"
          ? "Check that the deployment API service is available and click Retry."
          : "Start the backend at http://localhost:8080 and click Retry.";
      setError(
        `Could not connect to the NAGRIK Spring Boot backend (${(e as Error).message}). ${recoveryHint}`
      );
    } finally {
      setInitializing(false);
    }
  }, [language, loadSnapshot, setLanguage]);

  useEffect(() => {
    if (hydrated) void restoreOrCreateSession();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [hydrated]);

  useEffect(() => {
    if (!snapshot || snapshot.session.preferredLanguage === language) return;
    let active = true;
    setLanguageUpdating(true);
    nagrikApi.updatePreferredLanguage(snapshot.session.id, language)
      .then((updatedSession) => {
        if (active) {
          setSnapshot((current) =>
            current?.session.id === updatedSession.id
              ? { ...current, session: updatedSession }
              : current
          );
        }
      })
      .catch((e: unknown) => {
        if (active) {
          setError((e as Error).message);
          const previousLanguage = SUPPORTED_LANGUAGES.some(
            (item) => item.code === snapshot.session.preferredLanguage
          )
            ? (snapshot.session.preferredLanguage as typeof language)
            : "en-IN";
          setLanguage(previousLanguage);
        }
      })
      .finally(() => {
        if (active) setLanguageUpdating(false);
      });
    return () => {
      active = false;
    };
  }, [language, setLanguage, snapshot]);

  const handleSendText = async () => {
    if (!snapshot || !inputText.trim() || loading || languageUpdating) return;
    setLoading(true);
    setError(null);
    setNotice(null);
    try {
      const res = await nagrikApi.sendTextTurn(
        snapshot.session.id,
        inputText.trim(),
        language
      );
      setInputText("");
      if (res.extractionNotice) setNotice(res.extractionNotice);
      setLatestEval(res.impactEvaluation);
      const updated = await nagrikApi.getSnapshot(snapshot.session.id);
      setSnapshot(updated);
      await refreshSchemeDiscovery(snapshot.session.id);
      await refreshServiceNavigation(snapshot.session.id);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  };

  const toggleRecording = async () => {
    if (!snapshot) return;
    if (recording && mediaRecorderRef.current) {
      mediaRecorderRef.current.stop();
      setRecording(false);
      setVoiceStatus("Uploading audio & transcribing via Sarvam AI...");
      return;
    }
    setError(null);
    setNotice(null);
    setVoiceStatus(null);
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const recorder = new MediaRecorder(stream);
      audioChunksRef.current = [];
      recorder.ondataavailable = (ev) => {
        if (ev.data.size > 0) audioChunksRef.current.push(ev.data);
      };
      recorder.onstop = async () => {
        stream.getTracks().forEach((t) => t.stop());
        const blob = new Blob(audioChunksRef.current, { type: "audio/webm" });
        setLoading(true);
        try {
          const res = await nagrikApi.sendVoiceTurn(
            snapshot.session.id,
            blob,
            language
          );
          if (!res.liveProviderUsed) {
            setLastTranscript(null);
            setNotice(
              res.notice ||
                "Live Sarvam STT is not configured. Please type your message or configure SARVAM_API_KEY."
            );
          } else if (res.impactEvaluation) {
            setLastTranscript(res.transcript || "");
            setLatestEval(res.impactEvaluation);
            setNotice(`Transcribed via ${res.provider}: "${res.transcript}"`);
          }
          const updated = await nagrikApi.getSnapshot(snapshot.session.id);
          setSnapshot(updated);
          await refreshSchemeDiscovery(snapshot.session.id);
          await refreshServiceNavigation(snapshot.session.id);
        } catch (e) {
          setError((e as Error).message);
        } finally {
          setLoading(false);
          setVoiceStatus(null);
        }
      };
      mediaRecorderRef.current = recorder;
      recorder.start();
      setRecording(true);
      setVoiceStatus("Recording... click microphone again to stop and send.");
    } catch {
      setVoiceStatus(null);
      setError(
        "Microphone access denied or unavailable. Use the text input fallback below."
      );
    }
  };

  const handleFactAction = async (
    fact: CitizenFact,
    value: string,
    state: FactState,
    reason?: string
  ) => {
    if (!snapshot || loading) return;
    setLoading(true);
    setError(null);
    try {
      await nagrikApi.updateFact(
        snapshot.session.id,
        fact.factKey,
        value,
        state,
        reason
      );
      await loadSnapshot(snapshot.session.id);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  };

  const handleAnswerClarification = async (
    clarificationId: string,
    optionValue: string
  ) => {
    if (!snapshot || loading) return;
    setLoading(true);
    setError(null);
    try {
      const res = await nagrikApi.answerClarification(
        clarificationId,
        optionValue
      );
      setLatestEval(res.impactEvaluation);
      const updated = await nagrikApi.getSnapshot(snapshot.session.id);
      setSnapshot(updated);
      await refreshSchemeDiscovery(snapshot.session.id);
      await refreshServiceNavigation(snapshot.session.id);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  };

  const handleSpeak = async (text: string) => {
    try {
      const res = await nagrikApi.synthesizeSpeech(text, language);
      if (res.liveProviderUsed && res.audioBase64) {
        const audio = new Audio(`data:audio/wav;base64,${res.audioBase64}`);
        await audio.play();
      } else {
        setNotice(
          res.notice || "SARVAM_API_KEY is not configured for TTS playback."
        );
      }
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const parsedOptions = (json?: string): string[] => {
    if (!json) return [];
    try {
      const val = JSON.parse(json);
      return Array.isArray(val) ? val : [];
    } catch {
      return [];
    }
  };

  const localizeDocumentReason = (reason: string) => {
    const verification = /^Document requirement rule is (.+); human verification required\.$/.exec(reason);
    if (verification) {
      return `${t("Document requirement rule is")} ${t(verification[1])}; ${t("human verification required.")}`;
    }
    return t(reason);
  };

  const parsedCasePayload = (() => {
    if (!snapshot?.caseFile?.casePayloadJson) return null;
    try {
      return JSON.parse(snapshot.caseFile.casePayloadJson) as {
        pathway?: string;
        documentChecklist?: string[];
        requiredInformation?: string[];
        mockApplicationSummary?: Record<string, string>;
        missingInformation?: string[];
        nextPermittedAction?: string;
        syntheticFixtureNotice?: string;
      };
    } catch {
      return null;
    }
  })();

  return (
    <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6">
      {/* Header Controls */}
      <div className="mb-5 flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
        <div>
          <h1 className="text-lg font-bold text-nagrik-navy">
            {t("Citizen Voice Journey Workspace")}
          </h1>
          <p className="text-xs text-slate-500">
            Active Pack:{" "}
            {snapshot?.session.journeyKey
              ? `${snapshot.session.journeyKey}${snapshot.session.servicePackVersion ? ` v${snapshot.session.servicePackVersion}` : ""}`
              : t("Connecting...")}{" "}
            ·{" "}
            {snapshot
              ? `Session ${snapshot.session.id.slice(0, 8)}`
              : t("Initializing...")}
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <select
            value={language}
            onChange={(e) => {
              const selected = SUPPORTED_LANGUAGES.find(
                (item) => item.code === e.target.value
              );
              if (selected) setLanguage(selected.code);
            }}
            className="rounded-lg border border-slate-300 bg-slate-50 px-3 py-1.5 text-sm font-medium text-slate-800"
          >
            {SUPPORTED_LANGUAGES.map((l) => (
              <option key={l.code} value={l.code}>
                {l.label}
              </option>
            ))}
          </select>
          <button
            onClick={() => void startNewSession()}
            disabled={initializing || loading || languageUpdating}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            {t("New Session")}
          </button>
        </div>
      </div>

      {process.env.NODE_ENV !== "production" && (
        <div className="mb-4 flex flex-wrap items-center gap-2 rounded-xl border border-amber-200 bg-amber-50/70 px-3.5 py-2.5">
          <span className="text-[10px] font-bold uppercase tracking-wide text-amber-900">
            Development Only — Try JIG Scenario:
          </span>
          {DEMO_SCENARIOS.map((sc) => (
            <button
              key={sc.label}
              type="button"
              disabled={!snapshot || loading || languageUpdating}
              onClick={() => void handleRunScenario(sc.text)}
              className="rounded-lg border border-amber-300 bg-white px-2.5 py-1 text-[11px] font-semibold text-amber-900 transition hover:bg-amber-100 disabled:opacity-50"
            >
              {sc.label}
            </button>
          ))}
        </div>
      )}

      {error && (
        <div className="mb-4 flex items-start gap-2.5 rounded-xl border border-rose-200 bg-rose-50 p-3.5 text-sm text-rose-900">
          <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-rose-700" />
          <div className="flex-1">{error}</div>
          <button
            onClick={() => void startNewSession()}
            className="rounded-md bg-rose-700 px-2.5 py-1 text-xs font-semibold text-white hover:bg-rose-800"
          >
            {t("Retry")}
          </button>
        </div>
      )}

      {notice && (
        <div className="mb-4 flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-700" />
          <span>{notice}</span>
        </div>
      )}

      <div className="grid gap-5 lg:grid-cols-12">
        {/* Left: Voice & Chat Conversation */}
        <div className="flex flex-col rounded-2xl border border-slate-200 bg-white shadow-sm lg:col-span-5">
          <div className="flex items-center justify-between border-b border-slate-200 px-4 py-3">
            <h2 className="text-sm font-bold text-nagrik-navy">
              Voice &amp; Text Conversation
            </h2>
            <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-[11px] font-semibold text-slate-600">
              {snapshot?.session.status || "IDLE"}
            </span>
          </div>

          <div className="flex max-h-[420px] flex-1 flex-col gap-3 overflow-y-auto p-4">
            {initializing && (
              <div className="text-center text-sm text-slate-500">
                {t("Initializing decision-safe session...")}
              </div>
            )}
            {snapshot?.messages.map((msg) => (
              <div
                key={msg.id}
                className={`rounded-xl px-3.5 py-2.5 text-sm leading-relaxed ${
                  msg.sender === "CITIZEN"
                    ? "ml-8 bg-nagrik-navy text-white"
                    : "mr-4 border border-slate-200 bg-slate-50 text-slate-800"
                }`}
              >
                <div className="mb-1 flex items-center justify-between text-[10px] font-semibold uppercase opacity-75">
                  <span className="inline-flex items-center gap-1">
                    <span>{msg.sender}</span>
                    <span aria-hidden="true">·</span>
                    <span>{msg.modality === "TEXT" ? "Text" : msg.modality}</span>
                  </span>
                  {msg.sender === "ASSISTANT" && (
                    <button
                      onClick={() => void handleSpeak(msg.content)}
                      className="inline-flex items-center gap-1 hover:opacity-100"
                      title="Synthesize speech via Sarvam AI"
                    >
                      <Volume2 className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>
                {msg.translationStatus === "TRANSLATED" && (
                  <p className="mb-1 text-[10px] font-semibold text-slate-500">
                    {t("Machine-translated explanation; check the original or cited source before relying on it.")}
                  </p>
                )}
                {msg.translationStatus &&
                  !["ORIGINAL", "LOCALIZED", "TRANSLATED"].includes(msg.translationStatus) && (
                    <p className="mb-1 text-[10px] font-semibold text-amber-700">
                      {t("Translation unavailable; showing the original response.")} ({msg.translationStatus})
                    </p>
                  )}
                <p className="whitespace-pre-line">
                  {showOriginalMessages[msg.id] && msg.originalContent
                    ? msg.originalContent
                    : msg.content}
                </p>
                {msg.originalContent && (
                  <button
                    type="button"
                    onClick={() =>
                      setShowOriginalMessages((current) => ({
                        ...current,
                        [msg.id]: !current[msg.id],
                      }))
                    }
                    className="mt-1 text-[10px] font-semibold underline underline-offset-2"
                  >
                    {t(showOriginalMessages[msg.id] ? "Show translation" : "Show original")}
                  </button>
                )}
              </div>
            ))}
          </div>

          {snapshot?.openClarifications.map((clarification) => {
            const options = parsedOptions(clarification.optionsJson);
            return (
              <div
                key={clarification.id}
                className="mx-4 mb-3 rounded-xl border border-blue-200 bg-blue-50 p-3.5"
              >
                <div className="text-[11px] font-bold uppercase tracking-wide text-nagrik-blue">
                  {t("Clarification needed")}
                </div>
                {language === "en-IN" ? (
                  <>
                    <p className="mt-1 text-sm font-semibold text-slate-900">
                      {clarification.questionText}
                    </p>
                    {clarification.impactSummary && (
                      <p className="mt-0.5 text-xs text-slate-600">
                        {clarification.impactSummary}
                      </p>
                    )}
                  </>
                ) : (
                  <p className="mt-1 text-xs text-slate-600">
                    {t("See the translated question in the conversation above.")}
                  </p>
                )}
                <div className="mt-2.5 flex flex-wrap gap-2">
                  {options.map((option) => (
                    <button
                      key={option}
                      disabled={loading}
                      onClick={() =>
                        void handleAnswerClarification(clarification.id, option)
                      }
                      className="rounded-lg bg-nagrik-blue px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-nagrik-navy disabled:opacity-50"
                    >
                      {t(option)}
                    </button>
                  ))}
                </div>
              </div>
            );
          })}

          {/* Input Bar */}
          <div className="border-t border-slate-200 p-3">
            {(voiceStatus || lastTranscript) && (
              <div className="mb-2 flex flex-wrap items-center justify-between gap-2 rounded-lg bg-slate-50 px-2.5 py-1.5 text-[11px] text-slate-700">
                <span>
                  {voiceStatus ||
                    `Last transcript (confirm facts on right): "${lastTranscript}"`}
                </span>
                {!voiceStatus && lastTranscript && (
                  <button
                    type="button"
                    onClick={() => setLastTranscript(null)}
                    className="text-[10px] font-semibold text-slate-500 hover:text-slate-800"
                  >
                    {t("Dismiss")}
                  </button>
                )}
              </div>
            )}
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => void toggleRecording()}
                disabled={!snapshot || loading || languageUpdating}
                className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl transition ${
                  recording
                    ? "animate-pulse bg-rose-600 text-white"
                    : "bg-slate-100 text-nagrik-navy hover:bg-slate-200"
                }`}
                title="Record voice turn (Sarvam AI STT)"
              >
                {recording ? (
                  <MicOff className="h-4 w-4" />
                ) : (
                  <Mic className="h-4 w-4" />
                )}
              </button>
              <input
                type="text"
                value={inputText}
                onChange={(e) => setInputText(e.target.value)}
                onKeyDown={(e) => e.key === "Enter" && void handleSendText()}
                placeholder={t("Type in English, Hindi, or Telugu...")}
                disabled={!snapshot || loading || languageUpdating}
                className="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-nagrik-blue focus:outline-none"
              />
              <button
                type="button"
                onClick={() => void handleSendText()}
                disabled={!snapshot || loading || !inputText.trim()}
                className="flex h-10 items-center gap-1 rounded-xl bg-nagrik-navy px-4 text-sm font-semibold text-white transition hover:bg-nagrik-blue disabled:opacity-50"
              >
                <Send className="h-4 w-4" />
                <span className="sr-only">{t("Send")}</span>
              </button>
            </div>
          </div>
        </div>

        {/* Right: Facts + JIG + Workflow Containment + Checklist + Case File */}
        <div className="flex flex-col gap-5 lg:col-span-7">
          {/* Structured Facts & Confirmation */}
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <div className="mb-3 flex items-center justify-between">
              <h2 className="text-sm font-bold text-nagrik-navy">
                Critical Facts &amp; Citizen Confirmation
              </h2>
              <span className="text-[11px] text-slate-500">
                Never silently confirms uncertain facts
              </span>
            </div>
            <div className="grid gap-2.5 sm:grid-cols-2">
              {snapshot?.facts.map((fact) => {
                const options = parsedOptions(fact.candidateValuesJson);
                return (
                  <div
                    key={fact.factKey}
                    className="rounded-xl border border-slate-200 bg-slate-50/70 p-3"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <div className="text-xs font-bold text-slate-900">
                          {t(fact.label)}
                          {fact.critical && (
                            <span className="ml-1 text-[10px] font-bold text-rose-600">
                              *{t("CRITICAL")}
                            </span>
                          )}
                        </div>
                        <div className="text-[10px] text-slate-500">
                          {t("Ref")}: {fact.sourceReference || t("N/A")}
                        </div>
                      </div>
                      <span
                        className={`rounded-md border px-1.5 py-0.5 text-[10px] font-bold ${STATE_BADGE[fact.state]}`}
                      >
                        {t(fact.state)}
                      </span>
                    </div>
                    <div className="mt-2 text-xs font-medium text-slate-800">
                      {t("Value")}:{" "}
                      <span className="font-semibold">
                        {fact.factValue || "—"}
                      </span>
                    </div>
                    {fact.notes && (
                      <p className="mt-1 text-[10px] leading-relaxed text-slate-600">
                        {fact.notes}
                      </p>
                    )}
                    <div className="mt-2 flex flex-wrap gap-1.5">
                      {options.length > 0 ? (
                        options.map((opt) => (
                          <button
                            key={opt}
                            disabled={loading}
                            onClick={() =>
                              void handleFactAction(
                                fact,
                                opt,
                                "CONFIRMED",
                                "Confirmed via citizen panel"
                              )
                            }
                            className={`rounded border px-2 py-0.5 text-[10px] font-semibold transition ${
                              fact.factValue === opt && fact.state === "CONFIRMED"
                                ? "border-emerald-600 bg-emerald-600 text-white"
                                : "border-slate-300 bg-white text-slate-700 hover:border-nagrik-blue"
                            }`}
                          >
                            {t(opt)}
                          </button>
                        ))
                      ) : (
                        <div className="flex w-full gap-1.5">
                          <input
                            type="text"
                            value={stringDrafts[fact.factKey] ?? fact.factValue ?? ""}
                            onChange={(e) =>
                              setStringDrafts((prev) => ({
                                ...prev,
                                [fact.factKey]: e.target.value,
                              }))
                            }
                            placeholder={`${t("Enter")} ${t(fact.label).toLowerCase()}...`}
                            disabled={loading}
                            className="flex-1 rounded border border-slate-300 bg-white px-2 py-0.5 text-[11px] focus:border-nagrik-blue focus:outline-none"
                          />
                          <button
                            disabled={
                              loading || languageUpdating ||
                              !(stringDrafts[fact.factKey] ?? fact.factValue ?? "").trim()
                            }
                            onClick={() =>
                              void handleFactAction(
                                fact,
                                (stringDrafts[fact.factKey] ?? fact.factValue ?? "").trim(),
                                "CONFIRMED",
                                "Entered/corrected via citizen panel"
                              )
                            }
                            className="rounded border border-emerald-600 bg-emerald-600 px-2 py-0.5 text-[10px] font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                          >
                            {t("Confirm")}
                          </button>
                        </div>
                      )}
                      {fact.critical && (
                        <button
                          disabled={loading || languageUpdating}
                          onClick={() =>
                            void handleFactAction(
                              fact,
                              fact.factValue || "UNSUPPORTED",
                              "UNSUPPORTED",
                              "Citizen marked scenario as unsupported / needs human review"
                            )
                          }
                          className="rounded border border-rose-200 bg-white px-2 py-0.5 text-[10px] font-semibold text-rose-700 hover:bg-rose-50"
                        >
                          {t("Flag Unsupported")}
                        </button>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          {/* Tabs: JIG Evaluation / Checklist / Case File / History */}
          <div className="rounded-2xl border border-slate-200 bg-white shadow-sm">
            <div className="flex flex-wrap gap-1 border-b border-slate-200 p-2">
              {[
                { id: "jig", label: t("JIG & Workflow"), icon: GitBranch },
                { id: "schemes", label: t("Scheme Discovery"), icon: Search },
                { id: "services", label: t("Service Navigation"), icon: FileCheck2 },
                { id: "checklist", label: t("Checklist"), icon: ClipboardList },
                { id: "case", label: t("Case File"), icon: FileText },
                { id: "history", label: t("Fact Events"), icon: History },
              ].map((t) => (
                <button
                  key={t.id}
                  onClick={() =>
                    setActiveTab(
                      t.id as
                        | "jig"
                        | "schemes"
                        | "services"
                        | "checklist"
                        | "case"
                        | "history"
                    )
                  }
                  className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
                    activeTab === t.id
                      ? "bg-nagrik-navy text-white"
                      : "text-slate-600 hover:bg-slate-100"
                  }`}
                >
                  <t.icon className="h-3.5 w-3.5" />
                  {t.label}
                </button>
              ))}
            </div>

            <div className="p-4">
              {activeTab === "jig" && (
                <div className="space-y-4">
                  {latestEval && (
                    <div
                      className={`rounded-xl border p-3.5 ${
                        latestEval.decisionStatus === "SAFE_TO_PROCEED"
                          ? "border-emerald-200 bg-emerald-50"
                          : latestEval.decisionStatus === "STOPPED_AND_REFERRED"
                            ? "border-rose-200 bg-rose-50"
                            : "border-amber-200 bg-amber-50"
                      }`}
                    >
                      <div className="flex items-center justify-between">
                        <span className="text-xs font-bold uppercase tracking-wide text-slate-900">
                          {t("JIG Decision")}: {t(latestEval.decisionStatus)}
                        </span>
                        <span className="text-[11px] font-semibold text-slate-700">
                          {t("Divergence:")}{" "}
                          {latestEval.materialDivergenceDetected ? "YES" : "NO"}
                        </span>
                      </div>
                      <p className="mt-1 text-xs text-slate-700">
                        {language === "en-IN"
                          ? latestEval.citizenExplanation || latestEval.explanation
                          : t("See the translated explanation in the conversation above.")}
                      </p>
                      {latestEval.decisionStatus === "STOPPED_AND_REFERRED" && (
                        <div className="mt-2.5 space-y-1.5 border-t border-rose-200 pt-2 text-[11px] text-slate-800">
                          <div>
                            <strong>{t("Readiness Notice:")}</strong> NAGRIK has{" "}
                            <strong>NOT</strong> approved or rejected eligibility.
                            Dependent steps are contained until authoritative
                            verification is available.
                          </div>
                          {latestEval.affectedFactKeys &&
                            latestEval.affectedFactKeys.length > 0 && (
                              <div>
                                <strong>{t("Missing Information:")}</strong>{" "}
                                {latestEval.affectedFactKeys
                                  .map(
                                    (key) =>
                                      snapshot?.facts.find(
                                        (fact) => fact.factKey === key
                                      )?.label || key
                                  )
                                  .join(", ")}
                              </div>
                            )}

                          <div>
                            <strong>{t("Independent Steps Still Available:")}</strong>{" "}
                            <span className="font-mono text-[10px]">
                              {latestEval.runnableNodeKeys.join(", ") || "None"}
                            </span>
                          </div>
                          {latestEval.citations && latestEval.citations.length > 0 && (
                            <div>
                              <strong>{t("Source Citations Preserved:")}</strong>{" "}
                              {latestEval.citations.length} trace link(s)
                            </div>
                          )}
                          <button
                            type="button"
                            onClick={() => setActiveTab("checklist")}
                            className="mt-2 rounded-lg bg-nagrik-navy px-3 py-1.5 text-xs font-semibold text-white hover:bg-nagrik-blue"
                          >
                            {t("Review preliminary checklist")}
                          </button>
                          {latestEval.citations && latestEval.citations.length > 0 && (
                            <ul className="mt-2 space-y-1 border-t border-rose-200 pt-2">
                              {latestEval.citations.map((citation, index) => (
                                <li key={`${citation.sourceId || "source"}-${index}`}>
                                  {citation.sourceUrl?.startsWith("https://") ? (
                                    <a
                                      href={citation.sourceUrl}
                                      target="_blank"
                                      rel="noopener noreferrer"
                                      className="font-semibold text-blue-800 underline"
                                    >
                                      {citation.sourceTitle || citation.sourceId || t("Official source")}
                                    </a>
                                  ) : (
                                    <span className="font-semibold">
                                      {citation.sourceTitle || citation.sourceId || t("Source")}
                                    </span>
                                  )}
                                  {citation.sectionRef && ` · ${citation.sectionRef}`}
                                  {citation.excerpt && (
                                    <p className="mt-0.5 text-[10px] font-normal">
                                      {citation.excerpt}
                                    </p>
                                  )}
                                </li>
                              ))}
                            </ul>
                          )}
                        </div>
                      )}
                    </div>
                  )}
                  {latestEval?.decisionStatus !== "STOPPED_AND_REFERRED" &&
                    latestEval?.citations && latestEval.citations.length > 0 && (
                      <div className="rounded-xl border border-slate-200 p-3">
                        <h3 className="text-xs font-bold uppercase tracking-wide text-slate-600">
                          {t("Evidence sources")}
                        </h3>
                        <ul className="mt-2 space-y-2 text-xs">
                          {latestEval.citations.map((citation, index) => (
                            <li key={`${citation.sourceId || "source"}-${index}`}>
                              {citation.sourceUrl?.startsWith("https://") ? (
                                <a
                                  href={citation.sourceUrl}
                                  target="_blank"
                                  rel="noopener noreferrer"
                                  className="font-semibold text-blue-800 underline"
                                >
                                  {citation.sourceTitle || citation.sourceId || t("Official source")}
                                </a>
                              ) : (
                                <span className="font-semibold">
                                  {citation.sourceTitle || citation.sourceId || t("Source")}
                                </span>
                              )}
                              {citation.sectionRef && ` · ${citation.sectionRef}`}
                              {citation.excerpt && (
                                <p className="mt-0.5 text-[11px] text-slate-600">
                                  {citation.excerpt}
                                </p>
                              )}
                            </li>
                          ))}
                        </ul>
                      </div>
                    )}

                  {/* Workflow Containment */}
                  <div>
                    <h3 className="mb-2 text-xs font-bold uppercase tracking-wide text-slate-500">
                      {t("Selective Workflow Containment")}
                    </h3>
                    <div className="space-y-2">
                      {snapshot?.workflowNodes.map((node) => (
                        <div
                          key={node.nodeKey}
                          className="flex items-start justify-between gap-3 rounded-xl border border-slate-200 p-3"
                        >
                          <div>
                            <div className="text-xs font-bold text-slate-900">
                              {/^\d+\.\s/.test(node.title)
                                ? node.title
                                : `${node.sequenceOrder}. ${node.title}`}
                            </div>
                            <div className="text-[11px] text-slate-500">
                              {node.holdReason || node.description}
                            </div>
                          </div>
                          <span
                            className={`shrink-0 rounded-md px-2 py-0.5 text-[10px] font-bold ${
                              node.status === "READY" ||
                              node.status === "COMPLETED"
                                ? "bg-emerald-100 text-emerald-800"
                                : node.status === "STOPPED"
                                  ? "bg-rose-100 text-rose-800"
                                  : "bg-amber-100 text-amber-800"
                            }`}
                          >
                            {t(node.status)}
                          </span>
                        </div>
                      ))}
                    </div>
                  </div>

                  {/* Counterfactual Scenarios */}
                  {latestEval && latestEval.scenarios.length > 0 && (
                    <div>
                      <h3 className="mb-2 text-xs font-bold uppercase tracking-wide text-slate-500">
                        {t("Counterfactual Outcome Signatures")} (
                        {latestEval.scenarios.length})
                      </h3>
                      <div className="max-h-52 overflow-y-auto rounded-xl border border-slate-200">
                        <table className="w-full text-left text-xs">
                          <thead className="bg-slate-50 text-[10px] uppercase text-slate-500">
                            <tr>
                              <th className="px-3 py-2">{t("Alternative")}</th>
                              <th className="px-3 py-2">{t("Pathway")}</th>
                              <th className="px-3 py-2">{t("Docs")}</th>
                            </tr>
                          </thead>
                          <tbody className="divide-y divide-slate-100">
                            {latestEval.scenarios.map((sc, i) => (
                              <tr key={`${sc.variedFactKey}-${sc.variedFactValue}-${i}`}>
                                <td className="px-3 py-2 font-semibold text-slate-800">
                                  {sc.scenarioLabel}
                                </td>
                                <td className="px-3 py-2 font-mono text-[11px] text-slate-600">
                                  {sc.signature.pathway}
                                </td>
                                <td className="px-3 py-2 text-slate-600">
                                  {sc.signature.documentChecklist.length} items
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    </div>
                  )}
                </div>
              )}

              {activeTab === "schemes" && (
                <div className="space-y-3">
                  {schemeDiscovery?.notice && (
                    <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs text-slate-700">
                      {schemeDiscovery.notice}
                    </div>
                  )}
                  {schemeDiscovery?.results.map((result) => (
                    <article
                      key={result.schemeId}
                      className="rounded-xl border border-slate-200 p-3.5"
                    >
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div>
                          <h3 className="text-sm font-bold text-nagrik-navy">
                            {result.schemeName}
                          </h3>
                          <p className="mt-0.5 text-[11px] text-slate-500">
                            {result.department} · {result.schemeLevel}
                          </p>
                        </div>
                        <span className="rounded-full border border-amber-200 bg-amber-50 px-2.5 py-1 text-[10px] font-bold text-amber-900">
                          {result.statusLabel}
                        </span>
                      </div>
                      <p className="mt-2 text-xs leading-relaxed text-slate-700">
                        {result.explanation}
                      </p>
                      {result.matchingFacts.length > 0 && (
                        <p className="mt-2 text-[11px] text-emerald-800">
                          <strong>Confirmed matches:</strong>{" "}
                          {result.matchingFacts.join(", ")}
                        </p>
                      )}
                      {result.missingInformation.length > 0 && (
                        <p className="mt-2 text-[11px] text-amber-800">
                          <strong>Missing information:</strong>{" "}
                          {result.missingInformation.join(", ")}
                        </p>
                      )}
                      {result.officialVerificationReasons.length > 0 && (
                        <p className="mt-2 text-[11px] text-rose-800">
                          <strong>Official verification required:</strong>{" "}
                          {result.officialVerificationReasons.join("; ")}
                        </p>
                      )}
                      {result.mandatoryDocuments.length > 0 && (
                        <div className="mt-3">
                          <p className="text-[11px] font-bold text-slate-800">
                            Mandatory documents
                          </p>
                          <ul className="mt-1 list-disc pl-4 text-[11px] text-slate-600">
                            {result.mandatoryDocuments.map((document) => (
                              <li key={document.documentKey}>
                                {document.title}
                                {document.sourceReference
                                  ? ` — ${document.sourceReference}`
                                  : ""}
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}
                      {result.conditionalDocuments.length > 0 && (
                        <div className="mt-3">
                          <p className="text-[11px] font-bold text-slate-800">
                            Conditional documents
                          </p>
                          <ul className="mt-1 list-disc pl-4 text-[11px] text-slate-600">
                            {result.conditionalDocuments.map((document) => (
                              <li key={document.documentKey}>
                                {document.title} — {document.applicabilityStatus}
                                {Object.keys(document.conditions).length > 0 &&
                                  ` — Conditions: ${Object.entries(document.conditions)
                                    .map(([key, value]) => `${key}=${value}`)
                                    .join(", ")}`}
                                {document.sourceReference
                                  ? ` — ${document.sourceReference}`
                                  : ""}
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}
                      {result.benefits.length > 0 && (
                        <p className="mt-3 text-[11px] text-slate-700">
                          <strong>Verified benefits:</strong>{" "}
                          {result.benefits.join("; ")}
                        </p>
                      )}
                      {result.intendedBeneficiaries.length > 0 && (
                        <p className="mt-2 text-[11px] text-slate-700">
                          <strong>Intended beneficiaries:</strong>{" "}
                          {result.intendedBeneficiaries.join("; ")}
                        </p>
                      )}
                      {result.applicationProcedure && (
                        <p className="mt-2 text-[11px] text-slate-700">
                          <strong>Application procedure:</strong>{" "}
                          {result.applicationProcedure}
                        </p>
                      )}
                      {result.officialApplicationLinks.length > 0 && (
                        <div className="mt-2 flex flex-wrap gap-2">
                          {result.officialApplicationLinks.map((link) => (
                            <a
                              key={link}
                              href={link}
                              target="_blank"
                              rel="noreferrer"
                              className="text-[11px] font-semibold text-nagrik-blue underline"
                            >
                              Official application link
                            </a>
                          ))}
                        </div>
                      )}
                      {result.officialSources.length > 0 && (
                        <div className="mt-3 flex flex-wrap gap-2">
                          {result.officialSources.map((source) => (
                            <a
                              key={source.sourceId}
                              href={source.url}
                              target="_blank"
                              rel="noreferrer"
                              className="text-[11px] font-semibold text-nagrik-blue underline"
                            >
                              {source.title}
                            </a>
                          ))}
                        </div>
                      )}
                    </article>
                  ))}
                  {schemeDiscovery && schemeDiscovery.results.length === 0 && (
                    <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs text-slate-700">
                      No approved, source-grounded scheme is relevant to the current request.
                    </div>
                  )}
                  {schemeDiscovery && (
                    <p className="text-[10px] leading-relaxed text-slate-500">
                      {schemeDiscovery.disclaimer} {schemeDiscovery.jigAuthority}
                    </p>
                  )}
                </div>
              )}

              {activeTab === "services" && (
                <div className="space-y-3">
                  {serviceNavigation?.unsupportedNeeds &&
                    serviceNavigation.unsupportedNeeds.length > 0 && (
                      <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-xs text-rose-900">
                        <strong>Unsupported request:</strong>{" "}
                        {serviceNavigation.unsupportedNeeds.join(", ")}. This
                        citizen need is not yet supported by a verified service
                        pack.
                      </div>
                    )}
                  {serviceNavigation?.notice && (
                    <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs text-slate-700">
                      {serviceNavigation.notice}
                    </div>
                  )}
                  {serviceNavigation?.results.map((result) => (
                    <article
                      key={result.serviceId}
                      className="rounded-xl border border-slate-200 p-3.5"
                    >
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div>
                          <h3 className="text-sm font-bold text-nagrik-navy">
                            {result.serviceName}
                          </h3>
                          <p className="mt-0.5 text-[11px] text-slate-500">
                            {result.department} · {result.serviceCategory}
                          </p>
                        </div>
                        <span className="rounded-full border border-amber-200 bg-amber-50 px-2.5 py-1 text-[10px] font-bold text-amber-900">
                          {result.statusLabel}
                        </span>
                      </div>
                      <p className="mt-2 text-xs leading-relaxed text-slate-700">
                        {result.explanation}
                      </p>
                      {result.purpose && (
                        <p className="mt-2 text-[11px] text-slate-700">
                          <strong>Purpose:</strong> {result.purpose}
                        </p>
                      )}
                      <p className="mt-2 text-[11px] text-rose-800">
                        <strong>Eligibility:</strong>{" "}
                        {result.eligibilityStatus}
                      </p>
                      <p className="mt-1 text-[11px] text-rose-800">
                        <strong>Application procedure:</strong>{" "}
                        {result.applicationProcedureStatus}
                      </p>
                      {result.applicationChannels.length > 0 && (
                        <p className="mt-2 text-[11px] text-slate-700">
                          <strong>Application channels:</strong>{" "}
                          {result.applicationChannels.join(", ")}
                        </p>
                      )}
                      {result.missingInformation.length > 0 && (
                        <p className="mt-2 text-[11px] text-amber-800">
                          <strong>Missing information:</strong>{" "}
                          {result.missingInformation.join(", ")}
                        </p>
                      )}
                      {result.officialVerificationReasons.length > 0 && (
                        <p className="mt-2 text-[11px] text-rose-800">
                          <strong>Official verification required:</strong>{" "}
                          {result.officialVerificationReasons.join("; ")}
                        </p>
                      )}
                      {result.mandatoryDocuments.length > 0 && (
                        <div className="mt-3">
                          <p className="text-[11px] font-bold text-slate-800">
                            Mandatory documents
                          </p>
                          <ul className="mt-1 list-disc pl-4 text-[11px] text-slate-600">
                            {result.mandatoryDocuments.map((document) => (
                              <li key={document.documentKey}>
                                {document.title}
                                {document.alternatives.length > 0 &&
                                  ` — Alternatives: ${document.alternatives.join(", ")}`}
                                {document.sourceReference &&
                                  ` — ${document.sourceReference}`}
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}
                      {result.conditionalDocuments.length > 0 && (
                        <div className="mt-3">
                          <p className="text-[11px] font-bold text-slate-800">
                            Conditional documents
                          </p>
                          <ul className="mt-1 list-disc pl-4 text-[11px] text-slate-600">
                            {result.conditionalDocuments.map((document) => (
                              <li key={document.documentKey}>
                                {document.title}
                                {document.sourceReference &&
                                  ` — ${document.sourceReference}`}
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}
                      {result.fee && (
                        <p className="mt-3 text-[11px] text-slate-700">
                          <strong>Fee:</strong> {result.fee.amount}{" "}
                          {result.fee.currency} ({result.fee.feeType})
                        </p>
                      )}
                      {result.timeline && (
                        <p className="mt-1 text-[11px] text-slate-700">
                          <strong>Timeline:</strong> {result.timeline.duration}{" "}
                          {result.timeline.unit}
                        </p>
                      )}
                      {result.officialApplicationLinks.length > 0 && (
                        <div className="mt-3 flex flex-wrap gap-2">
                          {result.officialApplicationLinks.map((link) => (
                            <a
                              key={link}
                              href={link}
                              target="_blank"
                              rel="noreferrer"
                              className="text-[11px] font-semibold text-nagrik-blue underline"
                            >
                              Official MeeSeva channel
                            </a>
                          ))}
                        </div>
                      )}
                    </article>
                  ))}
                  {serviceNavigation && serviceNavigation.results.length === 0 &&
                    serviceNavigation.unsupportedNeeds.length === 0 && (
                      <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs text-slate-700">
                        No approved, source-grounded standalone service is relevant
                        to the current request.
                      </div>
                    )}
                  {serviceNavigation && (
                    <p className="text-[10px] leading-relaxed text-slate-500">
                      {serviceNavigation.disclaimer}{" "}
                      {serviceNavigation.jigAuthority}
                    </p>
                  )}
                </div>
              )}

              {activeTab === "checklist" && (
                <div className="space-y-3">
                  <div className="text-xs font-semibold text-slate-600">
                    {t("Pathway")}:{" "}
                    <span className="font-mono text-nagrik-navy">
                      {latestEval?.resolvedSignature.pathway || "—"}
                    </span>
                  </div>
                  <ul className="space-y-2">
                    {(latestEval?.resolvedSignature.evaluatedDocuments || []).map(
                      (doc) => (
                        <li
                          key={doc.documentKey}
                          className="rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-xs text-slate-800"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span className="font-semibold">{t(doc.title)}</span>
                            <span className="shrink-0 rounded border border-slate-300 bg-white px-1.5 py-0.5 text-[10px] font-bold">
                              {t(doc.status)}
                            </span>
                          </div>
                          <p className="mt-1 text-[11px] text-slate-600">
                            {localizeDocumentReason(doc.reason)}
                          </p>
                          {doc.sourceReference && (
                            <p className="mt-1 text-[10px] text-slate-500">
                              {t("Ref")}: {doc.sourceReference}
                            </p>
                          )}
                        </li>
                      )
                    )}
                    {!latestEval?.resolvedSignature.evaluatedDocuments?.length &&
                      (latestEval?.resolvedSignature.documentChecklist || []).map((doc) => (
                        <li key={doc} className="rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-xs text-slate-800">
                          <CheckCircle2 className="mr-2 inline h-4 w-4 text-nagrik-emerald" />
                          {doc}
                        </li>
                      ))}
                  </ul>
                  {latestEval?.syntheticPack && (
                    <p className="text-[11px] text-amber-800">
                      Synthetic demo checklist — not for official preparation.
                    </p>
                  )}
                </div>
              )}

              {activeTab === "case" && (
                <div id="case-printable" className="space-y-3">
                  <div className="flex items-center justify-between">
                    <div className="text-sm font-bold text-nagrik-navy">
                      {snapshot?.caseFile?.caseReference || t("Draft Case File")}
                    </div>
                    <button
                      type="button"
                      onClick={() => window.print()}
                      className="no-print rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      {t("Print readiness report")}
                    </button>
                    <span className="rounded-md bg-blue-100 px-2 py-0.5 text-[10px] font-bold text-nagrik-blue">
                      {snapshot?.caseFile?.readinessStatus || t("DRAFT")}
                    </span>
                  </div>
                  {latestEval && (
                    <div className="rounded-lg border border-slate-200 bg-white p-3 text-xs">
                      <strong>{t("JIG Decision")}:</strong> {t(latestEval.decisionStatus)}
                      <p className="mt-1 text-slate-700">
                        {language === "en-IN"
                          ? latestEval.citizenExplanation || latestEval.explanation
                          : snapshot?.messages
                              .filter((message) => message.sender === "ASSISTANT")
                              .at(-1)?.content || t("See the translated explanation in the conversation above.")}
                      </p>
                    </div>
                  )}
                  {snapshot?.caseFile?.referralNote && (
                    <div className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-xs text-rose-900">
                      {snapshot.caseFile.referralNote}
                    </div>
                  )}
                  <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
                    <div className="mb-1.5 text-[11px] font-bold uppercase text-slate-500">
                      {t("Mock Application Summary (Read-Only, Never Submitted)")}
                    </div>
                    <dl className="grid gap-1.5 text-xs sm:grid-cols-2">
                      {Object.entries(
                        parsedCasePayload?.mockApplicationSummary || {}
                      ).map(([k, v]) => (
                        <div key={k} className="flex justify-between gap-2">
                          <dt className="text-slate-500">{k}</dt>
                          <dd className="font-mono font-semibold text-slate-800">
                            {v}
                          </dd>
                        </div>
                      ))}
                    </dl>
                  </div>
                  {latestEval?.resolvedSignature.evaluatedDocuments &&
                    latestEval.resolvedSignature.evaluatedDocuments.length > 0 && (
                      <div className="rounded-lg border border-slate-200 p-3">
                        <h3 className="text-[11px] font-bold uppercase text-slate-600">
                          {t("Document checklist and conditions")}
                        </h3>
                        <ul className="mt-2 space-y-1.5 text-xs">
                          {latestEval.resolvedSignature.evaluatedDocuments.map((doc) => (
                            <li key={doc.documentKey}>
                              <strong>{t(doc.title)}</strong> — {t(doc.status)}: {localizeDocumentReason(doc.reason)}
                              {doc.sourceReference && ` (${t("Ref")}: ${doc.sourceReference})`}
                            </li>
                          ))}
                        </ul>
                      </div>
                    )}
                  <p className="text-[11px] text-slate-500">
                    {snapshot?.caseFile?.safetyDisclaimer}
                  </p>
                  {latestEval?.citations && latestEval.citations.length > 0 && (
                    <div className="rounded-lg border border-slate-200 p-3">
                      <h3 className="text-[11px] font-bold uppercase text-slate-600">
                        {t("Evidence sources")}
                      </h3>
                      <ul className="mt-1 space-y-1 text-xs">
                        {latestEval.citations.map((citation, index) => (
                          <li key={`${citation.sourceId || "source"}-${index}`}>
                            {citation.sourceUrl?.startsWith("https://") ? (
                              <a
                                href={citation.sourceUrl}
                                target="_blank"
                                rel="noopener noreferrer"
                                className="text-blue-800 underline"
                              >
                                {citation.sourceTitle || citation.sourceId || t("Official source")}
                              </a>
                            ) : (
                              citation.sourceTitle || citation.sourceId || t("Source")
                            )}
                            {citation.sectionRef && ` · ${citation.sectionRef}`}
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}
                </div>
              )}

              {activeTab === "history" && (
                <div className="max-h-64 space-y-2 overflow-y-auto">
                  {snapshot?.factEvents.length === 0 && (
                    <div className="text-xs text-slate-500">
                      {t("No fact events recorded yet.")}
                    </div>
                  )}
                  {snapshot?.factEvents.map((ev) => (
                    <div
                      key={ev.id}
                      className="rounded-lg border border-slate-200 px-3 py-2 text-xs"
                    >
                      <div className="flex items-center justify-between font-semibold text-slate-800">
                        <span>
                          {ev.factKey} — {ev.eventType}
                        </span>
                        <span className="text-[10px] text-slate-500">
                          {ev.actor}
                        </span>
                      </div>
                      <div className="mt-0.5 text-[11px] text-slate-600">
                        {ev.previousState || "∅"} ({ev.previousValue || "—"}) →{" "}
                        <strong>{ev.newState}</strong> ({ev.newValue || "—"})
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
