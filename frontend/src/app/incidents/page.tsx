import { GitBranch } from "lucide-react";
import { IncidentConsole } from "@/components/incidents/incident-console";
import { IncidentPanel } from "@/components/incidents/incident-panel";
import { AppShell } from "@/components/layout/app-shell";
import { PageHeader } from "@/components/layout/page-header";

export default function IncidentsPage() {
  return (
    <AppShell>
      <PageHeader
        icon={GitBranch}
        eyebrow="Incident command"
        title="Every turn, decision, and replay anchor in one timeline."
        description="Run the live incident from the same surface that later explains what happened. Engineer messages and agent decisions are loaded from backend history."
      />
      <div className="space-y-6">
        <IncidentPanel />
        <IncidentConsole />
      </div>
    </AppShell>
  );
}
