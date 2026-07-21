"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { Clock3, GitBranch, Loader2, Search } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { api, MemoryDiff, MemorySnapshot } from "@/lib/api";
import { useWorkspaceStore } from "@/lib/workspace-store";
import { cn } from "@/lib/utils";

export function ReplayPanel() {
  const currentUser = useWorkspaceStore((state) => state.currentUser);
  const selectedDecisionId = useWorkspaceStore((state) => state.selectedDecisionId);
  const setSelectedDecisionId = useWorkspaceStore((state) => state.setSelectedDecisionId);

  const replay = useQuery({
    queryKey: ["replay", selectedDecisionId],
    queryFn: () => api.replay(selectedDecisionId),
    enabled: Boolean(selectedDecisionId),
  });

  const summary = summarizeDiffs(replay.data?.memoryDiffs ?? []);

  return (
    <section className="overflow-hidden rounded-xl border border-white/[0.07] bg-[#101318]">
      <div className="grid gap-4 border-b border-white/[0.07] bg-white/[0.018] p-5 xl:grid-cols-[minmax(0,1fr)_auto] xl:items-center">
        <div>
          <div className="flex items-center gap-2 text-sm text-muted-foreground">
            <Clock3 className="size-4 text-glassbox-replayed" />
            <span>Replay inspector</span>
          </div>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-muted-foreground">
            Enter a decision ID to compare the memory used at decision time against the current memory state.
          </p>
        </div>
        <div className="grid gap-2 sm:grid-cols-[minmax(280px,420px)_auto]">
          <Input
            value={selectedDecisionId}
            onChange={(event) => setSelectedDecisionId(event.target.value)}
            placeholder="Paste a decision ID"
            className="h-11 border-white/[0.08] bg-[#151920]"
          />
          <Button
            onClick={() => replay.refetch()}
            disabled={!currentUser || !selectedDecisionId || replay.isFetching}
            className="h-11 bg-glassbox-live px-5 text-background hover:bg-glassbox-live/85"
          >
            {replay.isFetching ? <Loader2 className="size-4 animate-spin" /> : <Search className="size-4" />}
            Replay
          </Button>
        </div>
      </div>

      {!replay.data && !replay.isFetching ? (
        <div className="px-5 py-12">
          <p className="text-base font-medium">Select a decision to replay</p>
          <p className="mt-2 max-w-xl text-sm leading-6 text-muted-foreground">
            The normal path starts in the incident timeline. Open an agent decision there and use Replay this decision; this page will receive the decision automatically.
          </p>
          <div className="mt-5 flex flex-wrap gap-3">
            <Button asChild className="bg-glassbox-live text-background hover:bg-glassbox-live/85">
              <Link href="/incidents">
                <GitBranch className="size-4" />
                Open incident timeline
              </Link>
            </Button>
            <p className="self-center text-sm text-muted-foreground">You can also paste a decision ID above.</p>
          </div>
        </div>
      ) : null}

      {replay.isFetching ? (
        <div className="divide-y divide-white/[0.07]">
          <LoadingReplayRow />
          <LoadingReplayRow />
          <LoadingReplayRow />
        </div>
      ) : null}

      {replay.data ? (
        <>
          <div className="grid border-b border-white/[0.07] md:grid-cols-4">
            <ReplayMetric label="Stable evidence" value={summary.stable} tone="resolved" />
            <ReplayMetric label="New since decision" value={summary.newNow} tone={summary.newNow ? "replayed" : "neutral"} />
            <ReplayMetric label="Missing now" value={summary.missing} tone={summary.missing ? "conflict" : "neutral"} />
            <ReplayMetric label="Changed content" value={summary.changedContent} tone={summary.changedContent ? "conflict" : "neutral"} />
          </div>
          <div className="grid border-b border-white/[0.07] md:grid-cols-3">
            <ReplayFact label="Actor" value={`${replay.data.actorId} (${replay.data.actorType})`} />
            <ReplayFact label="Decision hash" value={replay.data.integrity.decisionHash?.slice(0, 18) ?? "missing"} />
            <ReplayFact label="Integrity" value={replay.data.integrity.valid ? "valid" : "failed"} valid={replay.data.integrity.valid} />
          </div>
          <div className="grid xl:grid-cols-2">
            <MemorySnapshotColumn title="At decision time" tone="replayed" items={replay.data.asOfMemory} />
            <MemorySnapshotColumn title="Current state" tone="live" items={replay.data.currentMemory} />
          </div>
          <ReplayDiffList diffs={replay.data.memoryDiffs} />
        </>
      ) : null}

      {replay.error ? <p className="border-t border-white/[0.07] px-5 py-4 text-sm text-destructive">{replay.error.message}</p> : null}
    </section>
  );
}

function LoadingReplayRow() {
  return (
    <div className="p-5">
      <div className="h-4 w-52 rounded bg-white/[0.06]" />
      <div className="mt-4 h-3 w-full max-w-4xl rounded bg-white/[0.04]" />
      <div className="mt-2 h-3 w-3/5 rounded bg-white/[0.04]" />
    </div>
  );
}

function ReplayMetric({ label, value, tone }: { label: string; value: number; tone: "resolved" | "conflict" | "neutral" | "replayed" }) {
  const toneClass = {
    resolved: "text-glassbox-resolved",
    conflict: "text-glassbox-conflict",
    neutral: "text-muted-foreground",
    replayed: "text-glassbox-replayed",
  }[tone];

  return (
    <div className="border-b border-white/[0.07] px-5 py-4 md:border-b-0 md:border-r md:last:border-r-0">
      <p className="gb-kicker">{label}</p>
      <p className={cn("mt-2 text-2xl font-semibold", toneClass)}>{value}</p>
    </div>
  );
}

function ReplayFact({ label, value, valid }: { label: string; value: string; valid?: boolean }) {
  return (
    <div className="border-b border-white/[0.07] px-5 py-4 md:border-b-0 md:border-r md:last:border-r-0">
      <p className="gb-kicker">{label}</p>
      <div className="mt-2 flex items-center gap-2">
        {typeof valid === "boolean" ? (
          <Badge className={valid ? "bg-glassbox-resolved text-background" : "bg-glassbox-conflict text-background"}>{value}</Badge>
        ) : (
          <p className="break-all font-mono text-xs">{value}</p>
        )}
      </div>
    </div>
  );
}

function ReplayDiffList({ diffs }: { diffs: MemoryDiff[] }) {
  return (
    <section className="border-t border-white/[0.07]">
      <div className="border-b border-white/[0.07] px-5 py-4">
        <h2 className="text-base font-medium">Evidence drift</h2>
      </div>
      <div className="divide-y divide-white/[0.07]">
        {sortedDiffs(diffs).map((diff) => (
          <div key={diff.id} className="flex items-center justify-between gap-3 px-5 py-4 text-sm">
            <div>
              <p className="font-mono text-xs">{diff.id.slice(0, 18)}</p>
              <p className="mt-1 text-xs text-muted-foreground">{diff.detail}</p>
            </div>
            <Badge className={diffBadgeClass(diff.changeType)}>
              {diffLabel(diff.changeType)}
            </Badge>
          </div>
        ))}
        {diffs.length === 0 ? <p className="px-5 py-4 text-sm text-muted-foreground">No memory drift recorded for this decision.</p> : null}
      </div>
    </section>
  );
}

function MemorySnapshotColumn({ title, tone, items }: { title: string; tone: "live" | "replayed"; items: MemorySnapshot[] }) {
  return (
    <section className={cn("border-b border-white/[0.07] xl:border-b-0 xl:border-r xl:last:border-r-0", tone === "live" ? "gb-live-frame" : "gb-replay-frame")}>
      <div className="border-b border-white/[0.07] px-5 py-4">
        <div className="flex items-center justify-between text-base">
          {title}
          <Badge className={tone === "live" ? "bg-glassbox-live text-background" : "bg-glassbox-replayed text-background"}>{tone}</Badge>
        </div>
      </div>
      <div className="divide-y divide-white/[0.07]">
        {items.length === 0 ? <p className="px-5 py-4 text-sm text-muted-foreground">No memory rows available for this snapshot.</p> : null}
        {items.map((item) => (
          <article key={`${title}-${item.id}`} className="px-5 py-4">
            <div className="mb-2 flex flex-wrap items-center gap-2">
              <Badge>{item.kind}</Badge>
              <Badge variant="secondary">{item.sourceOrRole}</Badge>
              <span className="font-mono text-xs text-muted-foreground">{item.id.slice(0, 12)}</span>
            </div>
            <p className="line-clamp-4 text-sm leading-6 text-muted-foreground">{item.content}</p>
          </article>
        ))}
      </div>
    </section>
  );
}

function summarizeDiffs(diffs: MemoryDiff[]) {
  return diffs.reduce(
    (summary, diff) => {
      const type = diff.changeType.toLowerCase();
      if (type === "unchanged") {
        summary.stable += 1;
      } else if (type === "new_now") {
        summary.newNow += 1;
      } else if (type.includes("missing") || type.includes("deleted")) {
        summary.missing += 1;
      } else {
        summary.changedContent += 1;
      }
      return summary;
    },
    { stable: 0, newNow: 0, missing: 0, changedContent: 0 }
  );
}

function sortedDiffs(diffs: MemoryDiff[]) {
  const rank = (changeType: string) => {
    const type = changeType.toLowerCase();
    if (type === "new_now") {
      return 0;
    }
    if (type.includes("missing") || type.includes("deleted")) {
      return 1;
    }
    if (type !== "unchanged") {
      return 2;
    }
    return 3;
  };
  return [...diffs].sort((left, right) => rank(left.changeType) - rank(right.changeType));
}

function diffLabel(changeType: string) {
  const type = changeType.toLowerCase();
  if (type === "new_now") {
    return "new since decision";
  }
  if (type === "unchanged") {
    return "stable";
  }
  if (type.includes("missing")) {
    return "missing now";
  }
  if (type.includes("changed")) {
    return "changed content";
  }
  return changeType.replaceAll("_", " ");
}

function diffBadgeClass(changeType: string) {
  const type = changeType.toLowerCase();
  if (type === "unchanged") {
    return "bg-glassbox-resolved text-background";
  }
  if (type === "new_now") {
    return "bg-glassbox-replayed text-background";
  }
  return "bg-glassbox-conflict text-background";
}
