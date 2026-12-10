# Devenv — run from source

Run the three services on the host with middleware in containers. For the whole stack in containers,
see [`quickstart/`](../quickstart/README.md).

## Prerequisites

- **JDK 25** — pinned by the Gradle toolchain.
- **Docker + Compose v2** — for the middleware.
- **Node ≥26 + pnpm** — for the console UI.

## Middleware up

```bash
docker compose -f devenv/docker-compose.middleware.yml up -d --wait
```

Starts PostgreSQL, Valkey (Redis), etcd, RabbitMQ and the etcd → RabbitMQ bridge.

## GitLab CE

A standalone GitLab CE instance uses a separate compose file:

```bash
docker compose -f devenv/docker-compose.gitlab.yml up -d --wait
```

Its published ports come from `GITLAB_HTTP_PORT` and `GITLAB_SSH_PORT` in `.env`.

## Gitea

A standalone Gitea instance uses a separate compose file:

```bash
docker compose -f devenv/docker-compose.gitea.yml up -d --wait
```

Its published ports come from `GITEA_HTTP_PORT` and `GITEA_SSH_PORT` in `.env`. Finish the first-run setup in the browser.

## Services up

```bash
./gradlew :libci-workflow:bootRun   # pipeline ops
./gradlew :libci-console:bootRun
./gradlew :libci-integration:bootRun    # webhooks / runners only
```

Ports come from each service's `server.port` in `src/main/resources/application.yml`; `SERVER_PORT` overrides them.

## Config

- **Ports & credentials** — [`devenv/.env`](.env): middleware host ports and logins.
- **Bind address** — `DEVENV_BIND_HOST` in `.env` controls which host address published middleware ports listen on. The devenv default is `0.0.0.0` (all host NICs); set `127.0.0.1` to keep plaintext dev services on loopback. It applies to every published middleware port.
- **Proxy bypass** — `NO_PROXY` in `.env` keeps stack-internal hostnames and private network ranges off the proxy; compose appends `NO_PROXY_EXTRA` for per-developer LAN/VPN entries. Shell environment values override both.
- **Spring config** — [`devenv/application-devenv.yml`](application-devenv.yml): datasource, broker, etcd, dev cipher keys.
- **Per-service** — each service's `libci-<service>.yml`.

The `local-dev` profile imports `application-devenv.yml`, which ships demo cipher and JWT keys and a `debug` log level.
