CREATE SCHEMA IF NOT EXISTS "git";
SET
search_path TO "git";

CREATE TABLE git_instance
(
  id                 BIGSERIAL                                 NOT NULL,
  slug               VARCHAR(128)                              NOT NULL,
  enabled            BOOLEAN      DEFAULT FALSE                NOT NULL,
  name               VARCHAR(128)                              NOT NULL,
  kind               VARCHAR(64)                               NOT NULL,
  cmdb_uid           VARCHAR(64),
  quick_link_enabled BOOLEAN      DEFAULT FALSE                NOT NULL,
  base_urls          JSONB        DEFAULT '{}'::JSONB          NOT NULL,
  admin_credential   JSONB,
  oauth_credential   JSONB,
  quick_link_config  JSONB        DEFAULT '{}'::JSONB          NOT NULL,
  description        VARCHAR(255) DEFAULT ''                   NOT NULL,
  created_at         TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at         TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by         VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by         VARCHAR(128) DEFAULT ''                   NOT NULL,
  deleted_at         TIMESTAMPTZ,
  deleted_by         VARCHAR(128),
  CONSTRAINT pk_git_instance PRIMARY KEY (id)
);

SELECT setval('git_instance_id_seq', 10000);

CREATE UNIQUE INDEX uk_git_instance_slug ON git_instance (slug) WHERE deleted_at IS NULL;

CREATE TABLE git_repo
(
  id                  BIGSERIAL                                 NOT NULL,
  project_id          BIGINT                                    NOT NULL,
  instance_id         BIGINT                                    NOT NULL,
  path                VARCHAR(128)                              NOT NULL,
  archived            BOOLEAN      DEFAULT FALSE                NOT NULL,
  name                VARCHAR(128),
  source_attrs        JSONB        DEFAULT '{}'::JSONB          NOT NULL,
  url_ssh             VARCHAR(255),
  url_http            VARCHAR(255),
  url_https           VARCHAR(255),
  cmdb_uid            VARCHAR(64),
  default_branch      VARCHAR(128) DEFAULT 'main'               NOT NULL,
  description         VARCHAR(255) DEFAULT ''                   NOT NULL,
  ssh_key_credential  JSONB,
  password_credential JSONB,
  created_at          TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at          TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by          VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by          VARCHAR(128) DEFAULT ''                   NOT NULL,
  archived_at         TIMESTAMPTZ,
  archived_by         VARCHAR(128),
  deleted_at          TIMESTAMPTZ,
  deleted_by          VARCHAR(128),
  CONSTRAINT pk_git_repo PRIMARY KEY (id)
);

SELECT setval('git_repo_id_seq', 10000);

CREATE UNIQUE INDEX uk_git_repo_instance_id_path ON git_repo (instance_id, path) WHERE deleted_at IS NULL;
CREATE INDEX idx_git_repo_project_id_name ON git_repo (project_id, name) WHERE deleted_at IS NULL;

CREATE TABLE git_repo_star
(
  id         BIGSERIAL                                NOT NULL,
  account_id BIGINT                                   NOT NULL,
  repo_id    BIGINT                                   NOT NULL,
  created_at TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_git_repo_star PRIMARY KEY (id)
);

SELECT setval('git_repo_star_id_seq', 10000);

CREATE UNIQUE INDEX uk_git_repo_star_account_id_repo_id ON git_repo_star (account_id, repo_id);

CREATE TABLE git_webhook
(
  id            BIGSERIAL                                 NOT NULL,
  project_id    BIGINT                                    NOT NULL,
  repo_id       BIGINT                                    NOT NULL,
  name          VARCHAR(64),
  enabled       BOOLEAN      DEFAULT TRUE                 NOT NULL,
  events        JSONB        DEFAULT '[]'::JSONB          NOT NULL,
  refs_include  JSONB        DEFAULT '[]'::JSONB          NOT NULL,
  refs_exclude  JSONB        DEFAULT '[]'::JSONB          NOT NULL,
  token_version INT          DEFAULT 0                    NOT NULL,
  created_at    TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at    TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  created_by    VARCHAR(128) DEFAULT ''                   NOT NULL,
  updated_by    VARCHAR(128) DEFAULT ''                   NOT NULL,
  deleted_at    TIMESTAMPTZ,
  deleted_by    VARCHAR(128),
  CONSTRAINT pk_git_webhook PRIMARY KEY (id),
  CONSTRAINT ck_git_webhook_name CHECK (name IS NULL OR name <> '')
);

SELECT setval('git_webhook_id_seq', 10000);

CREATE UNIQUE INDEX uk_git_webhook_repo_id_name ON git_webhook (repo_id, name) WHERE deleted_at IS NULL;

CREATE TABLE git_commit
(
  id              BIGSERIAL                                NOT NULL,
  repo_id         BIGINT                                   NOT NULL,
  sha             VARCHAR(64)                              NOT NULL,
  short_sha       VARCHAR(16)                              NOT NULL,
  title           VARCHAR(512)                             NOT NULL,
  message         TEXT                                     NOT NULL,
  author_name     VARCHAR(128),
  author_email    VARCHAR(256),
  authored_at     TIMESTAMPTZ,
  committer_name  VARCHAR(128),
  committer_email VARCHAR(256),
  committed_at    TIMESTAMPTZ,
  stats           JSONB       DEFAULT '{}'::JSONB          NOT NULL,
  created_at      TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_git_commit PRIMARY KEY (id),
  CONSTRAINT uk_git_commit_repo_id_sha UNIQUE (repo_id, sha)
);

SELECT setval('git_commit_id_seq', 10000);

CREATE INDEX idx_git_commit_repo_id_committed_at ON git_commit (repo_id, committed_at DESC);

CREATE TABLE git_ref
(
  id            BIGSERIAL                                NOT NULL,
  repo_id       BIGINT                                   NOT NULL,
  project_id    BIGINT                                   NOT NULL,
  kind          VARCHAR(16)                              NOT NULL,
  name          VARCHAR(255)                             NOT NULL,
  commit_sha    VARCHAR(64)                              NOT NULL,
  commit_title  VARCHAR(512),
  commit_author VARCHAR(128),
  committed_at  TIMESTAMPTZ,
  last_seen_at  TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  created_at    TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  updated_at    TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_git_ref PRIMARY KEY (id)
);

SELECT setval('git_ref_id_seq', 10000);

CREATE UNIQUE INDEX uk_git_ref_repo_id_kind_name ON git_ref (repo_id, kind, name);
