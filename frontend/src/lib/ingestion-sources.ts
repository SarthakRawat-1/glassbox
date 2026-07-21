export type IngestionSourceKey =
  | "postmortem"
  | "github_issue"
  | "github_runbook"
  | "statuspage_incident"
  | "slack_export"
  | "runbook"
  | "past_incident";

export type IngestionSource = {
  key: IngestionSourceKey;
  label: string;
  help: string;
  placeholder: string;
  needsRepository?: boolean;
  needsPath?: boolean;
  needsUrl?: boolean;
  needsContent?: boolean;
};

export const ingestionSources: IngestionSource[] = [
  {
    key: "postmortem",
    label: "Postmortem",
    help: "Paste a postmortem or provide a URL. Glassbox extracts services, severity, mitigations, and follow-up signals.",
    placeholder: "Summary, impact, root cause, resolution, follow-ups...",
    needsUrl: true,
    needsContent: false,
  },
  {
    key: "github_issue",
    label: "GitHub issue",
    help: "Provide owner/repo plus issue text or URL. The backend enriches issue title, body, and resolution comment.",
    placeholder: "Issue URL or copied issue body with resolution comments...",
    needsRepository: true,
    needsContent: false,
  },
  {
    key: "github_runbook",
    label: "GitHub runbook/docs",
    help: "Point at a repository path or paste docs. Best for high-signal operational memory.",
    placeholder: "Runbook steps, escalation rules, known failure modes...",
    needsRepository: true,
    needsPath: true,
    needsContent: false,
  },
  {
    key: "statuspage_incident",
    label: "Statuspage incident",
    help: "Paste Statuspage incident JSON/text or URL. Updates become time-aware incident memory.",
    placeholder: "Investigating, identified, monitoring, resolved updates...",
    needsUrl: true,
    needsContent: false,
  },
  {
    key: "slack_export",
    label: "Slack export",
    help: "Paste exported Slack JSON/text. The parser preserves author, time, and message context where available.",
    placeholder: "[{\"user\":\"U123\",\"ts\":\"...\",\"text\":\"checkout latency spiking\"}]",
    needsContent: true,
  },
  {
    key: "runbook",
    label: "Runbook",
    help: "Paste trusted internal response guidance.",
    placeholder: "If checkout latency rises after deploy, compare gateway timeout rates...",
    needsContent: true,
  },
  {
    key: "past_incident",
    label: "Past incident",
    help: "Paste a historical incident narrative for replayable lessons.",
    placeholder: "Incident symptoms, action taken, outcome, what changed...",
    needsContent: true,
  },
];

export const defaultIngestionSource = ingestionSources.find((source) => source.key === "runbook") ?? ingestionSources[0];

export function findIngestionSource(key: string) {
  return ingestionSources.find((source) => source.key === key) ?? defaultIngestionSource;
}
