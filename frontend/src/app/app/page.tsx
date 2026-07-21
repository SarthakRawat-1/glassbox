import Link from "next/link";
import { Activity, ArrowRight, Clock3, Database, FileJson, GitBranch, Server, ShieldCheck, SendToBack } from "lucide-react";
import { AdminPanel } from "@/components/admin/admin-panel";
import { AppShell } from "@/components/layout/app-shell";
import { Button } from "@/components/ui/button";

export default function AppOverviewPage() {
  return (
    <AppShell>
      <section className="space-y-8">
        <div className="border-b border-white/[0.07] pb-7">
          <p className="text-sm text-muted-foreground">Operational overview</p>
          <h1 className="mt-3 max-w-4xl text-3xl font-semibold leading-tight md:text-4xl">
            Audit-ready incident response, from live memory to replay.
          </h1>
          <p className="mt-3 max-w-2xl text-sm leading-6 text-muted-foreground">
            A single workspace for ingestion, hybrid retrieval, agent decisions, feedback, replay, and audit export.
          </p>
        </div>

        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-4">
          <OverviewMetric icon={Activity} label="Mode" value="Live memory" detail="Incident state updates as operators and the agent work." />
          <OverviewMetric icon={Clock3} label="Replay" value="Decision state" detail="Past answers can be reconstructed from their original context." />
          <OverviewMetric icon={ShieldCheck} label="Audit" value="Hash chain" detail="Decision integrity is verifiable across the export trail." />
          <OverviewMetric icon={Server} label="Backend" value="Spring Boot" detail="Java monolith with CockroachDB-backed memory and audit APIs." />
        </div>

        <div className="overflow-hidden rounded-xl border border-white/[0.07]">
          <div className="border-b border-white/[0.07] px-5 py-4">
            <h2 className="text-base font-medium">Workspace surfaces</h2>
            <p className="mt-1 text-sm text-muted-foreground">Move through the incident lifecycle without leaving the console.</p>
          </div>
          <OverviewLink href="/incidents" icon={GitBranch} title="Incident command" description="Open an incident, send operator messages, and inspect agent decisions on the timeline." />
          <OverviewLink href="/ingestion" icon={SendToBack} title="Ingestion center" description="Add runbooks, postmortems, GitHub docs, Statuspage incidents, and Slack exports." />
          <OverviewLink href="/memory" icon={Database} title="Memory explorer" description="Search hybrid memory and inspect metadata, source links, importance, and retrieval distance." />
          <OverviewLink href="/replay" icon={Clock3} title="Replay inspector" description="Compare decision-time memory against current memory and summarize evidence drift." />
          <OverviewLink href="/audit" icon={FileJson} title="Audit export" description="Verify the tamper-evident chain and export JSON or PDF audit evidence." />
        </div>

        <AdminPanel />
      </section>
    </AppShell>
  );
}

function OverviewMetric({
  icon: Icon,
  label,
  value,
  detail,
}: {
  icon: typeof Activity;
  label: string;
  value: string;
  detail: string;
}) {
  return (
    <div className="rounded-xl border border-white/[0.07] bg-white/[0.018] p-5 transition-colors hover:bg-white/[0.03]">
      <div className="mb-5 flex items-center justify-between gap-3">
        <p className="gb-kicker">{label}</p>
        <div className="flex size-8 items-center justify-center rounded-lg border border-glassbox-live/25 bg-glassbox-live/10">
          <Icon className="size-4 text-glassbox-live" />
        </div>
      </div>
      <p className="text-lg font-semibold">{value}</p>
      <p className="mt-2 text-sm leading-6 text-muted-foreground">{detail}</p>
    </div>
  );
}

function OverviewLink({
  href,
  icon: Icon,
  title,
  description,
}: {
  href: string;
  icon: typeof GitBranch;
  title: string;
  description: string;
}) {
  return (
    <div className="grid gap-4 border-b border-white/[0.07] px-5 py-5 last:border-b-0 md:grid-cols-[minmax(0,1fr)_auto] md:items-center">
      <div className="flex min-w-0 gap-4">
        <div className="mt-0.5 flex size-9 shrink-0 items-center justify-center rounded-lg border border-white/[0.08] bg-white/[0.025]">
          <Icon className="size-4 text-glassbox-live" />
        </div>
        <div className="min-w-0">
          <h3 className="text-base font-medium">{title}</h3>
          <p className="mt-1 max-w-2xl text-sm leading-6 text-muted-foreground">{description}</p>
        </div>
      </div>
      <Button
        asChild
        size="sm"
        className="bg-glassbox-live text-background hover:bg-glassbox-live/85"
      >
        <Link href={href}>
          Open
          <ArrowRight className="size-4" />
        </Link>
      </Button>
    </div>
  );
}
