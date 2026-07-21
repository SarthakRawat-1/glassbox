"use client";

import { useMutation } from "@tanstack/react-query";
import { Loader2, Play } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { api } from "@/lib/api";
import { useWorkspaceStore } from "@/lib/workspace-store";

export function IncidentPanel() {
  const currentUser = useWorkspaceStore((state) => state.currentUser);
  const incidentTitle = useWorkspaceStore((state) => state.incidentTitle);
  const incidentId = useWorkspaceStore((state) => state.incidentId);
  const setIncidentTitle = useWorkspaceStore((state) => state.setIncidentTitle);
  const setIncidentId = useWorkspaceStore((state) => state.setIncidentId);
  const clearChat = useWorkspaceStore((state) => state.clearChat);
  const setNotice = useWorkspaceStore((state) => state.setNotice);

  const createIncident = useMutation({
    mutationFn: () => api.createIncident(incidentTitle),
    onSuccess: (incident) => {
      setIncidentId(incident.incidentId);
      clearChat();
      setNotice(`Opened incident ${incident.incidentId}`);
    },
  });

  return (
    <section className="overflow-hidden rounded-xl border border-white/[0.07] bg-[#101318]">
      <div className="grid gap-4 bg-white/[0.018] p-5 lg:grid-cols-[minmax(190px,0.45fr)_minmax(320px,1fr)_auto] lg:items-center">
        <div className="min-w-0">
          <p className="text-sm font-medium">Open incident</p>
          <p className="mt-1 text-sm leading-6 text-muted-foreground">Create a live timeline before sending agent messages.</p>
        </div>
        <Input
          value={incidentTitle}
          onChange={(event) => setIncidentTitle(event.target.value)}
          className="h-11 min-w-0 border-white/[0.08] bg-[#151920]"
        />
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center lg:justify-end">
          <Button
            className="bg-glassbox-live text-background hover:bg-glassbox-live/85 sm:w-auto"
            onClick={() => createIncident.mutate()}
            disabled={!currentUser || createIncident.isPending}
          >
            {createIncident.isPending ? <Loader2 className="size-4 animate-spin" /> : <Play className="size-4" />}
            Open incident
          </Button>
          <div className="min-w-0 text-sm">
            <span className="text-muted-foreground">Incident </span>
            <span className="font-mono text-xs text-foreground">{incidentId || "none"}</span>
          </div>
        </div>
      </div>
    </section>
  );
}
