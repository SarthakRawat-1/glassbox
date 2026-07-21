"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { GitBranch, Loader2, Send, ThumbsDown, ThumbsUp } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { ScrollArea } from "@/components/ui/scroll-area";
import { Separator } from "@/components/ui/separator";
import { Textarea } from "@/components/ui/textarea";
import { DecisionCard } from "@/components/incidents/decision-card";
import { SpineNode, TimelineSpine } from "@/components/incidents/timeline-spine";
import { api, IncidentTimelineEntryResponse } from "@/lib/api";
import { ChatEntry, useWorkspaceStore } from "@/lib/workspace-store";

const newUuid = () => crypto.randomUUID();

export function IncidentConsole() {
  const currentUser = useWorkspaceStore((state) => state.currentUser);
  const incidentId = useWorkspaceStore((state) => state.incidentId);
  const sessionId = useWorkspaceStore((state) => state.sessionId);
  const selectedDecisionId = useWorkspaceStore((state) => state.selectedDecisionId);
  const draftMessage = useWorkspaceStore((state) => state.draftMessage);
  const chat = useWorkspaceStore((state) => state.chat);
  const setDraftMessage = useWorkspaceStore((state) => state.setDraftMessage);
  const appendChatEntries = useWorkspaceStore((state) => state.appendChatEntries);
  const replaceChatEntries = useWorkspaceStore((state) => state.replaceChatEntries);
  const setSelectedDecisionId = useWorkspaceStore((state) => state.setSelectedDecisionId);
  const setNotice = useWorkspaceStore((state) => state.setNotice);
  const queryClient = useQueryClient();
  const router = useRouter();

  const timeline = useQuery({
    queryKey: ["incidentTimeline", incidentId],
    queryFn: () => api.incidentTimeline(incidentId),
    enabled: Boolean(currentUser && incidentId),
  });

  useEffect(() => {
    if (timeline.data) {
      replaceChatEntries(timeline.data.entries.map(toChatEntry).sort(compareTimelineEntries));
    }
  }, [replaceChatEntries, timeline.data]);

  const sendMessage = useMutation({
    mutationFn: () => api.sendMessage(incidentId, sessionId, draftMessage),
    onSuccess: (decision) => {
      const now = new Date().toISOString();
      const agentCreatedAt = new Date(Date.now() + 1).toISOString();
      appendChatEntries([
        { id: newUuid(), role: "engineer", content: draftMessage, createdAt: now },
        { id: decision.decisionId, role: "agent", content: decision.actionTaken, decision, createdAt: agentCreatedAt },
      ]);
      setSelectedDecisionId(decision.decisionId);
      setDraftMessage("");
      queryClient.invalidateQueries({ queryKey: ["incidentTimeline", incidentId] });
    },
    onError: (error) => {
      setNotice(error instanceof Error ? error.message : "Failed to send incident message");
    },
  });

  const feedback = useMutation({
    mutationFn: ({ decisionId, verdict }: { decisionId: string; verdict: "CORRECT" | "INCORRECT" }) =>
      api.feedback(decisionId, verdict),
    onSuccess: () => setNotice("Feedback appended to the decision log"),
  });

  return (
    <section className="overflow-hidden rounded-xl border border-white/[0.07] bg-[#101318]">
      <div className="border-b border-white/[0.07] bg-white/[0.018] px-5 py-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <span>
            <span className="flex items-center gap-2 text-sm text-muted-foreground">
              <GitBranch className="size-4 text-glassbox-live" />
              Incident timeline
            </span>
            <span className="mt-1 block text-xl font-semibold">Decision log</span>
          </span>
          <div className="flex items-center gap-2">
            <Badge variant="outline" className="font-mono">{selectedDecisionId ? selectedDecisionId.slice(0, 12) : "no decision"}</Badge>
            <Button asChild size="sm" variant="outline">
              <Link href="/replay">Open replay</Link>
            </Button>
          </div>
        </div>
      </div>
      <div className="p-0">
        <ScrollArea className={chat.length > 0 ? "h-[560px]" : "h-auto"}>
          <div className="p-5">
            {timeline.isFetching && chat.length === 0 ? (
              <div className="rounded-lg border border-white/[0.07] bg-white/[0.025] p-5 text-sm text-muted-foreground">Loading persisted incident timeline...</div>
            ) : null}
            {chat.length === 0 && !timeline.isFetching ? (
              <div className="py-10">
                <p className="text-base font-medium">No timeline entries yet</p>
                <p className="mt-2 max-w-xl text-sm leading-6 text-muted-foreground">
                  Open an incident, ingest supporting memory, then send the first on-call message. Agent decisions will appear here with replay and feedback actions.
                </p>
              </div>
            ) : null}
            {chat.length > 0 ? (
              <TimelineSpine>
                {chat.map((entry) => (
                  <TimelineEntry
                    key={entry.id}
                    entry={entry}
                    active={entry.decision?.decisionId === selectedDecisionId}
                    onSelectDecision={setSelectedDecisionId}
                    onReplayDecision={(decisionId) => {
                      setSelectedDecisionId(decisionId);
                      router.push("/replay");
                    }}
                    onFeedback={(decisionId, verdict) => feedback.mutate({ decisionId, verdict })}
                  />
                ))}
              </TimelineSpine>
            ) : null}
            {timeline.error ? <p className="mt-3 text-sm text-destructive">{timeline.error.message}</p> : null}
          </div>
        </ScrollArea>
        <Separator />
        <div className="grid gap-3 bg-white/[0.012] p-4 md:grid-cols-[1fr_auto]">
          <Textarea
            value={draftMessage}
            onChange={(event) => setDraftMessage(event.target.value)}
            className="min-h-20 border-white/[0.08] bg-[#151920]"
            placeholder="Describe the symptom, recent change, and what the operator already checked."
          />
          <Button
            className="h-11 bg-glassbox-live text-background hover:bg-glassbox-live/85 md:self-end"
            onClick={() => sendMessage.mutate()}
            disabled={!currentUser || !incidentId || !draftMessage || sendMessage.isPending}
          >
            {sendMessage.isPending ? <Loader2 className="size-4 animate-spin" /> : <Send className="size-4" />}
            Send
          </Button>
          {sendMessage.error ? (
            <p className="text-sm text-destructive md:col-span-2">
              {sendMessage.error.message}
            </p>
          ) : null}
        </div>
      </div>
    </section>
  );
}

function compareTimelineEntries(left: ChatEntry, right: ChatEntry) {
  const leftTime = Date.parse(left.createdAt);
  const rightTime = Date.parse(right.createdAt);
  if (leftTime !== rightTime) {
    return leftTime - rightTime;
  }
  if (left.role !== right.role) {
    return left.role === "engineer" ? -1 : 1;
  }
  return left.id.localeCompare(right.id);
}

function toChatEntry(entry: IncidentTimelineEntryResponse): ChatEntry {
  return {
    id: entry.id,
    role: entry.role === "agent" ? "agent" : "engineer",
    content: entry.content,
    decision: entry.decision ?? undefined,
    createdAt: entry.createdAt,
  };
}

function TimelineEntry({
  entry,
  active,
  onSelectDecision,
  onReplayDecision,
  onFeedback,
}: {
  entry: ChatEntry;
  active: boolean;
  onSelectDecision: (id: string) => void;
  onReplayDecision: (id: string) => void;
  onFeedback: (decisionId: string, verdict: "CORRECT" | "INCORRECT") => void;
}) {
  return (
    <SpineNode
      timestamp={formatTime(entry.createdAt)}
      label={entry.role === "engineer" ? "engineer message" : "agent decision"}
      marker={entry.role === "agent" ? "diamond" : "dot"}
      tone={entry.role === "agent" ? "live" : "neutral"}
      active={active}
    >
      <div className="py-1">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
          <Badge variant={entry.role === "agent" ? "default" : "secondary"}>{entry.role}</Badge>
          {entry.decision ? (
            <div className="flex gap-2">
              <Button size="sm" variant="outline" onClick={() => onReplayDecision(entry.decision!.decisionId)}>
                Replay this decision
              </Button>
              <Button size="icon" variant="outline" onClick={() => onFeedback(entry.decision!.decisionId, "CORRECT")} aria-label="Mark correct">
                <ThumbsUp className="size-4" />
              </Button>
              <Button size="icon" variant="outline" onClick={() => onFeedback(entry.decision!.decisionId, "INCORRECT")} aria-label="Mark incorrect">
                <ThumbsDown className="size-4" />
              </Button>
            </div>
          ) : null}
        </div>
        <p className="max-w-3xl text-[0.95rem] leading-7">{entry.content}</p>
        {entry.decision ? <DecisionCard decision={entry.decision} /> : null}
        {entry.decision ? (
          <div className="mt-3 flex flex-wrap gap-2">
            <Badge className={entry.decision.integrity.valid ? "bg-glassbox-resolved text-background" : "bg-glassbox-conflict text-background"}>
              {entry.decision.integrity.valid ? "hash valid" : "hash failed"}
            </Badge>
            <Badge variant="outline" className="font-mono">{entry.decision.actorId}</Badge>
            {entry.decision.integrity.decisionHash ? (
              <Badge variant="outline" className="font-mono">{entry.decision.integrity.decisionHash.slice(0, 12)}</Badge>
            ) : null}
          </div>
        ) : null}
      </div>
    </SpineNode>
  );
}

function formatTime(value: string) {
  return new Date(value).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
}
