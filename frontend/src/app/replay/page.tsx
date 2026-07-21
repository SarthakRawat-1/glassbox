import { Clock3 } from "lucide-react";
import { AppShell } from "@/components/layout/app-shell";
import { PageHeader } from "@/components/layout/page-header";
import { ReplayPanel } from "@/components/replay/replay-panel";

export default function ReplayPage() {
  return (
    <AppShell>
      <PageHeader
        icon={Clock3}
        eyebrow="Replay"
        title="Reconstruct the decision from the memory state that existed then."
        description="Blue marks decision-time reconstruction. Amber marks current memory. Drift becomes a reviewable artifact."
      />
      <ReplayPanel />
    </AppShell>
  );
}
