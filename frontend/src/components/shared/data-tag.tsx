import { cn } from "@/lib/utils";

export function DataTag({
  label,
  value,
  tone = "neutral",
}: {
  label: string;
  value: string;
  tone?: "live" | "replayed" | "resolved" | "conflict" | "neutral";
}) {
  return (
    <div
      className={cn(
        "bg-card/60 p-4",
        tone === "live" && "border-glassbox-live/45",
        tone === "replayed" && "border-glassbox-replayed/45",
        tone === "resolved" && "border-glassbox-resolved/45",
        tone === "conflict" && "border-glassbox-conflict/45"
      )}
    >
      <p className="gb-kicker">{label}</p>
      <p className="gb-data mt-1 break-words">{value}</p>
    </div>
  );
}
