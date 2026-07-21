import { AlertTriangle, CheckCircle2, ShieldAlert } from "lucide-react";
import { AgentDecisionResponse, MemoryScoreTraceResponse } from "@/lib/api";
import { Badge } from "@/components/ui/badge";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";

export function DecisionCard({ decision }: { decision: AgentDecisionResponse }) {
  return (
    <div className="mt-4 overflow-hidden rounded-xl border border-glassbox-live/25 bg-[color-mix(in_srgb,var(--gb-live)_5%,var(--gb-surface))]">
      <div className="border-b border-glassbox-live/25 bg-glassbox-live/10 p-4">
        <div className="flex flex-wrap items-center gap-2">
          <Badge className="bg-glassbox-live text-background">{decision.decision.actionType}</Badge>
          <Badge variant="secondary">{decision.decision.severityAssessment}</Badge>
          <Badge variant="outline" className="font-mono">{Math.round(decision.decision.confidence * 100)}% confidence</Badge>
          {decision.decision.escalation.needed ? (
            <Badge className="bg-glassbox-conflict text-background">
              <ShieldAlert className="size-3" />
              escalate
            </Badge>
          ) : (
            <Badge className="bg-glassbox-resolved text-background">
              <CheckCircle2 className="size-3" />
              contained
            </Badge>
          )}
        </div>
        <p className="mt-3 text-sm leading-6">{decision.decision.summary}</p>
      </div>

      <div className="space-y-4 p-4">
        <div className="rounded-md border border-border/80 bg-card p-3">
          <p className="gb-kicker mb-1">Recommended action</p>
          <p className="text-sm text-muted-foreground">{decision.decision.recommendedAction}</p>
        </div>

        <div className="grid gap-3 md:grid-cols-2">
          <MiniList title="Likely services" items={decision.decision.likelyServices} />
          <MiniList title="Next checks" items={decision.decision.nextChecks} />
          <MiniList title="Risks" items={decision.decision.risks} empty="No specific risk flagged." />
          <MiniList title="Missing information" items={decision.decision.missingInformation} empty="No blocking gap flagged." />
        </div>

        {decision.decision.evidence.length ? (
          <div className="space-y-2">
            <p className="gb-kicker">Evidence used</p>
            {decision.decision.evidence.map((item) => (
              <div key={item.memoryId} className="rounded-md border border-border/80 bg-card p-3 text-xs">
                <div className="mb-2 flex flex-wrap items-center gap-2">
                  <Badge variant="secondary">{item.source}</Badge>
                  {item.title ? <span className="text-muted-foreground">{item.title}</span> : null}
                  <span className="font-mono text-muted-foreground">{item.memoryId.slice(0, 12)}</span>
                </div>
                <p className="leading-5">{item.whyRelevant}</p>
              </div>
            ))}
          </div>
        ) : null}

        {decision.retrievalTrace.length ? <RetrievalTrace traces={decision.retrievalTrace} /> : null}
      </div>
    </div>
  );
}

function MiniList({ title, items, empty }: { title: string; items: string[]; empty?: string }) {
  return (
    <div className="rounded-md border border-border/80 bg-card p-3">
      <p className="gb-kicker mb-2">{title}</p>
      {items.length ? (
        <ul className="space-y-1.5 text-xs leading-5">
          {items.map((item) => (
            <li key={item}>{item}</li>
          ))}
        </ul>
      ) : (
        <p className="text-xs text-muted-foreground">{empty ?? "None"}</p>
      )}
    </div>
  );
}

function RetrievalTrace({ traces }: { traces: MemoryScoreTraceResponse[] }) {
  return (
    <div className="space-y-2">
      <div className="flex items-center gap-2">
        <AlertTriangle className="size-3.5 text-glassbox-live" />
        <p className="gb-kicker">Hybrid retrieval score trace</p>
      </div>
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Memory</TableHead>
            <TableHead>Vector</TableHead>
            <TableHead>Text</TableHead>
            <TableHead>Trigram</TableHead>
            <TableHead>Boosts</TableHead>
            <TableHead>Final</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {traces.map((trace) => (
            <TableRow key={trace.memoryId}>
              <TableCell className="font-mono text-xs">{trace.memoryId.slice(0, 10)}</TableCell>
              <ScoreCell value={trace.vectorScore} />
              <ScoreCell value={trace.textScore} />
              <ScoreCell value={trace.trigramScore} />
              <TableCell className="font-mono text-xs">
                +{(trace.sourceBoost + trace.recencyBoost + trace.importanceBoost).toFixed(2)}
              </TableCell>
              <TableCell className="font-mono text-xs text-glassbox-live">{trace.finalScore.toFixed(2)}</TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  );
}

function ScoreCell({ value }: { value: number }) {
  const width = Math.max(4, Math.min(100, value * 100));
  return (
    <TableCell>
      <div className="flex min-w-24 items-center gap-2">
        <div className="h-1.5 flex-1 rounded-full bg-muted">
          <div className="h-full rounded-full bg-glassbox-live" style={{ width: `${width}%` }} />
        </div>
        <span className="w-10 text-right font-mono text-xs">{value.toFixed(2)}</span>
      </div>
    </TableCell>
  );
}
