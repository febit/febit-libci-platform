-- Devenv-only extensions. Native uuidv7() still comes from PostgreSQL 18;
-- pg_uuidv7 adds uuid_timestamptz_to_v7()/uuid_v7_to_timestamptz() for backfill.
-- Pin to public explicitly: the datasource uses currentSchema=public, and a bare
-- CREATE EXTENSION would otherwise land in whatever schema search_path starts with.
CREATE EXTENSION IF NOT EXISTS pg_uuidv7 SCHEMA public;

-- pg_partman installs into the current/default schema unless told otherwise;
-- give it the conventional dedicated `partman` schema.
CREATE SCHEMA IF NOT EXISTS partman;
CREATE EXTENSION IF NOT EXISTS pg_partman SCHEMA partman;
