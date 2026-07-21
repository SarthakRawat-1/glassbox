import { LucideIcon } from "lucide-react";

export function EmptyState({ icon: Icon, title, description }: { icon: LucideIcon; title: string; description: string }) {
  return (
    <div className="rounded-lg border border-dashed border-border/80 bg-muted/25 p-6">
      <div className="mb-4 grid size-10 place-items-center rounded-lg border border-border/80 bg-card">
        <Icon className="size-4 text-glassbox-live" />
      </div>
      <p className="text-sm font-medium">{title}</p>
      <p className="mt-2 text-sm leading-6 text-muted-foreground">{description}</p>
    </div>
  );
}
