"use client";

import { Check } from "lucide-react";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { useWorkspaceStore } from "@/lib/workspace-store";

export function StatusAlerts({ error }: { error?: Error | null }) {
  const notice = useWorkspaceStore((state) => state.notice);

  return (
    <>
      {error ? (
        <Alert variant="destructive">
          <AlertTitle>Request failed</AlertTitle>
          <AlertDescription>{error.message}</AlertDescription>
        </Alert>
      ) : null}
      {notice ? (
        <Alert>
          <Check className="size-4" />
          <AlertTitle>Updated</AlertTitle>
          <AlertDescription>{notice}</AlertDescription>
        </Alert>
      ) : null}
    </>
  );
}
