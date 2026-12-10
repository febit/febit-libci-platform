CREATE SCHEMA IF NOT EXISTS "ci";
SET search_path TO "ci";

CREATE TABLE ci_var_namespace
(
  id               BIGSERIAL                                 NOT NULL,
  project_id       BIGINT                                    NOT NULL,
  name             VARCHAR(64)                               NOT NULL,
  tier             VARCHAR(32)  DEFAULT 'other'              NOT NULL,
  require_approval BOOLEAN      DEFAULT FALSE                NOT NULL,
  protected        BOOLEAN      DEFAULT FALSE                NOT NULL,
  auto_stop_at     TIMESTAMPTZ,
  description      VARCHAR(255) DEFAULT ''                   NOT NULL,
  created_at       TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at       TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by       VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by       VARCHAR(128) DEFAULT ''                   NOT NULL,
  deleted_at       TIMESTAMPTZ,
  deleted_by       VARCHAR(128),
  CONSTRAINT pk_ci_var_namespace PRIMARY KEY (id)
);

SELECT setval('ci_var_namespace_id_seq', 10000);

CREATE UNIQUE INDEX uk_ci_var_namespace_project_id_name ON ci_var_namespace (project_id, name) WHERE deleted_at IS NULL;
CREATE INDEX idx_ci_var_namespace_updated_at ON ci_var_namespace (updated_at) WHERE deleted_at IS NULL;

CREATE TABLE ci_settings
(
  id          BIGSERIAL                                 NOT NULL,
  git_repo_id BIGINT                                    NOT NULL,
  project_id  BIGINT                                    NOT NULL,
  key         VARCHAR(64)                               NOT NULL,
  value       JSONB                                     NOT NULL,
  created_at  TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at  TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by  VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by  VARCHAR(128) DEFAULT ''                   NOT NULL,
  CONSTRAINT pk_ci_settings PRIMARY KEY (id)
);

SELECT setval('ci_settings_id_seq', 10000);

CREATE UNIQUE INDEX uk_ci_settings_git_repo_id_key ON ci_settings (git_repo_id, key);
CREATE INDEX idx_ci_settings_project_id ON ci_settings (project_id);

CREATE TABLE ci_variable
(
  id              BIGSERIAL                                 NOT NULL,
  scope           VARCHAR(32)                               NOT NULL,
  project_id      BIGINT,
  git_repo_id     BIGINT,
  kind            VARCHAR(32)  DEFAULT 'ENV'                NOT NULL,
  key             VARCHAR(255)                              NOT NULL,
  raw_value       TEXT,
  encrypted_value JSONB,
  namespace       VARCHAR(64)  DEFAULT '-'                  NOT NULL,
  protected       BOOLEAN      DEFAULT FALSE                NOT NULL,
  masked          BOOLEAN      DEFAULT FALSE                NOT NULL,
  raw             BOOLEAN      DEFAULT FALSE                NOT NULL,
  hidden          BOOLEAN      DEFAULT FALSE                NOT NULL,
  description     VARCHAR(255) DEFAULT ''                   NOT NULL,
  created_at      TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at      TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by      VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by      VARCHAR(128) DEFAULT ''                   NOT NULL,
  deleted_at      TIMESTAMPTZ,
  deleted_by      VARCHAR(128),
  CONSTRAINT pk_ci_variable PRIMARY KEY (id),
  CONSTRAINT ck_ci_variable_scope CHECK (
    (scope = 'SYSTEM' AND project_id IS NULL AND git_repo_id IS NULL)
      OR (scope = 'PROJECT' AND project_id IS NOT NULL AND git_repo_id IS NULL)
      OR (scope = 'GIT_REPO' AND project_id IS NULL AND git_repo_id IS NOT NULL)
    )
);

SELECT setval('ci_variable_id_seq', 10000);

CREATE UNIQUE INDEX uk_ci_variable_key_namespace ON ci_variable (key, namespace) WHERE scope = 'SYSTEM' AND deleted_at IS NULL;
CREATE UNIQUE INDEX uk_ci_variable_project_id_key_namespace ON ci_variable (project_id, key, namespace) WHERE scope = 'PROJECT' AND deleted_at IS NULL;
CREATE UNIQUE INDEX uk_ci_variable_git_repo_id_key_namespace ON ci_variable (git_repo_id, key, namespace) WHERE scope = 'GIT_REPO' AND deleted_at IS NULL;
CREATE INDEX idx_ci_variable_updated_at ON ci_variable (updated_at) WHERE deleted_at IS NULL;

CREATE TABLE runner
(
  id               BIGSERIAL                                 NOT NULL,
  name             VARCHAR(128),
  system_id        VARCHAR(64),
  scope            VARCHAR(32)                               NOT NULL,
  project_id       BIGINT,
  git_repo_id      BIGINT,
  access_level     VARCHAR(32),
  enabled          BOOLEAN      DEFAULT TRUE                 NOT NULL,
  locked           BOOLEAN      DEFAULT FALSE                NOT NULL,
  run_untagged     BOOLEAN      DEFAULT FALSE                NOT NULL,
  tags             JSONB        DEFAULT '[]'::JSONB          NOT NULL,
  timeout_max_sec  INT,
  info_fingerprint VARCHAR(64),
  info             JSONB,
  description      VARCHAR(1024),
  maintenance_note VARCHAR(1024),
  created_at       TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at       TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by       VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by       VARCHAR(128) DEFAULT ''                   NOT NULL,
  deregistered_at  TIMESTAMPTZ,
  deregistered_by  VARCHAR(128),
  CONSTRAINT pk_runner PRIMARY KEY (id),
  CONSTRAINT ck_runner_scope CHECK (
    (scope = 'SYSTEM' AND project_id IS NULL AND git_repo_id IS NULL)
      OR (scope = 'PROJECT' AND project_id IS NOT NULL AND git_repo_id IS NULL)
      OR (scope = 'GIT_REPO' AND project_id IS NULL AND git_repo_id IS NOT NULL)
    )
);

SELECT setval('runner_id_seq', 10000);

CREATE INDEX idx_runner_project_id ON runner (project_id);
CREATE INDEX idx_runner_git_repo_id ON runner (git_repo_id);
CREATE INDEX idx_runner_enabled_locked ON runner (enabled, locked) WHERE deregistered_at IS NULL;
CREATE INDEX idx_runner_updated_at ON runner (updated_at) WHERE deregistered_at IS NULL;
