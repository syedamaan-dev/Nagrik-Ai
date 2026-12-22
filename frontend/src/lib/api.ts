import type {
  AuditEvent,
  CitizenFact,
  FactState,
  ImpactEvaluationResult,
  ServicePack,
  ServiceReadinessCase,
  SchemeDiscoveryResponse,
  ServiceNavigationResponse,
  SessionRecord,
  SessionSnapshot,
} from "./types";

export const API_BASE =
  process.env.NODE_ENV === "production"
    ? "/api/v1"
    : process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:8080/api/v1";

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${API_BASE}${path}`, {
    ...init,
    headers: {
      ...(init?.body instanceof FormData
        ? {}
        : { "Content-Type": "application/json" }),
      ...(init?.headers || {}),
    },
    cache: "no-store",
  });
  if (!res.ok) {
    const text = await res.text();
    throw new Error(`API ${res.status}: ${text || res.statusText}`);
  }
  return (await res.json()) as T;
}

export const nagrikApi = {
  health: () => request<{ status: string; integrations: Record<string, boolean> }>("/health"),

  createSession: (preferredLanguage: string, channel = "WEB_VOICE", citizenDisplayName?: string) =>
    request<SessionRecord>("/sessions", {
      method: "POST",
      body: JSON.stringify({ preferredLanguage, channel, citizenDisplayName }),
    }),

  updatePreferredLanguage: (sessionId: string, preferredLanguage: string) =>
    request<SessionRecord>(`/sessions/${sessionId}/language`, {
      method: "PATCH",
      body: JSON.stringify({ preferredLanguage }),
    }),

  getSnapshot: (sessionId: string) => request<SessionSnapshot>(`/sessions/${sessionId}`),

  getSchemeDiscovery: (sessionId: string) =>
    request<SchemeDiscoveryResponse>(`/sessions/${sessionId}/scheme-discovery`),

  getServiceNavigation: (sessionId: string) =>
    request<ServiceNavigationResponse>(`/sessions/${sessionId}/service-navigation`),

  sendTextTurn: (sessionId: string, text: string, languageCode: string) =>
    request<{
      assistantMessage: {
        content: string;
        originalContent?: string | null;
        translationStatus?: string | null;
      };
      extractionProvider: string;
      extractionNotice: string;
      citations: Array<{ sectionRef: string; excerpt: string }>;
      impactEvaluation: ImpactEvaluationResult;
      safetyRefusal: boolean;
    }>(`/sessions/${sessionId}/turns/text`, {
      method: "POST",
      body: JSON.stringify({ text, languageCode }),
    }),

  sendVoiceTurn: (sessionId: string, audioBlob: Blob, languageCode: string) => {
    const form = new FormData();
    form.append("file", audioBlob, "citizen-turn.webm");
    form.append("languageCode", languageCode);
    form.append("mode", "transcribe");
    return request<{
      liveProviderUsed: boolean;
      provider?: string;
      transcript?: string;
      notice?: string;
      impactEvaluation?: ImpactEvaluationResult;
    }>(`/sessions/${sessionId}/turns/voice`, {
      method: "POST",
      body: form,
    });
  },

  updateFact: (sessionId: string, factKey: string, value: string, state: FactState, reason?: string) =>
    request<CitizenFact>(`/sessions/${sessionId}/facts/${factKey}`, {
      method: "PATCH",
      body: JSON.stringify({ value, state, reason }),
    }),

  answerClarification: (clarificationId: string, answerValue: string) =>
    request<{
      clarificationId: string;
      updatedFact: CitizenFact;
      impactEvaluation: ImpactEvaluationResult;
    }>(
      `/clarifications/${clarificationId}/answer`,
      {
        method: "POST",
        body: JSON.stringify({ answerValue }),
      }
    ),

  evaluateImpact: (sessionId: string) =>
    request<ImpactEvaluationResult>(`/sessions/${sessionId}/evaluate-impact`, {
      method: "POST",
    }),

  synthesizeSpeech: (text: string, languageCode: string) =>
    request<{ liveProviderUsed: boolean; audioBase64?: string; notice?: string }>(
      "/speech/synthesize",
      {
        method: "POST",
        body: JSON.stringify({ text, languageCode }),
      }
    ),

  admin: {
    headers: (adminKey?: string): Record<string, string> =>
      adminKey ? { "X-Admin-Key": adminKey } : { "X-Dev-Role": "dev-admin" },

    listPacks: (adminKey?: string) =>
      request<ServicePack[]>("/admin/service-packs", {
        headers: nagrikApi.admin.headers(adminKey),
      }),

    createPack: (
      payload: {
        packKey: string;
        version: number;
        name: string;
        description: string;
        serviceCategory: string;
        synthetic: boolean;
        approvalStatus: string;
        sourceAuthority: string;
      },
      adminKey?: string
    ) =>
      request<ServicePack>("/admin/service-packs", {
        method: "POST",
        headers: nagrikApi.admin.headers(adminKey),
        body: JSON.stringify(payload),
      }),

    listSessions: (adminKey?: string) =>
      request<SessionRecord[]>("/admin/sessions", {
        headers: nagrikApi.admin.headers(adminKey),
      }),

    listCases: (adminKey?: string) =>
      request<ServiceReadinessCase[]>("/admin/cases", {
        headers: nagrikApi.admin.headers(adminKey),
      }),

    listAuditEvents: (adminKey?: string) =>
      request<AuditEvent[]>("/admin/audit-events", {
        headers: nagrikApi.admin.headers(adminKey),
      }),
  },
};
