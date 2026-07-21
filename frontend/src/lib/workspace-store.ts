"use client";

import { create } from "zustand";
import { createJSONStorage, persist } from "zustand/middleware";
import { AgentDecisionResponse, AuthResponse } from "@/lib/api";
import { defaultIngestionSource, IngestionSourceKey } from "@/lib/ingestion-sources";

export type ChatEntry = {
  id: string;
  role: "engineer" | "agent";
  content: string;
  decision?: AgentDecisionResponse;
  createdAt: string;
};

type WorkspaceState = {
  currentUser: AuthResponse | null;
  incidentTitle: string;
  incidentId: string;
  sessionId: string;
  selectedDecisionId: string;
  draftMessage: string;
  chat: ChatEntry[];
  memoryQuery: string;
  ingestSource: IngestionSourceKey;
  ingestContent: string;
  ingestRepository: string;
  ingestUrl: string;
  ingestPath: string;
  notice: string;
  setCurrentUser: (user: AuthResponse | null) => void;
  setIncidentTitle: (title: string) => void;
  setIncidentId: (id: string) => void;
  setSelectedDecisionId: (id: string) => void;
  setDraftMessage: (message: string) => void;
  appendChatEntries: (entries: ChatEntry[]) => void;
  replaceChatEntries: (entries: ChatEntry[]) => void;
  clearChat: () => void;
  setMemoryQuery: (query: string) => void;
  setIngestSource: (source: IngestionSourceKey, placeholder: string) => void;
  setIngestContent: (content: string) => void;
  setIngestRepository: (repository: string) => void;
  setIngestUrl: (url: string) => void;
  setIngestPath: (path: string) => void;
  setNotice: (notice: string) => void;
  ensureSessionId: () => void;
};

const newUuid = () => {
  if (typeof crypto !== "undefined" && "randomUUID" in crypto) {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`;
};

export const useWorkspaceStore = create<WorkspaceState>()(
  persist(
    (set) => ({
      currentUser: null,
      incidentTitle: "Checkout latency spike",
      incidentId: "",
      sessionId: "pending-session",
      selectedDecisionId: "",
      draftMessage: "p95 checkout latency doubled after the payments deploy",
      chat: [],
      memoryQuery: "checkout latency",
      ingestSource: defaultIngestionSource.key,
      ingestContent: defaultIngestionSource.placeholder,
      ingestRepository: "vercel/next.js",
      ingestUrl: "",
      ingestPath: "docs",
      notice: "",
      setCurrentUser: (currentUser) => set({ currentUser }),
      setIncidentTitle: (incidentTitle) => set({ incidentTitle }),
      setIncidentId: (incidentId) => set({ incidentId }),
      setSelectedDecisionId: (selectedDecisionId) => set({ selectedDecisionId }),
      setDraftMessage: (draftMessage) => set({ draftMessage }),
      appendChatEntries: (entries) => set((state) => ({ chat: [...state.chat, ...entries] })),
      replaceChatEntries: (entries) => set({ chat: entries }),
      clearChat: () => set({ chat: [] }),
      setMemoryQuery: (memoryQuery) => set({ memoryQuery }),
      setIngestSource: (ingestSource, placeholder) => set({ ingestSource, ingestContent: placeholder }),
      setIngestContent: (ingestContent) => set({ ingestContent }),
      setIngestRepository: (ingestRepository) => set({ ingestRepository }),
      setIngestUrl: (ingestUrl) => set({ ingestUrl }),
      setIngestPath: (ingestPath) => set({ ingestPath }),
      setNotice: (notice) => set({ notice }),
      ensureSessionId: () => set((state) => state.sessionId === "pending-session" ? { sessionId: newUuid() } : {}),
    }),
    {
      name: "glassbox.workspace",
      storage: createJSONStorage(() => localStorage),
      skipHydration: true,
      partialize: (state) => ({
        incidentTitle: state.incidentTitle,
        incidentId: state.incidentId,
        sessionId: state.sessionId,
        selectedDecisionId: state.selectedDecisionId,
        draftMessage: state.draftMessage,
        chat: state.chat,
        memoryQuery: state.memoryQuery,
        ingestSource: state.ingestSource,
        ingestContent: state.ingestContent,
        ingestRepository: state.ingestRepository,
        ingestUrl: state.ingestUrl,
        ingestPath: state.ingestPath,
      }),
    }
  )
);
