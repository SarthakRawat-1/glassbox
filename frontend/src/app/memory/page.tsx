import { Database } from "lucide-react";
import { AppShell } from "@/components/layout/app-shell";
import { PageHeader } from "@/components/layout/page-header";
import { MemoryExplorer } from "@/components/memory/memory-explorer";

export default function MemoryPage() {
  return (
    <AppShell>
      <PageHeader
        icon={Database}
        eyebrow="Memory explorer"
        title="Search the evidence layer, not just embeddings."
        description="Inspect source, metadata, importance, links, and distance so retrieval feels auditable instead of magical."
      />
      <MemoryExplorer />
    </AppShell>
  );
}
