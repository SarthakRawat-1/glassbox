const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080";

export type IncidentResponse = {
  incidentId: string;
  title: string;
  status: string;
  createdAt: string;
};

export type IncidentTimelineResponse = {
  incidentId: string;
  loadedAt: string;
  entries: IncidentTimelineEntryResponse[];
};

export type IncidentTimelineEntryResponse = {
  id: string;
  role: "user" | "agent";
  content: string;
  createdAt: string;
  decision: AgentDecisionResponse | null;
};

export type AuthResponse = {
  token: string;
  userId: string;
  email: string;
  displayName: string;
  role: string;
};

export type CurrentUserResponse = Omit<AuthResponse, "token">;

export type AgentDecisionResponse = {
  decisionId: string;
  actionTaken: string;
  reasoning: string;
  decision: AgentDecisionDetailsResponse;
  memoryIdsUsed: string[];
  retrievalTrace: MemoryScoreTraceResponse[];
  actorId: string;
  actorType: string;
  requestId: string | null;
  integrity: DecisionIntegrityResponse;
};

export type AgentDecisionDetailsResponse = {
  summary: string;
  recommendedAction: string;
  actionType: string;
  confidence: number;
  severityAssessment: string;
  likelyServices: string[];
  evidence: DecisionEvidence[];
  nextChecks: string[];
  risks: string[];
  missingInformation: string[];
  escalation: {
    needed: boolean;
    reason: string;
  };
};

export type DecisionEvidence = {
  memoryId: string;
  source: string;
  title: string | null;
  whyRelevant: string;
};

export type DecisionIntegrityResponse = {
  hashAlgorithm: string;
  previousHash: string | null;
  decisionHash: string | null;
  integrityPayload: string;
  valid: boolean;
};

export type MemoryScoreTraceResponse = {
  memoryId: string;
  vectorScore: number;
  textScore: number;
  trigramScore: number;
  sourceBoost: number;
  recencyBoost: number;
  importanceBoost: number;
  finalScore: number;
};

export type MemoryResponse = {
  id: string;
  content: string;
  source: string;
  importanceScore: number;
  parentDocumentId: string | null;
  chunkIndex: number;
  sourceUrl: string | null;
  externalId: string | null;
  title: string | null;
  contentHash: string | null;
  metadata: string;
  createdAt: string;
  lastAccessed: string | null;
  distance: number;
};

export type ReplayResponse = {
  decisionId: string;
  decidedAt: string;
  actionTaken: string;
  reasoning: string;
  actorId: string;
  actorType: string;
  requestId: string | null;
  integrity: DecisionIntegrityResponse;
  memoryDiffs: MemoryDiff[];
  asOfMemory: MemorySnapshot[];
  currentMemory: MemorySnapshot[];
};

export type MemoryDiff = {
  id: string;
  changeType: string;
  detail: string;
};

export type MemorySnapshot = {
  id: string;
  kind: string;
  content: string;
  sourceOrRole: string;
  capturedAt: string;
};

export type AuditExportResponse = {
  incidentId: string;
  exportedAt: string;
  reportType: string;
  complianceScope: string;
  integrity: AuditIntegrityResponse;
  decisions: AgentDecisionResponse[];
};

export type AuditIntegrityResponse = {
  hashAlgorithm: string;
  valid: boolean;
  decisionCount: number;
  chainHead: string;
  decisions: {
    decisionId: string;
    chainPosition: number;
    previousHash: string;
    decisionHash: string | null;
    expectedHash: string | null;
    linkageValid: boolean;
    hashValid: boolean;
    valid: boolean;
  }[];
};

export type ConsolidationResponse = {
  incidentsConsolidated: number;
  memoriesCreated: number;
};

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const headers = new Headers(init?.headers);
  headers.set("Content-Type", "application/json");
  const token = authToken();
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }
  Object.entries(auditHeaders()).forEach(([key, value]) => headers.set(key, value));
  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...init,
      headers,
    });
  } catch (error) {
    throw new Error(`Backend unreachable at ${API_BASE_URL}. Start Spring Boot and try again.`);
  }
  if (!response.ok) {
    const text = await response.text();
    throw new Error(readableError(text, response.status));
  }
  return response.json() as Promise<T>;
}

function readableError(text: string, status: number) {
  if (!text) {
    return `Request failed with ${status}`;
  }
  try {
    const parsed = JSON.parse(text);
    return parsed.detail || parsed.message || parsed.title || text;
  } catch {
    return text;
  }
}

function authToken() {
  if (typeof window === "undefined") {
    return "";
  }
  return window.localStorage.getItem("glassbox.token") ?? "";
}

function auditHeaders(): Record<string, string> {
  if (typeof window === "undefined") {
    return {};
  }
  const actorId = window.localStorage.getItem("glassbox.actorId") ?? "demo-engineer";
  window.localStorage.setItem("glassbox.actorId", actorId);
  return {
    "X-Glassbox-Actor-Id": actorId,
    "X-Glassbox-Actor-Type": "engineer",
    "X-Request-Id": crypto.randomUUID(),
  };
}

export const api = {
  baseUrl: API_BASE_URL,
  register(email: string, displayName: string, password: string) {
    return request<AuthResponse>("/api/auth/register", {
      method: "POST",
      body: JSON.stringify({ email, displayName, password }),
    });
  },
  login(email: string, password: string) {
    return request<AuthResponse>("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({ email, password }),
    });
  },
  me() {
    return request<CurrentUserResponse>("/api/auth/me");
  },
  logout() {
    return request<void>("/api/auth/logout", { method: "POST" });
  },
  createIncident(title: string) {
    return request<IncidentResponse>("/api/incidents", {
      method: "POST",
      body: JSON.stringify({ title }),
    });
  },
  sendMessage(incidentId: string, sessionId: string, message: string) {
    return request<AgentDecisionResponse>(`/api/incidents/${incidentId}/messages`, {
      method: "POST",
      body: JSON.stringify({ sessionId, message }),
    });
  },
  incidentTimeline(incidentId: string) {
    return request<IncidentTimelineResponse>(`/api/incidents/${incidentId}/timeline`);
  },
  replay(decisionId: string) {
    return request<ReplayResponse>(`/api/decisions/${decisionId}/replay`);
  },
  feedback(decisionId: string, verdict: "CORRECT" | "INCORRECT", comment?: string) {
    return request<AgentDecisionResponse>(`/api/decisions/${decisionId}/feedback`, {
      method: "POST",
      body: JSON.stringify({ verdict, comment }),
    });
  },
  searchMemory(query: string) {
    return request<MemoryResponse[]>(`/api/memory?query=${encodeURIComponent(query)}`);
  },
  ingestMemory(source: string, content: string, importanceScore: number, repository?: string, url?: string, path?: string) {
    return request<MemoryResponse[]>("/api/memory/ingest", {
      method: "POST",
      body: JSON.stringify({ source, content, importanceScore, repository, url, path }),
    });
  },
  auditExport(incidentId: string) {
    return request<AuditExportResponse>(`/api/incidents/${incidentId}/audit-export`);
  },
  async auditExportPdf(incidentId: string) {
    const headers = new Headers();
    const token = authToken();
    if (token) {
      headers.set("Authorization", `Bearer ${token}`);
    }
    Object.entries(auditHeaders()).forEach(([key, value]) => headers.set(key, value));
    const response = await fetch(`${API_BASE_URL}/api/incidents/${incidentId}/audit-export.pdf?t=${Date.now()}`, { headers });
    if (!response.ok) {
      const text = await response.text();
      throw new Error(text || `Request failed with ${response.status}`);
    }
    const contentType = response.headers.get("content-type") ?? "";
    if (!contentType.includes("application/pdf")) {
      const text = await response.text();
      throw new Error(`Expected audit PDF, received ${contentType || "unknown content type"}: ${text.slice(0, 160)}`);
    }
    return response.blob();
  },
  consolidate() {
    return request<ConsolidationResponse>("/api/admin/consolidate", { method: "POST" });
  },
};
