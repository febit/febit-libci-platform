CREATE SCHEMA IF NOT EXISTS "workflow";
SET search_path TO "workflow";

CREATE TABLE pipeline_plan
(
  id            BIGSERIAL                                 NOT NULL,
  project_id    BIGINT                                    NOT NULL,
  git_repo_id   BIGINT                                    NOT NULL,
  ref           VARCHAR(128)                              NOT NULL,
  commit_sha    VARCHAR(64)                               NOT NULL,
  commit_title  VARCHAR(512) DEFAULT ''                   NOT NULL,
  source        VARCHAR(32)  DEFAULT 'api'                NOT NULL,
  name          VARCHAR(128) DEFAULT ''                   NOT NULL,
  entry         VARCHAR(128)                              NOT NULL,
  event_id      VARCHAR(128),
  stage_count   INT          DEFAULT 0                    NOT NULL,
  job_count     INT          DEFAULT 0                    NOT NULL,
  stages        JSONB        DEFAULT '[]'::JSONB          NOT NULL,
  relations     JSONB        DEFAULT '[]'::JSONB          NOT NULL,
  inputs        JSONB        DEFAULT '{}'::JSONB          NOT NULL,
  declared_vars JSONB        DEFAULT '{}'::JSONB          NOT NULL,
  options       JSONB        DEFAULT '{}'::JSONB          NOT NULL,
  created_at    TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at    TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_pipeline_plan PRIMARY KEY (id)
);

SELECT setval('pipeline_plan_id_seq', 10000);

CREATE UNIQUE INDEX uk_pipeline_plan_git_repo_id_event_id ON pipeline_plan (git_repo_id, event_id);
CREATE INDEX idx_pipeline_plan_project_id ON pipeline_plan (project_id);
CREATE INDEX idx_pipeline_plan_git_repo_id_ref ON pipeline_plan (git_repo_id, ref);

CREATE TABLE job_plan
(
  id               BIGSERIAL                                NOT NULL,
  iid              INT                                      NOT NULL,
  project_id       BIGINT                                   NOT NULL,
  pipeline_plan_id BIGINT                                   NOT NULL,
  git_repo_id      BIGINT                                   NOT NULL,
  name             VARCHAR(128)                             NOT NULL,
  slug             VARCHAR(128)                             NOT NULL,
  stage_iid        INT                                      NOT NULL,
  stage            VARCHAR(128)                             NOT NULL,
  matrix_iid       INT         DEFAULT 0                    NOT NULL,
  matrix_total     INT         DEFAULT 1                    NOT NULL,
  matrix_vars      JSONB       DEFAULT '[]'::JSONB          NOT NULL,
  spec             JSONB                                    NOT NULL,
  relations        JSONB       DEFAULT '[]'::JSONB          NOT NULL,
  dependencies     JSONB       DEFAULT '[]'::JSONB          NOT NULL,
  vars             JSONB       DEFAULT '[]'::JSONB          NOT NULL,
  attrs            JSONB       DEFAULT '{}'::JSONB          NOT NULL,
  created_at       TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  updated_at       TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_job_plan PRIMARY KEY (id),
  CONSTRAINT ck_job_plan_matrix CHECK (matrix_iid >= 0 AND matrix_iid < matrix_total)
);

SELECT setval('job_plan_id_seq', 10000);

CREATE UNIQUE INDEX uk_job_plan_pipeline_plan_id_iid ON job_plan (pipeline_plan_id, iid);

CREATE TABLE pipeline
(
  id              BIGSERIAL                                 NOT NULL,
  project_id      BIGINT                                    NOT NULL,
  plan_id         BIGINT                                    NOT NULL,
  iid             INT                                       NOT NULL,
  git_repo_id     BIGINT                                    NOT NULL,
  status          VARCHAR(32)  DEFAULT 'created'            NOT NULL,
  status_revision BIGINT       DEFAULT 0                    NOT NULL,
  stage_count     INT          DEFAULT 0                    NOT NULL,
  started_at      TIMESTAMPTZ,
  completed_at    TIMESTAMPTZ,
  failure_reason  VARCHAR(1024),
  triggered_by    VARCHAR(128) DEFAULT ''                   NOT NULL,
  canceled_by     VARCHAR(128) DEFAULT ''                   NOT NULL,
  created_at      TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  updated_at      TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_pipeline PRIMARY KEY (id)
)
  WITH (fillfactor = 90);

SELECT setval('pipeline_id_seq', 1000);

CREATE UNIQUE INDEX uk_pipeline_project_id_iid ON pipeline (project_id, iid DESC);
CREATE INDEX idx_pipeline_plan_id_iid ON pipeline (plan_id, iid DESC);
CREATE INDEX idx_pipeline_git_repo_id_iid ON pipeline (git_repo_id, iid DESC);
CREATE INDEX idx_pipeline_project_id_status ON pipeline (project_id, status);

CREATE TABLE stage
(
  id              UUID                                     NOT NULL,
  project_id      BIGINT                                   NOT NULL,
  pipeline_id     BIGINT                                   NOT NULL,
  stage_iid       INT                                      NOT NULL,
  name            VARCHAR(128),
  status          VARCHAR(32) DEFAULT 'waiting'            NOT NULL,
  status_revision BIGINT      DEFAULT 0                    NOT NULL,
  started_at      TIMESTAMPTZ,
  completed_at    TIMESTAMPTZ,
  created_at      TIMESTAMPTZ                              NOT NULL,
  updated_at      TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_stage PRIMARY KEY (id),
  CONSTRAINT ck_stage_id_created_at CHECK (common.uuidv7_matches_created_at(id, created_at))
)
  WITH (fillfactor = 90);

CREATE UNIQUE INDEX uk_stage_pipeline_id_stage_iid ON stage (pipeline_id, stage_iid);

CREATE TABLE job
(
  id               BIGSERIAL                                NOT NULL,
  project_id       BIGINT                                   NOT NULL,
  git_repo_id      BIGINT                                   NOT NULL,
  pipeline_id      BIGINT                                   NOT NULL,
  pipeline_plan_id BIGINT                                   NOT NULL,
  job_plan_id      BIGINT                                   NOT NULL,
  iid              INT                                      NOT NULL,
  name             VARCHAR(128),
  stage_iid        INT,
  stage_name       VARCHAR(128),
  created_at       TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_job PRIMARY KEY (id)
);

SELECT setval('job_id_seq', 1000);

CREATE UNIQUE INDEX uk_job_pipeline_id_iid ON job (pipeline_id, iid);
CREATE INDEX idx_job_pipeline_plan_id ON job (pipeline_plan_id);
CREATE INDEX idx_job_job_plan_id ON job (job_plan_id);
CREATE INDEX idx_job_project_id_id ON job (project_id, id DESC);
CREATE INDEX idx_job_git_repo_id_id ON job (git_repo_id, id DESC);

CREATE TABLE job_attempt
(
  id                  UUID                                      NOT NULL,
  project_id          BIGINT                                    NOT NULL,
  pipeline_id         BIGINT                                    NOT NULL,
  stage_iid           INT                                       NOT NULL,
  job_id              BIGINT                                    NOT NULL,
  job_plan_id         BIGINT                                    NOT NULL,
  job_iid             INT                                       NOT NULL,
  attempt             INT          DEFAULT 1                    NOT NULL,
  latest              BOOLEAN      DEFAULT FALSE                NOT NULL,
  failure_allowed     BOOLEAN      DEFAULT FALSE                NOT NULL,
  status              VARCHAR(32)  DEFAULT 'created'            NOT NULL,
  status_revision     BIGINT       DEFAULT 0                    NOT NULL,
  runner_id           BIGINT,
  scheduled_at        TIMESTAMPTZ,
  started_at          TIMESTAMPTZ,
  manual_confirmed_at TIMESTAMPTZ,
  manual_confirmed_by VARCHAR(128) DEFAULT ''                   NOT NULL,
  canceled_by         VARCHAR(128) DEFAULT ''                   NOT NULL,
  completed_at        TIMESTAMPTZ,
  exit_code           INT,
  trace_size_bytes    BIGINT,
  trace_checksum      VARCHAR(64),
  failure_reason      VARCHAR(1024),
  created_at          TIMESTAMPTZ                               NOT NULL,
  updated_at          TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_job_attempt PRIMARY KEY (id),
  CONSTRAINT ck_job_attempt_id_created_at CHECK (common.uuidv7_matches_created_at(id, created_at)),
  CONSTRAINT ck_job_attempt_attempt CHECK (attempt >= 1),
  CONSTRAINT ck_job_attempt_status_revision CHECK (status_revision >= 0),
  CONSTRAINT ck_job_attempt_time_order
    CHECK (completed_at IS NULL OR started_at IS NULL OR completed_at >= started_at)
)
  WITH (fillfactor = 90);

CREATE UNIQUE INDEX uk_job_attempt_job_id_attempt ON job_attempt (job_id, attempt);
CREATE UNIQUE INDEX uk_job_attempt_job_id ON job_attempt (job_id) WHERE latest;
CREATE UNIQUE INDEX uk_job_attempt_pipeline_id_job_iid_attempt ON job_attempt (pipeline_id, job_iid, attempt);
CREATE INDEX idx_job_attempt_pipeline_id_stage_iid ON job_attempt (pipeline_id, stage_iid);
CREATE INDEX idx_job_attempt_runner_id ON job_attempt (runner_id) WHERE status = 'running';

CREATE OR REPLACE FUNCTION workflow.sync_job_attempt_latest()
  RETURNS TRIGGER AS
$$
DECLARE
  v_job_ids BIGINT[];
BEGIN
  SELECT array_agg(DISTINCT job_id)
  INTO v_job_ids
  FROM NEW_ROWS;

  PERFORM id
  FROM workflow.job_attempt
  WHERE job_id = ANY (v_job_ids)
    FOR UPDATE;

  UPDATE workflow.job_attempt t
  SET latest = FALSE
  FROM (SELECT job_id, max(attempt) AS max_attempt
        FROM workflow.job_attempt
        WHERE job_id = ANY (v_job_ids)
        GROUP BY job_id) mx
  WHERE t.job_id = mx.job_id
    AND t.latest = TRUE
    AND t.attempt != mx.max_attempt;

  UPDATE workflow.job_attempt t
  SET latest = TRUE
  FROM (SELECT job_id, max(attempt) AS max_attempt
        FROM workflow.job_attempt
        WHERE job_id = ANY (v_job_ids)
        GROUP BY job_id) mx
  WHERE t.job_id = mx.job_id
    AND t.attempt = mx.max_attempt
    AND t.latest = FALSE;

  RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_job_attempt_after_insert
  AFTER INSERT
  ON workflow.job_attempt
  REFERENCING new TABLE AS NEW_ROWS
  FOR EACH STATEMENT
EXECUTE FUNCTION workflow.sync_job_attempt_latest();

CREATE TABLE job_artifact
(
  id             UUID                                     NOT NULL,
  job_attempt_id UUID                                     NOT NULL,
  job_attempt    INT                                      NOT NULL,
  pipeline_id    BIGINT                                   NOT NULL,
  job_id         BIGINT                                   NOT NULL,
  size           BIGINT      DEFAULT 0                    NOT NULL,
  dotenv_reports JSONB       DEFAULT '[]'::JSONB          NOT NULL,
  file_name      VARCHAR(255),
  format         VARCHAR(32),
  type           VARCHAR(32),
  expire_in      VARCHAR(32),
  checksum       VARCHAR(128),
  store_path     VARCHAR(255),
  created_at     TIMESTAMPTZ                              NOT NULL,
  updated_at     TIMESTAMPTZ DEFAULT current_timestamp(3) NOT NULL,
  CONSTRAINT pk_job_artifact PRIMARY KEY (id),
  CONSTRAINT ck_job_artifact_id_created_at CHECK (common.uuidv7_matches_created_at(id, created_at))
);

CREATE INDEX idx_job_artifact_job_attempt_id ON job_artifact (job_attempt_id);
CREATE INDEX idx_job_artifact_job_id_job_attempt ON job_artifact (job_id, job_attempt);
