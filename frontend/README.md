# Glassbox Frontend

Next.js frontend for the Glassbox incident-memory copilot.

## Stack

- Next.js App Router
- React 19
- TanStack Query for backend/server state
- Zustand for small cross-page workspace state
- shadcn/ui, Radix, Tailwind CSS

## Routes

- `/` - landing page
- `/app` - operational overview
- `/incidents` - incident command timeline
- `/ingestion` - source-aware memory ingestion
- `/memory` - memory explorer
- `/replay` - decision replay inspector
- `/audit` - audit export and hash-chain verification

## State Model

Backend data stays in TanStack Query: memory searches, replay results, audit exports, incidents, auth calls, and admin consolidation.

Zustand stores cross-page workspace state only: selected incident, selected decision, draft message, persisted timeline entries, ingestion draft, memory query, and auth snapshot.

## Configuration

Create `.env.local` if the backend is not running on the default URL:

```bash
NEXT_PUBLIC_API_BASE_URL=http://localhost:8080
```

## Development

```bash
npm install
npm run dev
```

## Verification

```bash
npm run lint
npm run build
```
