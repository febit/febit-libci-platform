CREATE SCHEMA IF NOT EXISTS "iam";
SET search_path TO "iam";

CREATE TABLE account
(
  id              BIGSERIAL                                 NOT NULL,
  username        VARCHAR(64)                               NOT NULL,
  display_name    VARCHAR(64)                               NOT NULL,
  status          VARCHAR(16)  DEFAULT 'ACTIVE'             NOT NULL,
  kind            VARCHAR(16)  DEFAULT 'USER'               NOT NULL,
  password_hash   VARCHAR(255),
  mfa_enabled     BOOLEAN      DEFAULT FALSE                NOT NULL,
  mfa_secret      JSONB,
  mfa_enrolled_at TIMESTAMPTZ,
  avatar_revision INT          DEFAULT 0                    NOT NULL,
  avatar_meta     JSONB,
  created_at      TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at      TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by      VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by      VARCHAR(128) DEFAULT ''                   NOT NULL,
  deleted_at      TIMESTAMPTZ,
  deleted_by      VARCHAR(128),
  CONSTRAINT pk_account PRIMARY KEY (id)
);

SELECT setval('account_id_seq', 1000);

CREATE UNIQUE INDEX uk_account_username ON account (username) WHERE deleted_at IS NULL;
CREATE INDEX idx_account_created_at ON account (created_at) WHERE deleted_at IS NULL;
CREATE INDEX idx_account_updated_at ON account (updated_at) WHERE deleted_at IS NULL;

CREATE TABLE account_liveness
(
  account_id     BIGINT                                   NOT NULL,
  last_active_at TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  active_count   BIGINT      DEFAULT 0                    NOT NULL,
  last_login_at  TIMESTAMPTZ,
  last_login_ip  VARCHAR(64),
  CONSTRAINT pk_account_liveness PRIMARY KEY (account_id)
) WITH (fillfactor = 80);

ALTER TABLE account_liveness SET (
  autovacuum_vacuum_scale_factor = 0.02,
  autovacuum_vacuum_threshold = 200
  );

CREATE TABLE account_permission
(
  id         BIGSERIAL                                 NOT NULL,
  account_id BIGINT                                    NOT NULL,
  code       VARCHAR(64)                               NOT NULL,
  created_at TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by VARCHAR(128) DEFAULT ''                   NOT NULL,
  CONSTRAINT pk_account_permission PRIMARY KEY (id),
  CONSTRAINT uk_account_permission_account_id_code UNIQUE (account_id, code)
);

SELECT setval('account_permission_id_seq', 10000);

CREATE INDEX idx_account_permission_created_at ON account_permission (created_at);
CREATE INDEX idx_account_permission_updated_at ON account_permission (updated_at);

CREATE TABLE issued_credential
(
  id             BIGSERIAL                                 NOT NULL,
  subject_type   VARCHAR(64)                               NOT NULL,
  subject_id     VARCHAR(64)                               NOT NULL,
  rotation_group VARCHAR(128), -- NULL=standalone credential; non-NULL=at most one active per group
  scope_type     VARCHAR(64),
  scope_id       VARCHAR(128),
  name           VARCHAR(128)                              NOT NULL,
  signing_key_id VARCHAR(64),
  expires_at     TIMESTAMPTZ                               NOT NULL,
  created_at     TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by     VARCHAR(128) DEFAULT ''                   NOT NULL,
  revoked_at     TIMESTAMPTZ,
  revoked_by     VARCHAR(128),
  CONSTRAINT pk_issued_credential PRIMARY KEY (id)
);

SELECT setval('issued_credential_id_seq', 10000);

CREATE UNIQUE INDEX uk_issued_credential_rotation_group
  ON issued_credential (rotation_group) WHERE rotation_group IS NOT NULL AND revoked_at IS NULL;
CREATE INDEX idx_issued_credential_subject_type_subject_id
  ON issued_credential (subject_type, subject_id) WHERE revoked_at IS NULL;
CREATE INDEX idx_issued_credential_scope_type_scope_id
  ON issued_credential (scope_type, scope_id);
CREATE INDEX idx_issued_credential_expires_at
  ON issued_credential (expires_at) WHERE revoked_at IS NULL;

CREATE TABLE pin
(
  id          BIGSERIAL                                NOT NULL,
  account_id  BIGINT                                   NOT NULL,
  target_type VARCHAR(32)                              NOT NULL,
  scene       VARCHAR(128)                             NOT NULL,
  targets     JSONB       DEFAULT '[]'::JSONB          NOT NULL,
  created_at  TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  updated_at  TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_pin PRIMARY KEY (id)
);

SELECT setval('pin_id_seq', 10000);

CREATE UNIQUE INDEX uk_pin_account_id_target_type_scene ON pin (account_id, target_type, scene);

CREATE TABLE project_space
(
  id              BIGSERIAL                                 NOT NULL,
  name            VARCHAR(128)                              NOT NULL,
  path            VARCHAR(128)                              NOT NULL,
  full_path       VARCHAR(255)                              NOT NULL,
  parent_ids      BIGINT[],
  parent_id       BIGINT       DEFAULT 0                    NOT NULL,
  visibility      VARCHAR(32)  DEFAULT 'PRIVATE'            NOT NULL,
  avatar_revision INT          DEFAULT 0                    NOT NULL,
  avatar_meta     JSONB,
  description     VARCHAR(255) DEFAULT ''                   NOT NULL,
  created_at      TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at      TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by      VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by      VARCHAR(128) DEFAULT ''                   NOT NULL,
  deleted_at      TIMESTAMPTZ,
  deleted_by      VARCHAR(128),
  CONSTRAINT pk_project_space PRIMARY KEY (id)
);

SELECT setval('project_space_id_seq', 10000);

CREATE UNIQUE INDEX uk_project_space_full_path ON project_space (full_path varchar_pattern_ops) WHERE deleted_at IS NULL;
CREATE INDEX idx_project_space_parent_id ON project_space (parent_id) WHERE deleted_at IS NULL;

CREATE TABLE project_space_member
(
  id         BIGSERIAL                                 NOT NULL,
  space_id   BIGINT                                    NOT NULL,
  account_id BIGINT                                    NOT NULL,
  role       VARCHAR(32)                               NOT NULL,
  created_at TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by VARCHAR(128) DEFAULT ''                   NOT NULL,
  CONSTRAINT pk_project_space_member PRIMARY KEY (id)
);

SELECT setval('project_space_member_id_seq', 10000);

CREATE UNIQUE INDEX uk_project_space_member_space_id_account_id ON project_space_member (space_id, account_id);
CREATE INDEX idx_project_space_member_account_id ON project_space_member (account_id) INCLUDE (space_id);

CREATE TABLE project
(
  id              BIGSERIAL                                 NOT NULL,
  root_space_id   BIGINT                                    NOT NULL,
  space_id        BIGINT                                    NOT NULL,
  name            VARCHAR(128)                              NOT NULL,
  path            VARCHAR(128)                              NOT NULL,
  full_path       VARCHAR(255)                              NOT NULL,
  visibility      VARCHAR(32)  DEFAULT 'PRIVATE'            NOT NULL,
  avatar_revision INT          DEFAULT 0                    NOT NULL,
  avatar_meta     JSONB,
  archived        BOOLEAN      DEFAULT FALSE                NOT NULL,
  description     VARCHAR(255) DEFAULT ''                   NOT NULL,
  created_at      TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at      TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by      VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by      VARCHAR(128) DEFAULT ''                   NOT NULL,
  deleted_at      TIMESTAMPTZ,
  deleted_by      VARCHAR(128),
  CONSTRAINT pk_project PRIMARY KEY (id)
);

SELECT setval('project_id_seq', 1000);

CREATE UNIQUE INDEX uk_project_full_path ON project (full_path) WHERE deleted_at IS NULL;
CREATE INDEX idx_project_space_id ON project (space_id);
CREATE INDEX idx_project_updated_at ON project (updated_at) WHERE deleted_at IS NULL;

CREATE TABLE project_star
(
  id         BIGSERIAL                                NOT NULL,
  account_id BIGINT                                   NOT NULL,
  project_id BIGINT                                   NOT NULL,
  created_at TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_project_star PRIMARY KEY (id)
);

SELECT setval('project_star_id_seq', 10000);

CREATE UNIQUE INDEX uk_project_star_account_id_project_id ON project_star (account_id, project_id);

CREATE TABLE project_member
(
  id         BIGSERIAL                                 NOT NULL,
  project_id BIGINT                                    NOT NULL,
  account_id BIGINT                                    NOT NULL,
  roles      JSONB        DEFAULT '[]'::JSONB          NOT NULL,
  created_at TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by VARCHAR(128) DEFAULT ''                   NOT NULL,
  CONSTRAINT pk_project_member PRIMARY KEY (id)
);

SELECT setval('project_member_id_seq', 10000);

CREATE UNIQUE INDEX uk_project_member_project_id_account_id ON project_member (project_id, account_id);
CREATE INDEX idx_project_member_account_id ON project_member (account_id) INCLUDE (project_id);
CREATE INDEX idx_project_member_roles ON project_member USING gin (roles);
