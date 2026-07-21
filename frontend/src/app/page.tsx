import Link from "next/link";
import { ArrowRight, Clock3, Database, GitBranch } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";

export default function Home() {
  return (
    <main className="min-h-screen overflow-hidden bg-background text-foreground">
      <header className="border-b border-white/[0.055] bg-background/95 backdrop-blur">
        <div className="mx-auto grid h-[100px] max-w-[1500px] grid-cols-[1fr_auto_1fr] items-center px-8">
          <Link href="/" className="flex items-center gap-3 justify-self-start">
            <img
              src="/glassbox-mark.png"
              alt="Glassbox"
              className="size-11 rounded-xl object-cover"
            />
            <span className="text-[1.35rem] font-semibold tracking-[-0.01em]">Glassbox</span>
          </Link>
          <nav className="hidden items-center gap-9 justify-self-center text-[0.95rem] text-muted-foreground md:flex">
            <Link className="transition-colors hover:text-foreground" href="/app">Product</Link>
            <Link className="transition-colors hover:text-foreground" href="/ingestion">Sources</Link>
            <Link className="transition-colors hover:text-foreground" href="/memory">Memory</Link>
            <Link className="transition-colors hover:text-foreground" href="/replay">Replay</Link>
            <Link className="transition-colors hover:text-foreground" href="/audit">Audit</Link>
          </nav>
          <div className="flex items-center gap-3 justify-self-end">
            <Button asChild variant="ghost" className="hidden text-muted-foreground hover:bg-transparent hover:text-foreground md:inline-flex">
              <Link href="/login">Log in</Link>
            </Button>
            <div className="hidden h-5 w-px bg-white/[0.12] md:block" />
            <Button asChild className="h-12 rounded-full bg-foreground px-7 text-base text-background hover:bg-foreground/90">
              <Link href="/app">Open app</Link>
            </Button>
          </div>
        </div>
      </header>

      <section className="relative mx-auto max-w-[1500px] px-8 pb-20 pt-28 md:min-h-[calc(100vh-100px)] md:pt-36">
        <div className="max-w-[1280px]">
          <Badge className="gb-hero-enter mb-8 rounded-full bg-white/[0.035] px-4 py-1.5 text-glassbox-live ring-1 ring-glassbox-live/25">FOR INCIDENT TEAMS USING AI AGENTS</Badge>
          <h1 className="gb-hero-enter-2 max-w-[1300px] text-[4.7rem] font-semibold leading-[0.92] tracking-[-0.035em] md:text-[7.5rem] xl:text-[9.6rem]">
            The flight recorder for AI incident response.
          </h1>
          <p className="gb-hero-enter-3 mt-9 max-w-2xl text-[1.35rem] leading-9 text-muted-foreground">
            Glassbox reconstructs exactly what an agent knew, which memory it used, and why it acted. Live decisions in amber. Replayed state in blue.
          </p>
        </div>

        <div className="gb-hero-enter-3 mt-16 flex flex-col justify-between gap-8 md:flex-row md:items-end">
          <Link href="/incidents" className="group inline-flex w-fit items-center gap-3 text-lg font-medium">
            Start an incident
            <ArrowRight className="size-5 transition-transform group-hover:translate-x-1" />
          </Link>
          <Link href="/replay" className="group inline-flex w-fit items-center gap-3 text-lg text-muted-foreground transition-colors hover:text-foreground">
            New replay sessions
            <ArrowRight className="size-5 transition-transform group-hover:translate-x-1" />
          </Link>
        </div>

        <div className="gb-hero-enter-3 relative mt-28">
          <div className="absolute inset-x-12 -top-8 h-px bg-gradient-to-r from-transparent via-white/[0.15] to-transparent" />
          <ProductPreview />
        </div>
      </section>

      <section className="mx-auto max-w-[1500px] px-8 pb-28">
        <h2 className="max-w-6xl text-5xl font-semibold leading-tight text-muted-foreground md:text-7xl">
          <span className="text-foreground">A new incident memory system.</span> Purpose-built for teams that need AI decisions to be replayable, auditable, and trusted.
        </h2>
        <div className="mt-20 grid gap-px border-y border-white/[0.07] bg-white/[0.07] md:grid-cols-3">
          <LandingPoint icon={GitBranch} title="Timeline first" text="Engineer turns, agent decisions, feedback, and audit links sit on one chronological spine." />
          <LandingPoint icon={Database} title="Hybrid memory" text="Vector, lexical, trigram, source, recency, and importance scores stay inspectable." />
          <LandingPoint icon={Clock3} title="Replayable by design" text="Decision-time memory is compared against current state with drift summaries." />
        </div>
      </section>

      <section className="mx-auto max-w-[1500px] px-8 pb-32">
        <div className="grid gap-16 border-t border-white/[0.07] pt-24 lg:grid-cols-[0.7fr_1fr]">
          <div>
            <p className="mb-5 text-sm text-muted-foreground">Designed for evidence</p>
            <h2 className="text-5xl font-semibold leading-tight md:text-6xl">From live incident to audit trail without changing tools.</h2>
          </div>
          <div className="grid gap-px overflow-hidden rounded-2xl border border-white/[0.07] bg-white/[0.07]">
            <EvidenceRow label="01" title="Ingest" text="Runbooks, Slack exports, GitHub issues, postmortems, and Statuspage updates become source-tagged memory." />
            <EvidenceRow label="02" title="Decide" text="The agent responds with structured reasoning, retrieval trace, actor identity, and hash integrity." />
            <EvidenceRow label="03" title="Replay" text="Glassbox reconstructs what memory existed at decision time and compares it against the current state." />
            <EvidenceRow label="04" title="Export" text="Audit reports preserve the decision chain and integrity markers for review." />
          </div>
        </div>
      </section>

      <section className="mx-auto max-w-[1500px] px-8 pb-28">
        <div className="relative overflow-hidden rounded-[2rem] border border-white/[0.08] bg-white/[0.03] px-8 py-16 md:px-16">
          <div className="absolute inset-y-0 right-0 w-1/2 bg-gradient-to-l from-glassbox-live/[0.08] to-transparent" />
          <div className="relative max-w-3xl">
            <h2 className="text-5xl font-semibold leading-tight md:text-7xl">Start with one incident. Keep the whole trail.</h2>
            <p className="mt-6 max-w-xl text-lg leading-8 text-muted-foreground">
              Use Glassbox as the command surface for AI-assisted incident response, then replay and export exactly what happened.
            </p>
            <Button asChild className="mt-10 h-12 rounded-full bg-foreground px-7 text-base text-background hover:bg-foreground/90">
              <Link href="/app">Open Glassbox</Link>
            </Button>
          </div>
        </div>
      </section>
    </main>
  );
}

function LandingPoint({
  icon: Icon,
  title,
  text,
}: {
  icon: typeof GitBranch;
  title: string;
  text: string;
}) {
  return (
    <div className="bg-background px-1 py-12 md:px-12">
      <div className="mb-24 flex h-48 items-center justify-center opacity-80">
        <FeatureIllustration icon={Icon} />
      </div>
      <div className="mb-4 flex items-center gap-2 text-xl font-semibold">
        {title}
      </div>
      <p className="max-w-md text-base leading-7 text-muted-foreground">{text}</p>
    </div>
  );
}

function FeatureIllustration({ icon: Icon }: { icon: typeof GitBranch }) {
  return (
    <svg viewBox="0 0 260 190" className="h-48 w-full max-w-[260px]" aria-hidden>
      <defs>
        <linearGradient id="gb-line" x1="0" x2="1" y1="0" y2="1">
          <stop offset="0%" stopColor="rgba(232,230,225,0.28)" />
          <stop offset="100%" stopColor="rgba(232,230,225,0.06)" />
        </linearGradient>
      </defs>
      <rect x="42" y="86" width="176" height="58" rx="24" fill="none" stroke="url(#gb-line)" />
      <rect x="62" y="63" width="136" height="58" rx="24" fill="none" stroke="url(#gb-line)" />
      <rect x="88" y="38" width="84" height="74" rx="24" fill="rgba(255,255,255,0.015)" stroke="rgba(232,230,225,0.22)" />
      <foreignObject x="111" y="62" width="38" height="38">
        <div className="grid h-full w-full place-items-center text-glassbox-live">
          <Icon className="size-7" />
        </div>
      </foreignObject>
      <path d="M74 153H186" stroke="rgba(232,230,225,0.08)" />
      <path d="M98 166H162" stroke="rgba(232,230,225,0.06)" />
    </svg>
  );
}

function EvidenceRow({ label, title, text }: { label: string; title: string; text: string }) {
  return (
    <div className="grid gap-5 bg-background p-6 md:grid-cols-[5rem_12rem_1fr] md:items-center">
      <span className="font-mono text-sm text-muted-foreground">{label}</span>
      <h3 className="text-xl font-semibold">{title}</h3>
      <p className="text-base leading-7 text-muted-foreground">{text}</p>
    </div>
  );
}

function ProductPreview() {
  return (
    <div className="gb-preview-float relative mx-auto max-w-[1380px] overflow-hidden rounded-[1.4rem] border border-white/[0.1] bg-[#101216] shadow-2xl shadow-black/35">
      <div className="gb-replay-sweep pointer-events-none absolute inset-y-0 left-0 z-10 w-1/2 bg-gradient-to-r from-transparent via-glassbox-replayed/10 to-transparent" />
      <div className="flex items-center justify-between border-b border-white/[0.07] px-7 py-5">
        <div className="flex items-center gap-3">
          <span className="gb-live-pulse size-2 rounded-full bg-glassbox-live" />
          <span className="text-sm font-medium">Checkout latency spike</span>
        </div>
        <span className="font-mono text-xs text-muted-foreground">INC-2703</span>
      </div>
      <div className="grid min-h-[560px] lg:grid-cols-[280px_1fr]">
        <aside className="border-r border-white/[0.07] bg-white/[0.018] p-5">
          {["Incident", "Memory", "Replay", "Audit"].map((item, index) => (
            <div key={item} className="mb-2 flex items-center justify-between rounded-md px-3 py-2 text-sm text-muted-foreground">
              <span>{item}</span>
              {index === 0 ? <span className="size-1.5 rounded-full bg-glassbox-live" /> : null}
            </div>
          ))}
        </aside>
        <section className="p-8">
          <div className="mb-8 flex items-center justify-between">
            <div>
              <p className="text-sm text-muted-foreground">Decision timeline</p>
              <h2 className="mt-1 text-3xl font-semibold">Agent action trail</h2>
            </div>
            <Badge className="bg-glassbox-replayed text-background">replay ready</Badge>
          </div>
          <div className="mb-6 h-9 overflow-hidden rounded-md bg-white/[0.035] px-3 py-2">
            <div className="gb-event-cycle space-y-3 text-sm text-muted-foreground">
              <p><span className="text-glassbox-live">live</span> new engineer message received</p>
              <p><span className="text-glassbox-live">memory</span> hybrid retrieval ranked 3 sources</p>
              <p><span className="text-glassbox-replayed">replay</span> reconstructed decision state</p>
            </div>
          </div>
          <div className="space-y-0">
            <PreviewEvent time="09:14" kind="engineer" text="p95 checkout latency doubled after payments deploy" />
            <PreviewEvent time="09:14" kind="memory" text="recalled 3 memories: runbook, incident, statuspage" />
            <PreviewEvent time="09:15" kind="decision" text="compare gateway timeouts, processor retries, and recent config changes" />
            <div className="ml-[4.9rem] mt-5 rounded-lg border border-glassbox-replayed/30 bg-glassbox-replayed/[0.06] p-4">
              <div className="mb-3 flex items-center justify-between text-sm">
                <span className="font-medium text-glassbox-replayed">AS OF 09:15</span>
                <span className="font-mono text-muted-foreground">hash valid</span>
              </div>
              <div className="grid gap-3 md:grid-cols-3">
                {["vector .82", "text .64", "trigram .41"].map((score) => (
                  <div key={score} className="rounded-md bg-white/[0.035] p-3 font-mono text-xs text-muted-foreground">{score}</div>
                ))}
              </div>
            </div>
          </div>
        </section>
      </div>
    </div>
  );
}

function PreviewEvent({ time, kind, text }: { time: string; kind: string; text: string }) {
  const isDecision = kind === "decision";
  return (
    <div className="grid grid-cols-[4rem_1.5rem_1fr] gap-3">
      <span className="pt-1.5 font-mono text-xs text-muted-foreground">{time}</span>
      <div className="relative flex justify-center">
        <span className="absolute bottom-0 top-0 border-l border-white/[0.1]" />
        <span className={isDecision ? "relative mt-1 size-3 rotate-45 rounded-[2px] bg-glassbox-live" : "relative mt-1 size-3 rounded-full bg-white/25"} />
      </div>
      <div className="pb-5">
        <p className="text-xs uppercase tracking-[0.08em] text-muted-foreground">{kind}</p>
        <p className="mt-1 text-sm leading-6">{text}</p>
      </div>
    </div>
  );
}
