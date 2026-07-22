# Glassbox

**Glassbox** is an audit-ready incident memory platform for engineering teams. It ingests operational evidence, stores it as replayable hybrid memory in CockroachDB, reasons over live incidents with structured AI output, and produces tamper-evident replay and audit artifacts for every decision.

It is intentionally built as a production-style Java backend with a separate Next.js frontend: a Spring Boot monolith owns the incident workflow, memory pipeline, retrieval, replay, audit, auth, and integrations, while the frontend presents the system as a premium operational workspace.

[![Watch Demo](https://img.shields.io/badge/Watch-Demo-red?style=for-the-badge&logo=youtube)](https://youtu.be/56Jt2nIGBsU)


## Core Capabilities

### 1. Incident Workspace

Glassbox gives operators a single place to open an incident, send engineer updates, inspect AI decisions, review the evidence used, and jump from a decision into replay or audit.

- Backend incident timeline loaded from persisted working memory and decision logs.
- User and agent turns are ordered as an incident transcript, not as client-only chat state.
- Every agent decision includes action type, severity, confidence, escalation state, recommended action, likely services, next checks, risks, missing information, evidence, and retrieval score trace.
- Feedback can be attached to a decision for later review.

### 2. Multi-Source Ingestion Pipeline

Glassbox supports several memory sources through `POST /api/memory/ingest`:

| Source | Key | How it works |
| --- | --- | --- |
| Runbook | `runbook` | Paste trusted operational guidance. |
| Past incident | `past_incident` | Paste historical incident notes or narratives. |
| Postmortem | `postmortem` | Paste text or provide a public URL. The backend fetches and cleans URL content. |
| GitHub issue | `github_issue` | Reads closed GitHub issues from `owner/repo`, enriches title/body/labels, and selects a resolution-oriented comment when available. |
| GitHub runbook/docs | `github_runbook` | Recursively reads Markdown docs from operational paths in a public GitHub repository. |
| Statuspage incident | `statuspage_incident` | Supports Statuspage.io `/api/v2/incidents.json` and OpenStatus JSON feeds. |
| Slack export | `slack_export` | Parses pasted Slack JSON exports or plain incident-channel transcripts. |

All sources flow through the same normalization path:

```text
raw source -> source-specific fetch/parse -> structure-aware chunking
-> deterministic metadata extraction -> content hash dedupe
-> embedding -> CockroachDB semantic memory
```

Each stored chunk keeps its source, title, URL, external ID, parent document ID, chunk index, content hash, importance score, and extracted metadata. That keeps retrieval precise while preserving provenance for replay and audit.

### 3. CockroachDB Hybrid Memory

Glassbox does not rely on plain vector top-k search. Retrieval is hybrid and stays inside CockroachDB:

```text
query expansion -> vector candidates -> full-text candidates
-> trigram/fuzzy candidates -> source/recency/importance weighting
-> auditable score trace
```

The schema uses:

- Vector search with CockroachDB vector columns and vector indexes.
- Native full-text search using generated `TSVECTOR`, GIN indexes, `plainto_tsquery`, and `ts_rank`.
- Trigram fuzzy search using `gin_trgm_ops`, `%`, and `similarity`.
- SQL reranking that fuses vector, text, fuzzy, source, recency, and importance signals.
- Persisted retrieval traces so a decision can show why each memory was selected.

### 4. Structured AI Reasoning

Incident reasoning is built around structured decision output instead of free-form chat.

- Amazon Bedrock Converse is used when configured.
- Titan embeddings are used when Bedrock embeddings are enabled.
- Ollama embeddings can be used locally, for example with `qwen3-embedding:0.6b`.
- A deterministic local fallback keeps the demo runnable without cloud AI.
- A decision quality guard validates action type, severity, confidence, evidence IDs, risks, missing information, and escalation behavior before persistence.
- Bedrock tool calling is opt-in through configuration, so normal reasoning does not unexpectedly call tools.

### 5. Replay

Every decision captures the memory IDs and working-memory context used at decision time. Replay reconstructs what the system knew then and compares it with current memory.

- Uses CockroachDB historical reads with `AS OF SYSTEM TIME`.
- Compares decision-time semantic memory against current semantic memory.
- Reports stable evidence, missing evidence, new evidence, and changed content.
- Shows actor, request ID, integrity status, decision timestamp, and drift summary.

### 6. Audit Export

Glassbox records a tamper-evident SHA-256 decision chain.

- Each decision hash includes the previous hash, normalized decision payload, memory IDs, retrieval trace, actor, and request metadata.
- Audit export verifies the full chain for an incident.
- JSON export exposes the raw audit artifact.
- PDF export produces an incident decision report with executive summary, integrity verification, decision trail, evidence, and retrieval score trace.

### 7. Auth, RBAC, and Admin Workflow

The backend includes real authentication and role-aware access control.

- JWT login/register/logout flow.
- BCrypt password hashing.
- Stateless Spring Security filter chain.
- `ENGINEER` and `ADMIN` roles.
- Optional demo admin bootstrap through environment variables.
- Admin-only memory consolidation endpoint.

### 8. Optional Redis Layer

Redis is configurable and can be disabled for deployment.

- Embedding cache.
- Rate limiting.
- Token denylist support.
- Docker Compose includes Redis for local demos.

## Architecture

```mermaid
flowchart LR
  subgraph Client["Client"]
    UI["Next.js 16 frontend"]
  end

  subgraph Backend["Spring Boot 4 Monolith"]
    API["REST API and Security"]
    INGEST["Ingestion Pipeline"]
    MEMORY["Hybrid Memory Engine"]
    INCIDENT["Incident Reasoning"]
    REPLAY["Replay and Audit"]
    ADMIN["Admin Workflow"]
  end

  subgraph Data["CockroachDB"]
    CRDB[("CockroachDB Tables")]
  end

  subgraph External["Optional Integrations"]
    SOURCES["External Sources"]
    AI["Bedrock and Ollama"]
    REDIS["Redis"]
    MCP["Cockroach Cloud MCP"]
  end

  UI --> API
  API --> INGEST
  API --> MEMORY
  API --> INCIDENT
  API --> REPLAY
  API --> ADMIN
  API --> CRDB
  INGEST --> SOURCES
  INGEST --> MEMORY
  MEMORY --> CRDB
  MEMORY --> AI
  MEMORY -. optional cache .-> REDIS
  INCIDENT --> MEMORY
  INCIDENT --> AI
  INCIDENT --> CRDB
  INCIDENT -. optional tools .-> MCP
  REPLAY --> CRDB
  ADMIN --> CRDB

  classDef client fill:#f59e0b,stroke:#fde68a,color:#111827,stroke-width:2px;
  classDef backend fill:#2563eb,stroke:#93c5fd,color:#ffffff,stroke-width:2px;
  classDef data fill:#10b981,stroke:#a7f3d0,color:#042f2e,stroke-width:2px;
  classDef external fill:#a855f7,stroke:#e9d5ff,color:#ffffff,stroke-width:2px;

  class UI client;
  class API,INGEST,MEMORY,INCIDENT,REPLAY,ADMIN backend;
  class CRDB data;
  class SOURCES,AI,REDIS,MCP external;
```

## Technology Stack

| Layer | Technology |
| --- | --- |
| Backend | Java 21, Spring Boot 4.1, Spring WebMVC, Spring Security, Spring Data JPA, Flyway |
| AI | Spring AI 2.0, Amazon Bedrock Converse, Amazon Titan embeddings, Ollama embedding fallback |
| Database | CockroachDB, PostgreSQL JDBC driver, vector index, full-text GIN index, trigram GIN index |
| Cache and limits | Redis, optional embedding cache, optional rate limiting, optional token denylist |
| Frontend | Next.js 16, React 19, TypeScript, Tailwind CSS 4, shadcn/ui, Radix UI, lucide-react |
| Frontend state | TanStack Query, Zustand |
| Reports | Apache PDFBox |
| Testing | JUnit 5, Spring Boot tests, Testcontainers CockroachDB, Mockito |
| Local infra | Docker Compose for CockroachDB and Redis |

## Engineering Architecture

### Ingestion Pipeline

| Stage | Implementation detail |
| --- | --- |
| Source adapters | GitHub issues, GitHub Markdown docs, Statuspage/OpenStatus, Slack export, postmortem URLs, pasted runbooks, pasted past incidents |
| Normalization | Source-specific parsing, HTML cleanup for URLs, Slack JSON/transcript parsing, GitHub metadata enrichment |
| Chunking | Structure-aware chunking with parent document IDs and chunk indexes |
| Metadata extraction | Deterministic service, severity, signal, mitigation, root-cause, customer-impact, URL, region, commit, and source classification |
| Deduplication | Stable SHA-256 content hashes before storage |
| Storage | CockroachDB `semantic_memory` rows with content, embedding, source metadata, importance, and provenance |

### Retrieval Pipeline

| Stage | Implementation detail |
| --- | --- |
| Query expansion | Classifies the query as action, prior incident, known bug, or general memory search |
| Candidate retrieval | Combines vector distance, full-text search, and trigram matching |
| Reranking | Adds source-specific, recency, and importance boosts |
| Traceability | Returns vector, text, fuzzy, boost, and final scores per memory |
| Persistence | Retrieval traces are saved with the decision log for later audit |

### Decision and Audit Pipeline

| Stage | Implementation detail |
| --- | --- |
| Orchestration | Persists the engineer turn, agent turn, and decision log in one backend flow |
| Structured reasoning | Bedrock output is requested as JSON and validated by a quality guard |
| Integrity | Each decision is linked into a SHA-256 hash chain |
| Replay | Historical CockroachDB reads reconstruct decision-time memory |
| Audit | JSON and PDF exports verify chain validity and expose evidence provenance |

## Quick Start

### Prerequisites

- Java 21
- Maven
- Node.js 20 or newer
- Docker Desktop
- Optional: AWS account with Bedrock model access
- Optional: Ollama running locally for embeddings

### 1. Configure Environment

Copy the example file:

```powershell
Copy-Item .env.example .env
```

For a local demo, keep CockroachDB local and choose either Bedrock, Ollama, or deterministic fallback:

```env
DATABASE_URL=jdbc:postgresql://localhost:26257/glassbox?sslmode=disable
DATABASE_USERNAME=root
DATABASE_PASSWORD=

BEDROCK_ENABLED=false
SPRING_AI_CHAT_MODEL=none
SPRING_AI_EMBEDDING_MODEL=none

OLLAMA_ENABLED=true
OLLAMA_BASE_URL=http://localhost:11434
OLLAMA_EMBEDDING_MODEL=qwen3-embedding:0.6b
OLLAMA_EMBEDDING_DIMENSIONS=1024
```

To use CockroachDB Cloud instead:

```env
SPRING_PROFILES_ACTIVE=cockroach-cloud
COCKROACH_CLOUD_DATABASE_URL=jdbc:postgresql://<host>:26257/defaultdb?sslmode=verify-full&user=<user>&password=<password>
COCKROACH_CLOUD_DATABASE_USERNAME=<user>
COCKROACH_CLOUD_DATABASE_PASSWORD=<password>
```

To use Bedrock:

```env
AWS_REGION=ap-south-1
AWS_ACCESS_KEY_ID=<access-key>
AWS_SECRET_ACCESS_KEY=<secret-key>
AWS_SESSION_TOKEN=
BEDROCK_ENABLED=true
SPRING_AI_CHAT_MODEL=bedrock-converse
SPRING_AI_EMBEDDING_MODEL=bedrock-titan
BEDROCK_CHAT_MODEL=openai.gpt-oss-120b-1:0
BEDROCK_EMBEDDING_MODEL=amazon.titan-embed-text-v2:0
BEDROCK_EMBEDDING_DIMENSIONS=1024
BEDROCK_CHAT_TOOLS_ENABLED=false
```

### 2. Start Local Infrastructure

```powershell
docker compose up -d
```

Create the local CockroachDB database once:

```powershell
cockroach sql --insecure --host localhost:26257 --execute "CREATE DATABASE IF NOT EXISTS glassbox;"
```

If you do not have the Cockroach CLI installed, you can run the SQL command from the container instead:

```powershell
docker compose exec cockroach cockroach sql --insecure --execute "CREATE DATABASE IF NOT EXISTS glassbox;"
```

### 3. Start the Backend

```powershell
mvn spring-boot:run
```

Backend URLs:

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Actuator health: `http://localhost:8080/actuator/health`
- Cockroach console: `http://localhost:8081`

### 4. Start the Frontend

Create `frontend/.env.local`:

```env
NEXT_PUBLIC_API_BASE_URL=http://localhost:8080
```

Install and run:

```powershell
cd frontend
npm install
npm run dev
```

Frontend URL:

- `http://localhost:3000`

## Configuration Reference

| Area | Variables |
| --- | --- |
| Backend server | `SERVER_PORT`, `CORS_ALLOWED_ORIGINS`, `SPRING_PROFILES_ACTIVE` |
| Auth | `JWT_SECRET`, `JWT_TTL`, `DEMO_ADMIN_ENABLED`, `DEMO_ADMIN_EMAIL`, `DEMO_ADMIN_PASSWORD` |
| Local CockroachDB | `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` |
| CockroachDB Cloud | `COCKROACH_CLOUD_DATABASE_URL`, `COCKROACH_CLOUD_DATABASE_USERNAME`, `COCKROACH_CLOUD_DATABASE_PASSWORD` |
| Redis | `REDIS_ENABLED`, `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`, `REDIS_EMBEDDING_CACHE_TTL`, `REDIS_RATE_LIMIT_PER_MINUTE` |
| Bedrock | `AWS_REGION`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN`, `BEDROCK_ENABLED`, `SPRING_AI_CHAT_MODEL`, `SPRING_AI_EMBEDDING_MODEL`, `BEDROCK_CHAT_MODEL`, `BEDROCK_EMBEDDING_MODEL`, `BEDROCK_EMBEDDING_DIMENSIONS`, `BEDROCK_CHAT_TOOLS_ENABLED` |
| Ollama | `OLLAMA_ENABLED`, `OLLAMA_BASE_URL`, `OLLAMA_EMBEDDING_MODEL`, `OLLAMA_EMBEDDING_DIMENSIONS` |
| GitHub ingestion | `GITHUB_TOKEN` |
| Cockroach Cloud MCP | `COCKROACH_MCP_ENABLED`, `COCKROACH_MCP_ENDPOINT`, `COCKROACH_MCP_CLUSTER_ID`, `COCKROACH_MCP_API_KEY` |
| Frontend | `NEXT_PUBLIC_API_BASE_URL` |

## Testing

Run backend tests:

```powershell
mvn -B test
```

Build the backend artifact:

```powershell
mvn -B -DskipTests package
```

Build the frontend:

```powershell
cd frontend
npm run build
```

The repository includes a Testcontainers CockroachDB integration test for schema creation, vector search, and replay historical reads. It is annotated with `disabledWithoutDocker = true`, so it runs when Docker is available and skips when Docker is not available.

## Deployment

The application is deployed on AWS infrastructure:

- **Backend:** Deployed on an Amazon EC2 instance (HTTP).
- **Frontend:** Hosted on AWS Amplify (HTTPS).
- **Mixed Content Routing:** To prevent browser mixed-content blocks (since AWS Amplify serves the UI over HTTPS, while the EC2 backend serves over HTTP), Amazon CloudFront is configured as a reverse proxy in front of the EC2 instance. This routes frontend API requests through a secure CloudFront HTTPS endpoint, enabling secure client-server communication.

