import { SendToBack } from "lucide-react";
import { IngestionCenter } from "@/components/ingestion/ingestion-center";
import { AppShell } from "@/components/layout/app-shell";
import { PageHeader } from "@/components/layout/page-header";
import { StatusAlerts } from "@/components/shared/status-alerts";

export default function IngestionPage() {
  return (
    <AppShell>
      <PageHeader
        icon={SendToBack}
        eyebrow="Ingestion"
        title="Turn operational exhaust into durable incident memory."
        description="Paste runbooks, Statuspage updates, Slack exports, GitHub issues, and postmortems with validation before anything enters retrieval."
      />
      <div className="mb-5">
        <StatusAlerts />
      </div>
      <IngestionCenter />
    </AppShell>
  );
}
