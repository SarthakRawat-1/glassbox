"use client";

import { useQuery } from "@tanstack/react-query";
import { ExternalLink, Loader2, Search } from "lucide-react";
import Link from "next/link";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { api, MemoryResponse } from "@/lib/api";
import { useWorkspaceStore } from "@/lib/workspace-store";

export function MemoryExplorer() {
  const currentUser = useWorkspaceStore((state) => state.currentUser);
  const memoryQuery = useWorkspaceStore((state) => state.memoryQuery);
  const setMemoryQuery = useWorkspaceStore((state) => state.setMemoryQuery);

  const memorySearch = useQuery({
    queryKey: ["memory", memoryQuery],
    queryFn: () => api.searchMemory(memoryQuery),
    enabled: false,
  });

  return (
    <section className="overflow-hidden rounded-xl border border-white/[0.07] bg-[#101318]">
      <div className="grid gap-3 border-b border-white/[0.07] bg-white/[0.018] p-5 md:grid-cols-[1fr_auto]">
        <Input
          value={memoryQuery}
          onChange={(event) => setMemoryQuery(event.target.value)}
          placeholder="Search service, symptom, mitigation, source, or incident phrase"
          className="h-11 border-white/[0.08] bg-[#151920]"
        />
        <Button
          onClick={() => memorySearch.refetch()}
          disabled={!currentUser || memorySearch.isFetching}
          className="h-11 bg-glassbox-live px-5 text-background hover:bg-glassbox-live/85"
        >
          {memorySearch.isFetching ? <Loader2 className="size-4 animate-spin" /> : <Search className="size-4" />}
          Search
        </Button>
      </div>

      {!memorySearch.data && !memorySearch.isFetching ? (
        <div className="px-5 py-12">
          <p className="text-base font-medium">Search replayable memory</p>
          <p className="mt-2 max-w-xl text-sm leading-6 text-muted-foreground">
            Query by service, symptom, mitigation, severity, or source. Results stay focused on the evidence needed to support an incident decision.
          </p>
        </div>
      ) : null}

      {memorySearch.isFetching ? (
        <div className="divide-y divide-white/[0.07]">
          <LoadingRow />
          <LoadingRow />
          <LoadingRow />
        </div>
      ) : null}

      {memorySearch.data && memorySearch.data.length > 0 ? (
        <div className="divide-y divide-white/[0.07]">
          {memorySearch.data.map((memory) => <MemoryResultCard key={memory.id} memory={memory} />)}
        </div>
      ) : null}

      {memorySearch.data?.length === 0 ? (
        <div className="px-5 py-10">
          <p className="text-base font-medium">No memory matched</p>
          <p className="mt-2 text-sm text-muted-foreground">Try a service name, symptom, severity, mitigation, or recent deployment phrase.</p>
        </div>
      ) : null}

      {memorySearch.error ? <p className="border-t border-white/[0.07] px-5 py-4 text-sm text-destructive">{memorySearch.error.message}</p> : null}
    </section>
  );
}

function LoadingRow() {
  return (
    <div className="p-5">
      <div className="h-4 w-44 rounded bg-white/[0.06]" />
      <div className="mt-4 h-3 w-full max-w-3xl rounded bg-white/[0.04]" />
      <div className="mt-2 h-3 w-2/3 rounded bg-white/[0.04]" />
    </div>
  );
}

function MemoryResultCard({ memory }: { memory: MemoryResponse }) {
  const metadata = parseMetadata(memory.metadata);
  const primaryMeta = [metadata.serviceName, metadata.severity].filter(Boolean);
  const qualityReasons = [
    metadata.hasMitigation ? "mitigation" : null,
    metadata.hasCustomerImpact ? "impact" : null,
    metadata.hasRootCause ? "root cause" : null,
  ].filter(Boolean);

  return (
    <article className="bg-[#101318] p-5 transition-colors hover:bg-white/[0.025]">
      <div className="mb-3 flex flex-wrap items-start justify-between gap-3">
        <div className="flex flex-wrap items-center gap-2">
          <Badge variant="secondary">{memory.source}</Badge>
          {memory.title ? <span className="text-sm font-medium">{memory.title}</span> : null}
          {primaryMeta.map((item) => (
            <Badge key={item} variant="outline">{item}</Badge>
          ))}
          {metadata.hasMitigation ? <Badge className="bg-glassbox-resolved text-background">mitigation</Badge> : null}
        </div>
        <span className="text-xs text-muted-foreground">Distance {memory.distance.toFixed(3)}</span>
      </div>
      <p className="line-clamp-4 text-sm leading-6 text-muted-foreground">{memory.content}</p>
      <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap gap-2 text-xs text-muted-foreground">
          <span>
            Quality {memory.importanceScore.toFixed(2)}
            {qualityReasons.length > 0 ? ` from ${qualityReasons.join(", ")}` : ""}
          </span>
          <span>
            Chunk {memory.chunkIndex + 1}
            {metadata.chunkCount ? ` of ${metadata.chunkCount}` : ""}
          </span>
        </div>
        {memory.sourceUrl ? (
          <Button asChild size="sm" variant="outline">
            <Link href={memory.sourceUrl} target="_blank" rel="noreferrer">
              <ExternalLink className="size-3.5" />
              Source
            </Link>
          </Button>
        ) : null}
      </div>
    </article>
  );
}

type MemoryMetadataSummary = {
  serviceName?: string;
  severity?: string;
  hasMitigation: boolean;
  hasCustomerImpact: boolean;
  hasRootCause: boolean;
  chunkCount?: number;
};

function parseMetadata(metadata: string): MemoryMetadataSummary {
  try {
    const parsed = JSON.parse(metadata);
    if (typeof parsed !== "object" || parsed === null) {
      return emptyMetadata();
    }
    const record = parsed as Record<string, unknown>;
    return {
      serviceName: stringValue(record.service_name),
      severity: severityValue(record.severity),
      hasMitigation: booleanValue(record.has_mitigation),
      hasCustomerImpact: booleanValue(record.has_customer_impact),
      hasRootCause: booleanValue(record.has_root_cause),
      chunkCount: numberValue(record.chunk_count),
    };
  } catch {
    return emptyMetadata();
  }
}

function emptyMetadata(): MemoryMetadataSummary {
  return {
    hasMitigation: false,
    hasCustomerImpact: false,
    hasRootCause: false,
  };
}

function severityValue(value: unknown) {
  if (typeof value === "string") {
    return value || undefined;
  }
  if (typeof value === "object" && value !== null && "value" in value) {
    return stringValue((value as { value?: unknown }).value);
  }
  return undefined;
}

function stringValue(value: unknown) {
  return typeof value === "string" && value.trim() ? value : undefined;
}

function booleanValue(value: unknown) {
  return value === true || value === "true";
}

function numberValue(value: unknown) {
  if (typeof value === "number" && Number.isFinite(value)) {
    return value;
  }
  if (typeof value === "string") {
    const parsed = Number(value);
    return Number.isFinite(parsed) ? parsed : undefined;
  }
  return undefined;
}
