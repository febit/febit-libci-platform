# Quickstart

Build the artifacts, then bring up the whole platform with demo state already provisioned.

To run the services on the host instead, see [`devenv/`](../devenv/README.md).

## Artifacts first

Images copy pre-built artifacts; build them first:

```bash
./gradlew :libci-console:bootJar :libci-integration:bootJar :libci-workflow:bootJar   # console-api / integration-api / workflow-api
pnpm -C libci-console-ui install && pnpm -C libci-console-ui build                # console-ui bundle
docker compose -f quickstart/docker-compose.yml up --build
```

A missing `libci-*/build/libs/*.jar` or `libci-console-ui/dist` fails at `COPY`.
[`docker/build.sh`](../docker/build.sh) assembles the same images for deployment.
The PostgreSQL image is built from [`devenv/postgres/`](../devenv/postgres/Dockerfile); `up --build` builds it locally.

## What comes up

| Service           | Role                                                                                                 | Host port       |
|-------------------|------------------------------------------------------------------------------------------------------|-----------------|
| `gateway`         | nginx entry: console UI + console API on one origin, integration on its own port                     | `8060`, `8064`  |
| `console-ui`      | console single-page bundle                                                                           | —               |
| `console-api`     | project and admin REST APIs, WebSocket state push                                                    | `8082` internal |
| `integration-api` | GitLab v4 runner protocol, Gitea webhooks                                                            | `8084` internal |
| `workflow-api`    | pipeline state machine, etcd CAS writes                                                              | `8081` internal |
| `postgres`        | read model; Flyway migrations plus the `db/demo` data                                                | internal        |
| `etcd`            | authoritative runtime state                                                                          | internal        |
| `rabbitmq`        | CDC event bus                                                                                        | internal        |
| `redis`           | Valkey cache                                                                                         | internal        |
| `etcd-cdc`        | etcd → RabbitMQ bridge                                                                               | internal        |
| `gitea`           | demo Git host                                                                                        | `3000`          |
| `gitlab-runner`   | Runner executing jobs on the host Docker daemon                                                      | —               |
| `gitea-init`      | one-shot: create the Gitea admin                                                                     | —               |
| `quickstart-init` | one-shot: seed repo, credentials, webhook, OAuth app and quick link (`quickstart-init/bootstrap.sh`) | —               |

Health checks enforce startup order: middleware → `workflow-api`/`console-api` →
`integration-api`/`console-ui`. Container health checks probe each API's application port
(`SERVER_PORT`) at `/readyz`. APIs stop with a 45s grace period.

Demo containers carry CPU/memory caps and `json-file` log rotation; the values in
`docker-compose.yml` are local-demo defaults, not deployment sizing.

## Prerequisites

- **JDK 25** — pinned by the Gradle toolchain.
- **Node ≥26 + pnpm** — for the console bundle.
- **Docker + Compose v2**, with `/var/run/docker.sock` usable by containers.
- **Free host ports** — `8060`, `8064`, `3000`; change them in `.env`.
- **Proxy, optional** — `HTTP_PROXY` / `HTTPS_PROXY` / `NO_PROXY` in `.env`. The committed `NO_PROXY` covers stack-internal hostnames and private network ranges.
  Add machine-specific LAN/VPN hostnames or CIDRs to `NO_PROXY_EXTRA`. Shell environment values override both.

## Endpoints

| Entry point     | URL                     | Serves                                          |
|-----------------|-------------------------|-------------------------------------------------|
| Console         | <http://localhost:8060> | SPA at `/`, console API under `/api/`           |
| Integration API | <http://localhost:8064> | `/api/v4/*` runners, `/api/v1/integ/*` webhooks |
| Gitea           | <http://localhost:3000> | demo Git host UI and API                        |

## Logins and seeded state

| What              | Value                                                                                                                             |
|-------------------|-----------------------------------------------------------------------------------------------------------------------------------|
| Console admin     | `admin` / `admin`                                                                                                                 |
| Console demo user | `su.wan` / `wanwan`                                                                                                               |
| Gitea admin       | `libci-admin` / `libci`                                                                                                           |
| Demo project      | `LibCI` — `demo/platform/ci/libci`, id `1001`                                                                                    |
| Demo repository   | `demo/libci-platform` on Gitea, branch `main`, no clone credential initially                                                      |
| Demo pipeline     | `.libci.yaml` via `quickstart-init/bootstrap.sh`: `build` on `alpine:3`                                                           |
| Webhook           | id `1401`, delivered to `http://gateway:8064/api/v1/integ/webhooks/gitea`                                                         |
| Runner            | id `1004`, token pre-issued in `runner/config.toml`, executor `docker`                                                            |
| Quick link        | demo Gitea instance `9101` enabled; OAuth client `libci-quickstart` with callback `/-/oauth/gitea/callback` on the console origin |

Credentials here are placeholders. `db/demo` is loaded by Flyway only under the `quickstart` profile.

To run the seeded pipeline, open <http://localhost:8060> and trigger `main` on
`LibCI`/`demo/libci-platform`, or push a commit to the repo.

## The bundled runner

`runner/config.toml` ships an already-issued token. Re-issue it per environment.

- **Network** — `runners.docker.network_mode` is pinned to the compose network. Renaming the project
  (`name:` or `-p`) drops job containers off that network.
- **Executor** — job containers run `docker:28-dind` with `privileged = true`. The runner runs as root.
- **Server URL** — `RUNNER_SERVER_URL` (default `http://gateway:8064`) must be reachable inside the
  network.

## Gateway

`gateway/conf.d` is mounted read-only into nginx. The values below are quickstart settings; deployments set
their own timeouts and body limits.

- **One origin** — SPA and API share an origin; no CORS.
- **SSE** — `/api/` sets a long read timeout; the trace location disables buffering.
- **Headers** — `proxy_set_header` in a nested server or location drops the inherited set; restate it.
  The `X-Request-ID` rewrite in `10-common.conf` is why the apps trust `app.request-id.trusted-path-prefixes`.
- **Body limits** — sized for trace and artifact uploads.
- **Client IP** — `app.http.client-ip.trusted-proxies` (`spring-config/`) trusts private ranges because
  the demo subnet is auto-assigned; deployments point it at their own proxy hops.

## Ports and credentials

| File                                                                | Holds                                                                     |
|---------------------------------------------------------------------|---------------------------------------------------------------------------|
| [`quickstart/.env`](.env)                                           | published ports, middleware credentials, proxy, Gitea and runner settings |
| [`devenv/.env`](../devenv/.env)                                     | the source-run equivalents                                                |
| [`devenv/application-devenv.yml`](../devenv/application-devenv.yml) | source-run Spring configuration                                           |

Other config lives in each `libci-<service>.yml`, overlaid by `spring-config/`.

## Middleware versions

Exact images are pinned in [`docker-compose.yml`](docker-compose.yml) and
[`devenv/docker-compose.middleware.yml`](../devenv/docker-compose.middleware.yml).

- **RabbitMQ `4.3+`** — the delay queue needs quorum queues with per-message expiration, priority and
  dead-lettering.
- **PostgreSQL `18.4+`** — the Flyway migrations call the native `uuidv7()`.
- **etcd `v3`** — v3 API for CAS and watch/CDC; bridge:
  [`febit/etcd-cdc-rabbitmq`](https://github.com/febit/etcd-cdc-rabbitmq).
- **Valkey `9.x`** — credential stats rely on hash field expiry (`HEXPIRE`).

## Directory layout

| Path                 | Contents                                                                                                      |
|----------------------|---------------------------------------------------------------------------------------------------------------|
| `docker-compose.yml` | the stack: middleware, APIs, gateway, Gitea, runner, init jobs                                                |
| `.env`               | ports, credentials, proxy and demo settings                                                                   |
| `bootstrap.sh`       | one-shot provisioning run by `quickstart-init` (in `quickstart-init/`)                                        |
| `spring-config/`     | `application-quickstart.yml` per service, mounted read-only (`common` + one per service)                      |
| `gateway/conf.d/`    | nginx servers: `10-common.conf` (inherited headers, `X-Request-ID`), `20-console.conf`, `30-integration.conf` |
| `etcd-cdc/`          | bridge config: exchange, routing keys, watched prefixes; RabbitMQ credentials come from `.env`                |
| `runner/`            | committed runner configuration and system id                                                                  |

Watched prefixes must match the runtime-state paths the apps write, or CDC stops silently.

## Reset

State lives in named volumes:

```bash
docker compose -f quickstart/docker-compose.yml down -v   # drop every volume: databases, etcd state, artifacts, logs
docker compose -f quickstart/docker-compose.yml up        # migrate and provision from scratch
```

`quickstart-init/bootstrap.sh` is idempotent: re-run provisioning with
`docker compose -f quickstart/docker-compose.yml run --rm quickstart-init`. Logs:
`docker compose -f quickstart/docker-compose.yml logs -f console-api`.
