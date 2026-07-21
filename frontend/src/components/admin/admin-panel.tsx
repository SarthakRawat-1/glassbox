"use client";

import { useMutation } from "@tanstack/react-query";
import { Archive, Loader2 } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { api } from "@/lib/api";
import { useWorkspaceStore } from "@/lib/workspace-store";

export function AdminPanel() {
  const currentUser = useWorkspaceStore((state) => state.currentUser);
  const setNotice = useWorkspaceStore((state) => state.setNotice);
  const isAdmin = currentUser?.role === "ADMIN";

  const consolidate = useMutation({
    mutationFn: api.consolidate,
    onSuccess: (result) => setNotice(`Consolidated ${result.incidentsConsolidated} incidents into ${result.memoriesCreated} memories`),
  });

  return (
    <div className="flex flex-col gap-3 border-y border-white/[0.07] py-4 md:flex-row md:items-center md:justify-between">
      <div>
        <div className="flex flex-wrap items-center gap-2">
          <p className="text-sm font-medium">Admin maintenance</p>
          {consolidate.data ? (
            <Badge className={consolidate.data.memoriesCreated > 0 ? "bg-glassbox-resolved text-background" : "bg-muted text-foreground"}>
              {consolidate.data.memoriesCreated > 0 ? "consolidated" : "nothing eligible"}
            </Badge>
          ) : null}
        </div>
        <p className="mt-1 text-sm text-muted-foreground">
          {isAdmin ? "Consolidate inactive working memory into durable semantic memory." : "Consolidation requires an ADMIN account."}
        </p>
        {consolidate.data ? (
          <p className="mt-2 text-sm text-muted-foreground">
            {consolidate.data.memoriesCreated > 0
              ? `Created ${consolidate.data.memoriesCreated} long-term memories from ${consolidate.data.incidentsConsolidated} inactive incidents.`
              : "No inactive incidents were old enough to consolidate yet. Lower CONSOLIDATION_INACTIVE_HOURS or wait for the incident to become inactive."}
          </p>
        ) : null}
        {consolidate.error ? <p className="mt-1 text-xs text-destructive">{consolidate.error.message}</p> : null}
      </div>
      <Button
        onClick={() => consolidate.mutate()}
        disabled={!isAdmin || consolidate.isPending}
        className="bg-glassbox-live text-background hover:bg-glassbox-live/85"
      >
        {consolidate.isPending ? <Loader2 className="size-4 animate-spin" /> : <Archive className="size-4" />}
        Consolidate memory
      </Button>
    </div>
  );
}
