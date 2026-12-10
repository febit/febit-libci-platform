FROM postgres:18.7

# PG 18 isolated layout: each layer's flat root (/lib, /share) is namespaced
# under /extensions/<name>/. Discovery is driven by the two GUCs baked below.
COPY --from=ghcr.io/pglayers/pgx-pg_uuidv7:18 / /extensions/pg_uuidv7/
COPY --from=ghcr.io/pglayers/pgx-pg_partman:18 / /extensions/pg_partman/

# Bake the discovery GUCs into the sample config so a plain container (no
# `-c` args, e.g. Testcontainers / codegen) still finds the extensions.
# $system / $libdir keep built-in contrib extensions discoverable.
# pg_partman's background worker must be preloaded.
RUN printf '%s\n' \
      "extension_control_path = '/extensions/pg_uuidv7/share:/extensions/pg_partman/share:\$system'" \
      "dynamic_library_path = '/extensions/pg_uuidv7/lib:/extensions/pg_partman/lib:\$libdir'" \
      "shared_preload_libraries = 'pg_partman_bgw'" \
    >> /usr/share/postgresql/postgresql.conf.sample

COPY init/ /docker-entrypoint-initdb.d/
