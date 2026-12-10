<p align="center">
  <img src="libci-console-ui/public/logo.svg" alt="LibCI" width="120" />
</p>

<h1 align="center">Febit LibCI Platform</h1>

<p align="center">
  <b>GitLab CI-compatible pipelines for other Git hosts.</b><br/>
  <sub>— unofficial, not affiliated with GitLab</sub>
</p>

<p align="center">
  <a href="https://www.oracle.com/java/"><img alt="Java 25" src="https://img.shields.io/badge/Java-25-blue.svg" /></a>
  <a href="https://etcd.io/"><img alt="etcd v3" src="https://img.shields.io/badge/etcd-v3-blue.svg" /></a>
  <a href="https://www.postgresql.org/"><img alt="PostgreSQL 18.4+" src="https://img.shields.io/badge/PostgreSQL-18.4%2B-blue.svg" /></a>
  <a href="https://www.rabbitmq.com/"><img alt="RabbitMQ 4" src="https://img.shields.io/badge/RabbitMQ-4-orange.svg" /></a>
  <a href="https://valkey.io/"><img alt="Valkey / Redis 9" src="https://img.shields.io/badge/Valkey%20%2F%20Redis-9-red.svg" /></a>
  <a href="https://spring.io/projects/spring-boot"><img alt="Spring Boot 4" src="https://img.shields.io/badge/Spring%20Boot-4-brightgreen.svg" /></a>
  <a href="https://vuejs.org/"><img alt="Vue 3" src="https://img.shields.io/badge/Vue-3-42b883.svg" /></a>
  <a href="LICENSE.txt"><img alt="License Apache 2.0" src="https://img.shields.io/badge/License-Apache%202.0-blue.svg" /></a>
</p>

## What it is

LibCI runs GitLab CI-compatible pipelines against other Git hosts. It bridges GitLab CI Runner and the
[LibCI engine](https://github.com/febit/febit-libci).

## Why it exists

- **Not just GitLab** — Gitea and other self-hosted Git servers work with GitLab CI YAML and existing
  Runners.
- **CI without GitLab server lock-in** — only the CI runtime is needed; pipeline data stays self-hosted.

## Key concepts

- **Pipeline / Stage / Job** — three levels: stages in sequence, jobs in parallel; cancel and retry
  target any level.
- **etcd / PostgreSQL** — etcd is authoritative for running state; PostgreSQL is the read model.
- **Guardians** — heartbeat, timeout correction, reconciliation and cleanup.
- **Holdout** — backup of the etcd subtree when cleanup fails, pending manual sync or purge.

## Features

**Configuration**

- **Pipeline definition** — GitLab CI YAML compiles into an execution plan (via the
  [LibCI engine](https://github.com/febit/febit-libci)) before any job runs.

**Orchestration**

- **Three-level state machine** — cancel, policy-driven retry, manual retry of selected jobs.
- **Concurrency safety** — cross-prefix atomic transactions; one transition, one revision.

**Integration**

- **GitLab CI Runner compatible** — request, trace and artifacts on standard Runners; runner tokens
  are issued in the console (no self-registration), see [`quickstart/`](quickstart/README.md#the-bundled-runner).
- **Gitea** — inbound webhooks and OAuth-delegated import with per-project bot accounts.
- **Job dispatch** — every scheduled job is claimed by exactly one Runner.

**Console & Metrics**

- **Console** — project and admin areas; the user-visible contract lives in [`doc/story/`](doc/story/README.md).
- **Metrics** — Micrometer on `/actuator/prometheus`.

## Architecture

```mermaid
%%{init: {'themeVariables': {'fontFamily':'system-ui, sans-serif','fontSize':'12px','primaryTextColor':'#0f172a','textColor':'#475569','clusterTextColor':'#475569','edgeLabelBackground':'#ffffff','lineColor':'#94a3b8'}}}%%
flowchart TB
  Browser["<b>Console UI</b><br/><small>browser</small>"]
  Runner["<b>GitLab CI Runner</b>"]
  GitHost["<b>Git host</b><br/><small>Gitea</small>"]

  subgraph apps["Applications"]
    Console["<b>console-api</b><br/><small>REST · WS · SSE</small>"]
    Integration["<b>integration-api</b><br/><small>Runner · webhooks</small>"]
    Workflow["<b>workflow-api</b><br/><small>state machine · CAS · Watch</small>"]
  end

  subgraph state["State & events"]
    Etcd[("<b>etcd</b><br/><small>source of truth</small>")]
    Cdc["<b>etcd-cdc</b>"]
    MQ[("<b>RabbitMQ</b><br/><small>CDC events</small>")]
    PG[("<b>PostgreSQL</b><br/><small>read model</small>")]
  end

  Browser -->|"REST"| Console
  Runner -->|"GitLab v4"| Integration
  GitHost -->|"webhooks"| Integration
  Console --> Workflow
  Integration --> Workflow
  Workflow <-->|"CAS · Watch"| Etcd
  Etcd --> Cdc --> MQ
  MQ -->|"consume"| Workflow
  Workflow --> PG
  PG -->|"queries"| Console
  MQ -->|"state events"| Console
  Console -->|"state · trace"| Browser

  classDef ext fill:#f8fafcE6,stroke:#94a3b8,color:#334155;
  classDef app fill:#dbeafeE6,stroke:#3b82f6,color:#1e3a8a;
  classDef store fill:#ccfbf1E6,stroke:#14b8a6,color:#134e4a;
  class Browser,Runner,GitHost ext;
  class Console,Integration,Workflow app;
  class Etcd,Cdc,MQ,PG store;
  style apps fill:#ffffff14,stroke:#cbd5e1,stroke-dasharray:4 3;
  style state fill:#ffffff14,stroke:#cbd5e1,stroke-dasharray:4 3;
```

**Flow:** `trigger → dispatch → report → advance`. State reaches the browser over WebSocket, traces
over SSE. Details: [`doc/design/`](doc/design/README.md).

## Quick start

Prerequisites: JDK 25, Node ≥26 with pnpm per `libci-console-ui/package.json`, Docker with Compose v2 — full list (ports, proxy,
Docker socket) in [`quickstart/README.md`](quickstart/README.md#prerequisites).

```bash
./gradlew :libci-console:bootJar :libci-integration:bootJar :libci-workflow:bootJar
pnpm -C libci-console-ui install && pnpm -C libci-console-ui build
docker compose -f quickstart/docker-compose.yml up --build
```

- Console at <http://localhost:8060>
- Integration API at <http://localhost:8064>
- Demo Git host at <http://localhost:3000>

Ports, logins and seeded state: [`quickstart/README.md`](quickstart/README.md). Preview without running: [Screenshots](#screenshots).

## Screenshots

Seeded quickstart demo at 1280×800.

| Home                                                                             | Project overview                                                                                  |
|----------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------|
| <img src="quickstart/screenshots/10-home.png" alt="Home" width="620" /> | <img src="quickstart/screenshots/20-project-overview.png" alt="Project overview" width="620" /> |

| Pipelines                                                                               | Pipeline detail                                                                                      |
|-----------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------|
| <img src="quickstart/screenshots/30-pipelines.png" alt="Pipelines" width="620" /> | <img src="quickstart/screenshots/31-pipeline-detail.png" alt="Pipeline detail" width="620" /> |

| Trigger pipeline                                                                                     | CI variables                                                                                   |
|------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------|
| <img src="quickstart/screenshots/52-trigger-pipeline.png" alt="Trigger pipeline" width="620" /> | <img src="quickstart/screenshots/61-ci-variables.png" alt="CI variables" width="620" /> |

| Project runners                                                                                      | System runners                                                                                    |
|------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------|
| <img src="quickstart/screenshots/62-project-runners.png" alt="Project runners" width="620" /> | <img src="quickstart/screenshots/73-admin-runners.png" alt="System runners" width="620" /> |

Refresh the captures with `quickstart:shot` — see [`libci-console-ui/`](libci-console-ui/README.md#development-aids).

## Documentation

| To                     | Start at                              |
|------------------------|---------------------------------------|
| See what users can do  | [`doc/story/`](doc/story/README.md)   |
| Change the system      | [`doc/design/`](doc/design/README.md) |
| Operate the system     | [`doc/ops/`](doc/ops/README.md)       |
| See what is still open | [`doc/todos.md`](doc/todos.md)        |

Layer index: [`doc/README.md`](doc/README.md). Conventions: [`AGENTS.md`](AGENTS.md).

## Development & Contributing

```bash
./gradlew spotlessApply              # backend format (CI runs spotlessCheck)
./gradlew test jacocoTestReport      # backend tests + coverage
.libci/devkit coverage check         # coverage must not regress
.libci/devkit doc check              # docs: frontmatter, links, reachability, tables, symbols
```

Frontend gates: `libci-console-ui/scripts/verify.sh`.

Build images, run from source, or touch the schema: [`docker/`](docker/README.md),
[`devenv/`](devenv/README.md), [`db/`](db/README.md), [`libci-console-ui/`](libci-console-ui/README.md).

Questions and bug reports: [open an issue](https://github.com/febit/febit-libci-platform/issues).

## License

Licensed under the [Apache License 2.0](LICENSE.txt).
