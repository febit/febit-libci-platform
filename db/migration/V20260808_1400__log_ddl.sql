CREATE SCHEMA IF NOT EXISTS "log";
SET search_path TO "log";

CREATE TABLE project_activity
(
  id           UUID                          NOT NULL,
  project_id   BIGINT                        NOT NULL,
  type         VARCHAR(64)                   NOT NULL,
  action       VARCHAR(16)                   NOT NULL,
  outcome      VARCHAR(16) DEFAULT 'SUCCESS' NOT NULL,
  actor_type   VARCHAR(16)                   NOT NULL,
  actor_ref    VARCHAR(128),
  object_type  VARCHAR(32)                   NOT NULL,
  severity     VARCHAR(16) DEFAULT 'NORMAL'  NOT NULL,
  object_id    VARCHAR(255),
  object_label VARCHAR(255),
  source_ip    VARCHAR(64),
  data         JSONB       DEFAULT '{}'::JSONB NOT NULL,
  created_at   TIMESTAMPTZ                   NOT NULL,
  CONSTRAINT pk_project_activity PRIMARY KEY (id),
  CONSTRAINT ck_project_activity_id_created_at CHECK (common.uuidv7_matches_created_at(id, created_at))
) PARTITION BY RANGE (id);

SELECT partman.create_parent(
           p_parent_table := 'log.project_activity',
           p_control := 'id',
           p_interval := '1 month',
           p_type := 'range',
           p_premake := 4,
           p_start_partition := to_char(date_trunc('month', current_timestamp) - INTERVAL '6 months', 'YYYY-MM-DD'),
           p_default_table := TRUE,
           p_time_encoder := 'partman.uuid7_time_encoder',
           p_time_decoder := 'partman.uuid7_time_decoder'
       );

CREATE INDEX idx_project_activity_project_id_id ON project_activity (project_id, id DESC);
CREATE INDEX idx_project_activity_project_id_created_at ON project_activity (project_id, created_at);
CREATE INDEX idx_project_activity_created_at ON project_activity USING brin (created_at);

CREATE TABLE sys_audit
(
  id           UUID                          NOT NULL,
  type         VARCHAR(64)                   NOT NULL,
  action       VARCHAR(16)                   NOT NULL,
  outcome      VARCHAR(16) DEFAULT 'SUCCESS' NOT NULL,
  severity     VARCHAR(16) DEFAULT 'NORMAL'  NOT NULL,
  actor_type   VARCHAR(16)                   NOT NULL,
  actor_ref    VARCHAR(128),
  object_type  VARCHAR(32)                   NOT NULL,
  object_id    VARCHAR(255),
  object_label VARCHAR(255),
  source_ip    VARCHAR(64),
  data         JSONB       DEFAULT '{}'::JSONB NOT NULL,
  created_at   TIMESTAMPTZ                   NOT NULL,
  CONSTRAINT pk_sys_audit PRIMARY KEY (id),
  CONSTRAINT ck_sys_audit_id_created_at CHECK (common.uuidv7_matches_created_at(id, created_at))
) PARTITION BY RANGE (id);

SELECT partman.create_parent(
           p_parent_table := 'log.sys_audit',
           p_control := 'id',
           p_interval := '1 month',
           p_type := 'range',
           p_premake := 4,
           p_start_partition := to_char(date_trunc('month', current_timestamp) - INTERVAL '6 months', 'YYYY-MM-DD'),
           p_default_table := TRUE,
           p_time_encoder := 'partman.uuid7_time_encoder',
           p_time_decoder := 'partman.uuid7_time_decoder'
       );

CREATE INDEX idx_sys_audit_object_id_id ON sys_audit (object_id, id DESC);
CREATE INDEX idx_sys_audit_created_at ON sys_audit USING brin (created_at);

CREATE TABLE git_event_log
(
  id                   UUID          NOT NULL,
  project_id           BIGINT        NOT NULL,
  repo_id              BIGINT        NOT NULL,
  webhook_id           BIGINT        NOT NULL,
  trace_id             UUID          NOT NULL,
  delivery_id          VARCHAR(128),
  original_kind        VARCHAR(64)   NOT NULL,
  kind                 VARCHAR(32)   NOT NULL,
  ref                  VARCHAR(1024) NOT NULL,
  decision             VARCHAR(32)   NOT NULL,
  response_http_status INT           NOT NULL,
  response_error       TEXT,
  occurred_at          TIMESTAMPTZ,
  created_at           TIMESTAMPTZ   NOT NULL,
  CONSTRAINT pk_git_event_log PRIMARY KEY (id),
  CONSTRAINT ck_git_event_log_id_created_at CHECK (common.uuidv7_matches_created_at(id, created_at))
) PARTITION BY RANGE (id);

SELECT partman.create_parent(
           p_parent_table := 'log.git_event_log',
           p_control := 'id',
           p_interval := '1 month',
           p_type := 'range',
           p_premake := 4,
           p_start_partition := to_char(date_trunc('month', current_timestamp) - INTERVAL '6 months', 'YYYY-MM-DD'),
           p_default_table := TRUE,
           p_time_encoder := 'partman.uuid7_time_encoder',
           p_time_decoder := 'partman.uuid7_time_decoder'
       );

CREATE INDEX idx_git_event_log_webhook_id_id ON git_event_log (webhook_id, id DESC);
CREATE INDEX idx_git_event_log_created_at ON git_event_log USING brin (created_at);
