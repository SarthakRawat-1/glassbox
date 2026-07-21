import { FileJson } from "lucide-react";
import { AuditPanel } from "@/components/audit/audit-panel";
import { AppShell } from "@/components/layout/app-shell";
import { PageHeader } from "@/components/layout/page-header";

export default function AuditPage() {
  return (
    <AppShell>
      <PageHeader
        icon={FileJson}
        eyebrow="Audit"
        title="Export the chain of evidence behind every agent decision."
        description="Verify hash linkage, actor metadata, decision payloads, and exportable reports from the same incident state."
      />
      <AuditPanel />
    </AppShell>
  );
}
