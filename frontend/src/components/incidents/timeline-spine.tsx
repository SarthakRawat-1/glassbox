import { ReactNode } from "react";
import { cn } from "@/lib/utils";

type TimelineTone = "live" | "replayed" | "neutral" | "resolved" | "conflict";

const toneClasses: Record<TimelineTone, string> = {
  live: "border-glassbox-live bg-glassbox-live text-background",
  replayed: "border-glassbox-replayed bg-glassbox-replayed text-background",
  neutral: "border-border bg-muted text-foreground",
  resolved: "border-glassbox-resolved bg-glassbox-resolved text-background",
  conflict: "border-glassbox-conflict bg-glassbox-conflict text-background",
};

const railClasses: Record<TimelineTone, string> = {
  live: "border-glassbox-live/55",
  replayed: "border-glassbox-replayed/55",
  neutral: "border-border",
  resolved: "border-glassbox-resolved/55",
  conflict: "border-glassbox-conflict/55",
};

export function TimelineSpine({ children }: { children: ReactNode }) {
  return <div className="space-y-4">{children}</div>;
}

export function SpineNode({
  timestamp,
  label,
  tone = "neutral",
  marker = "dot",
  children,
  active = false,
}: {
  timestamp: string;
  label: string;
  tone?: TimelineTone;
  marker?: "dot" | "ring" | "diamond";
  children: ReactNode;
  active?: boolean;
}) {
  return (
    <div className={cn("grid grid-cols-[4.75rem_1.75rem_1fr] gap-3", active && "motion-safe:animate-[gb-pulse_900ms_ease-out_1]")}>
      <div className="pt-1.5 text-right font-mono text-[0.68rem] uppercase tracking-[0.1em] text-muted-foreground">
        {timestamp}
      </div>
      <div className="relative flex justify-center">
        <div className={cn("absolute bottom-0 top-0 border-l-2", railClasses[tone])} />
        <div
          className={cn(
            "relative z-10 mt-1 size-4 border-2",
            marker === "diamond" ? "rotate-45 rounded-[2px]" : "rounded-full",
            marker === "ring" && "bg-card",
            toneClasses[tone]
          )}
        />
      </div>
      <section className="border-b border-white/[0.06] pb-7 pt-1">
        <div className="mb-3 flex items-center gap-2">
          <span className="gb-kicker">{label}</span>
        </div>
        {children}
      </section>
    </div>
  );
}
