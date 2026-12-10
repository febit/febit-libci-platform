# Database

Schema and seed data for the PostgreSQL read model.

| Path         | Contents                                 |
|--------------|------------------------------------------|
| `migration/` | versioned `V*` schema and reference data |
| `demo/`      | quickstart seed data (fixed IDs)         |

## Flyway

Only `libci-workflow.yml` sets `app.flyway.mode: migrate`; `common.yml` sets `validate` for the other
services. Add `migration/V<yyyyMMdd>_<HHmm>__<name>.sql` with a higher version — never edit an applied
migration.

| Environment | Migration scripts             | Demo scripts   |
|-------------|-------------------------------|----------------|
| Images      | `/app/db/migration`           | `/app/db/demo` |
| Devenv      | `db/migration` (working tree) | not loaded     |

## Demo data

After changing a seed row, re-provision — see [`quickstart/README.md`](../quickstart/README.md).

## During development

Start the middleware, then use the Gradle tasks:

```bash
docker compose -f devenv/docker-compose.middleware.yml up -d --wait
./gradlew :libci-common:febit-flyway-info-devenv
./gradlew :libci-common:febit-flyway-migrate-devenv
./gradlew :libci-common:febit-flyway-validate-devenv
```

## During operations

Release schema before consumers: workflow-api migrates on boot; console-api and integration-api only
validate and refuse to boot on a mismatch. Verify new scripts against an empty database first.

Never edit an applied script, hand-modify `flyway_schema_history`, or set `migrate` on consumers. For
backup, baseline, rollback and failures, see
[Database schema changes](../doc/ops/playbook.md#数据库结构变更).
