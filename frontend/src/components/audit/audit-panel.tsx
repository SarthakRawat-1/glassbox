"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import { Download, FileJson, Loader2, ShieldCheck } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { api } from "@/lib/api";
import { useWorkspaceStore } from "@/lib/workspace-store";
import { cn } from "@/lib/utils";

export function AuditPanel() {
  const currentUser = useWorkspaceStore((state) => state.currentUser);
  const incidentId = useWorkspaceStore((state) => state.incidentId);
  const auditExport = useQuery({
    queryKey: ["audit", incidentId],
    queryFn: () => api.auditExport(incidentId),
    enabled: false,
  });

  const downloadPdf = useMutation({
    mutationFn: () => api.auditExportPdf(incidentId),
    onSuccess: (blob) => {
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = `glassbox-audit-${incidentId}.pdf`;
      link.click();
      URL.revokeObjectURL(url);
    },
  });

  const auditJson = auditExport.data ? JSON.stringify(auditExport.data, null, 2) : "";

  return (
    <section className="overflow-hidden rounded-xl border border-white/[0.07] bg-[#101318]">
      <div className="grid gap-4 border-b border-white/[0.07] bg-white/[0.018] p-5 xl:grid-cols-[minmax(0,1fr)_auto] xl:items-center">
        <div>
          <div className="flex items-center gap-2 text-sm text-muted-foreground">
            <ShieldCheck className="size-4 text-glassbox-replayed" />
            <span>Audit export</span>
          </div>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-muted-foreground">
            Load the current incident report, verify the decision hash chain, then export the same evidence as PDF when needed.
          </p>
        </div>
        <div className="flex flex-wrap gap-3">
          <Button
            onClick={() => auditExport.refetch()}
            disabled={!currentUser || !incidentId || auditExport.isFetching}
            className="bg-glassbox-live text-background hover:bg-glassbox-live/85"
          >
            {auditExport.isFetching ? <Loader2 className="size-4 animate-spin" /> : <FileJson className="size-4" />}
            Load audit export
          </Button>
          <Button variant="outline" onClick={() => downloadPdf.mutate()} disabled={!currentUser || !incidentId || downloadPdf.isPending}>
            {downloadPdf.isPending ? <Loader2 className="size-4 animate-spin" /> : <Download className="size-4" />}
            Download audit PDF
          </Button>
        </div>
      </div>

      {!auditExport.data && !auditExport.isFetching ? (
        <div className="px-5 py-12">
          <p className="text-base font-medium">No audit loaded</p>
          <p className="mt-2 max-w-xl text-sm leading-6 text-muted-foreground">
            Open an incident, generate at least one agent decision, then load the audit export to inspect the integrity chain.
          </p>
          {!incidentId ? (
            <p className="mt-5 text-sm text-muted-foreground">No active incident is selected in this workspace.</p>
          ) : (
            <p className="mt-5 font-mono text-xs text-muted-foreground">Incident {incidentId}</p>
          )}
        </div>
      ) : null}

      {auditExport.isFetching ? (
        <div className="divide-y divide-white/[0.07]">
          <LoadingAuditRow />
          <LoadingAuditRow />
          <LoadingAuditRow />
        </div>
      ) : null}

      {auditExport.data ? (
        <>
          <div className="grid border-b border-white/[0.07] md:grid-cols-4">
            <AuditMetric label="Report" value={auditExport.data.reportType} tone="replayed" />
            <AuditMetric label="Chain" value={auditExport.data.integrity.valid ? "valid" : "failed"} tone={auditExport.data.integrity.valid ? "resolved" : "conflict"} />
            <AuditMetric label="Rows" value={String(auditExport.data.integrity.decisionCount)} />
            <AuditMetric label="Head" value={auditExport.data.integrity.chainHead.slice(0, 16)} tone="replayed" mono />
          </div>

          <div className="border-b border-white/[0.07]">
            <div className="border-b border-white/[0.07] px-5 py-4">
              <h2 className="text-base font-medium">Integrity chain</h2>
            </div>
            <div className="overflow-x-auto">
              <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>#</TableHead>
                  <TableHead>Decision</TableHead>
                  <TableHead>Previous</TableHead>
                  <TableHead>Hash</TableHead>
                  <TableHead>Status</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {auditExport.data.integrity.decisions.map((decision) => (
                  <TableRow key={decision.decisionId}>
                    <TableCell className="font-mono text-xs">{decision.chainPosition}</TableCell>
                    <TableCell className="font-mono text-xs">{decision.decisionId.slice(0, 12)}</TableCell>
                    <TableCell className="font-mono text-xs">{decision.previousHash?.slice(0, 10) ?? "root"}</TableCell>
                    <TableCell className="font-mono text-xs">{decision.decisionHash?.slice(0, 10) ?? "missing"}</TableCell>
                    <TableCell>
                      <Badge className={decision.valid ? "bg-glassbox-resolved text-background" : "bg-glassbox-conflict text-background"}>
                        {decision.valid ? "valid" : "failed"}
                      </Badge>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
              </Table>
            </div>
          </div>

          <div>
            <div className="border-b border-white/[0.07] px-5 py-4">
              <h2 className="text-base font-medium">Raw export</h2>
            </div>
            <pre className="max-h-[360px] overflow-auto bg-[#0b0d11] p-5 font-mono text-xs leading-5 text-muted-foreground">
              {auditJson}
            </pre>
          </div>
        </>
      ) : null}

      {auditExport.error ? <p className="border-t border-white/[0.07] px-5 py-4 text-sm text-destructive">{auditExport.error.message}</p> : null}
      {downloadPdf.error ? <p className="border-t border-white/[0.07] px-5 py-4 text-sm text-destructive">{downloadPdf.error.message}</p> : null}
    </section>
  );
}

function LoadingAuditRow() {
  return (
    <div className="p-5">
      <div className="h-4 w-48 rounded bg-white/[0.06]" />
      <div className="mt-4 h-3 w-full max-w-4xl rounded bg-white/[0.04]" />
      <div className="mt-2 h-3 w-2/3 rounded bg-white/[0.04]" />
    </div>
  );
}

function AuditMetric({
  label,
  value,
  tone = "neutral",
  mono = false,
}: {
  label: string;
  value: string;
  tone?: "neutral" | "resolved" | "conflict" | "replayed";
  mono?: boolean;
}) {
  const toneClass = {
    neutral: "text-foreground",
    resolved: "text-glassbox-resolved",
    conflict: "text-glassbox-conflict",
    replayed: "text-glassbox-replayed",
  }[tone];

  return (
    <div className="border-b border-white/[0.07] px-5 py-4 md:border-b-0 md:border-r md:last:border-r-0">
      <p className="gb-kicker">{label}</p>
      <p className={cn("mt-2 break-all text-sm font-semibold", mono && "font-mono text-xs", toneClass)}>{value}</p>
    </div>
  );
}
