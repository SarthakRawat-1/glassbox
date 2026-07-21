"use client";

import { useMutation } from "@tanstack/react-query";
import { Database, Loader2, SendToBack } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { api } from "@/lib/api";
import { findIngestionSource, ingestionSources, IngestionSourceKey } from "@/lib/ingestion-sources";
import { useWorkspaceStore } from "@/lib/workspace-store";

export function IngestionCenter() {
  const currentUser = useWorkspaceStore((state) => state.currentUser);
  const ingestSource = useWorkspaceStore((state) => state.ingestSource);
  const ingestContent = useWorkspaceStore((state) => state.ingestContent);
  const ingestRepository = useWorkspaceStore((state) => state.ingestRepository);
  const ingestUrl = useWorkspaceStore((state) => state.ingestUrl);
  const ingestPath = useWorkspaceStore((state) => state.ingestPath);
  const setIngestSource = useWorkspaceStore((state) => state.setIngestSource);
  const setIngestContent = useWorkspaceStore((state) => state.setIngestContent);
  const setIngestRepository = useWorkspaceStore((state) => state.setIngestRepository);
  const setIngestUrl = useWorkspaceStore((state) => state.setIngestUrl);
  const setIngestPath = useWorkspaceStore((state) => state.setIngestPath);
  const setNotice = useWorkspaceStore((state) => state.setNotice);
  const source = findIngestionSource(ingestSource);
  const validation = validateIngestion(source.key, ingestContent, ingestRepository, ingestUrl, ingestPath);

  const ingestMemory = useMutation({
    mutationFn: () => api.ingestMemory(ingestSource, ingestContent, 1, ingestRepository, ingestUrl, ingestPath),
    onSuccess: (memories) => setNotice(`Stored ${memories.length} memory row${memories.length === 1 ? "" : "s"}`),
  });

  return (
    <section className="grid overflow-hidden rounded-xl border border-white/[0.07] bg-[#101318] xl:grid-cols-[minmax(0,1fr)_340px]">
      <div className="min-w-0">
        <div className="flex flex-col gap-4 border-b border-white/[0.07] bg-white/[0.018] p-5 lg:flex-row lg:items-start lg:justify-between">
          <div className="flex max-w-3xl items-start gap-3">
            <div className="flex size-9 shrink-0 items-center justify-center rounded-lg border border-white/[0.08] bg-[#151920]">
              <SendToBack className="size-4 text-glassbox-live" />
            </div>
            <div>
              <p className="text-sm font-medium">Ingestion center</p>
              <p className="mt-1 text-sm leading-6 text-muted-foreground">{source.help}</p>
            </div>
          </div>
          <Select value={ingestSource} onValueChange={(value) => {
            const next = findIngestionSource(value);
            setIngestSource(next.key, next.placeholder);
          }}>
            <SelectTrigger className="h-11 w-full shrink-0 border-glassbox-live/45 bg-[#151920] lg:w-[220px]"><SelectValue /></SelectTrigger>
            <SelectContent>
              {ingestionSources.map((item) => (
                <SelectItem key={item.key} value={item.key}>{item.label}</SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>

        <div className="space-y-5 p-5">
          <div className="grid gap-3 md:grid-cols-3">
            {source.needsRepository ? (
              <Field label="Repository">
                <Input value={ingestRepository} onChange={(event) => setIngestRepository(event.target.value)} placeholder="owner/repo" />
              </Field>
            ) : null}
            {source.needsPath ? (
              <Field label="Path">
                <Input value={ingestPath} onChange={(event) => setIngestPath(event.target.value)} placeholder="docs or runbooks/path.md" />
              </Field>
            ) : null}
            {source.needsUrl ? (
              <Field label="Source URL">
                <Input value={ingestUrl} onChange={(event) => setIngestUrl(event.target.value)} placeholder="https://example.com" />
              </Field>
            ) : null}
          </div>

          <div>
            <div className="mb-2 flex items-center justify-between gap-3">
              <p className="gb-kicker">{source.label}</p>
              <p className="text-xs text-muted-foreground">{ingestContent.length.toLocaleString()} characters</p>
            </div>
            <Textarea
              className="min-h-[430px] resize-y border-white/[0.08] bg-[#151920] text-base leading-7"
              value={source.needsContent ? ingestContent : ""}
              onChange={(event) => setIngestContent(event.target.value)}
              placeholder={source.placeholder}
              disabled={!source.needsContent}
            />
            {!source.needsContent ? (
              <p className="mt-2 text-sm text-muted-foreground">
                This source is fetched from the repository or URL fields above; pasted content is ignored.
              </p>
            ) : null}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-white/[0.07] pt-4">
            <div className="flex flex-wrap gap-2">
              {validation.errors.map((error) => (
                <Badge key={error} className="bg-glassbox-conflict text-background">{error}</Badge>
              ))}
              {validation.warnings.map((warning) => (
                <Badge key={warning} variant="outline">{warning}</Badge>
              ))}
              {!validation.errors.length ? <Badge className="bg-glassbox-resolved text-background">ready</Badge> : null}
            </div>
            <Button
              onClick={() => ingestMemory.mutate()}
              disabled={!currentUser || ingestMemory.isPending || validation.errors.length > 0}
              className="bg-glassbox-live text-background hover:bg-glassbox-live/85"
            >
              {ingestMemory.isPending ? <Loader2 className="size-4 animate-spin" /> : <Database className="size-4" />}
              Ingest memory
            </Button>
          </div>
          {ingestMemory.error ? <p className="text-sm text-destructive">{ingestMemory.error.message}</p> : null}
        </div>
      </div>

      <IngestionPreview
        source={source.label}
        content={source.needsContent ? ingestContent : ""}
        repository={ingestRepository}
        url={ingestUrl}
        path={ingestPath}
        showRepository={Boolean(source.needsRepository)}
        showPath={Boolean(source.needsPath)}
        showUrl={Boolean(source.needsUrl)}
      />
    </section>
  );
}

function Field({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <label className="block space-y-2">
      <span className="gb-kicker">{label}</span>
      <div className="[&_input]:border-white/[0.08] [&_input]:bg-[#151920]">{children}</div>
    </label>
  );
}

function IngestionPreview({
  source,
  content,
  repository,
  url,
  path,
  showRepository,
  showPath,
  showUrl,
}: {
  source: string;
  content: string;
  repository: string;
  url: string;
  path: string;
  showRepository: boolean;
  showPath: boolean;
  showUrl: boolean;
}) {
  const characterCount = normalizeForChunkEstimate(content).length;
  const estimatedChunks = estimateChunkCount(content);
  const rows: Array<[string, string]> = [
    ["Source", source],
  ];
  if (content.trim()) {
    rows.push(["Estimated chunks", String(estimatedChunks)], ["Characters", String(characterCount)]);
  } else {
    rows.push(["Payload", "Fetched by backend"]);
  }
  if (showRepository && repository) {
    rows.push(["Repository", repository]);
  }
  if (showPath && path) {
    rows.push(["Path", path]);
  }
  if (showUrl && url) {
    rows.push(["URL", url]);
  }

  return (
    <aside className="border-t border-white/[0.07] bg-white/[0.012] xl:border-l xl:border-t-0">
      <div className="border-b border-white/[0.07] px-5 py-4">
        <h2 className="text-base font-medium">Preview</h2>
        <p className="mt-1 text-sm text-muted-foreground">Payload shape before it becomes memory.</p>
      </div>
      <div className="divide-y divide-white/[0.07]">
        {rows.map(([label, value]) => (
          <div key={label} className="px-5 py-4">
            <p className="gb-kicker">{label}</p>
            <p className="mt-2 break-words text-sm">{value}</p>
          </div>
        ))}
        <div className="px-5 py-4">
          <p className="gb-kicker">Stored preview</p>
          <p className="mt-2 line-clamp-9 text-sm leading-6 text-muted-foreground">
            {content || "Paste content to preview the memory payload."}
          </p>
        </div>
      </div>
    </aside>
  );
}

function estimateChunkCount(content: string) {
  const normalized = normalizeForChunkEstimate(content);
  if (normalized.length <= 1800) {
    return 1;
  }
  const sections = normalized.split(/\n\s*\n|(?=^#{1,3}\s+)|(?=^[A-Z][A-Za-z ]{2,40}:\s*$)/m).filter((section) => section.trim());
  let chunks = 0;
  let currentLength = 0;
  for (const rawSection of sections) {
    const sectionLength = rawSection.trim().length;
    if (sectionLength > 1800) {
      if (currentLength > 0) {
        chunks += 1;
        currentLength = 0;
      }
      chunks += Math.max(1, Math.ceil(sectionLength / 1200));
    } else if (currentLength + sectionLength + 2 > 1200) {
      chunks += 1;
      currentLength = sectionLength;
    } else {
      currentLength += (currentLength > 0 ? 2 : 0) + sectionLength;
    }
  }
  if (currentLength > 0) {
    chunks += 1;
  }
  return Math.max(1, chunks);
}

function normalizeForChunkEstimate(content: string) {
  return content.replace(/\r\n/g, "\n").replace(/[ \t]+/g, " ").trim();
}

function validateIngestion(source: IngestionSourceKey, content: string, repository: string, url: string, path: string) {
  const errors: string[] = [];
  const warnings: string[] = [];
  const sourceConfig = findIngestionSource(source);

  if (sourceConfig.needsContent && !content.trim()) {
    errors.push("content required");
  }
  if (sourceConfig.needsRepository && !repository.trim()) {
    errors.push("repository required");
  }
  if (sourceConfig.needsPath && !path.trim()) {
    errors.push("path required");
  }
  if (sourceConfig.needsUrl && url && !/^https?:\/\//i.test(url)) {
    errors.push("valid URL required");
  }
  if (sourceConfig.needsContent && content.trim().split(/\s+/).length < 12) {
    warnings.push("short memory");
  }
  return { errors, warnings };
}
