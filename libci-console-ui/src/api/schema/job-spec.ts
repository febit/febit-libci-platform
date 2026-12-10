/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface JobVariable {
  value: string;
  expand: boolean;
}

export interface JobRuleVariable {
  value: string;
}

export type InheritPolicy = boolean | string[];

export interface RuleChangesSpec {
  paths: string[];
  compare_to?: string | null;
}

export interface RuleExistsSpec {
  paths: string[];
  project?: string | null;
  ref?: string | null;
}

export type ArtifactsSpecWhen = "always" | "on_success" | "on_failure";
export type ArtifactsSpecAccess = "all" | "developer" | "none";
export type ArtifactsSpecReportKind =
  | "accessibility"
  | "annotations"
  | "api_fuzzing"
  | "browser_performance"
  | "coverage_report"
  | "codequality"
  | "container_scanning"
  | "coverage_fuzzing"
  | "cyclonedx"
  | "dast"
  | "dependency_scanning"
  | "dotenv"
  | "junit"
  | "load_performance"
  | "metrics"
  | "requirements"
  | "sast"
  | "secret_detection"
  | "terraform";

export interface ArtifactsSpec {
  name: string;
  public: boolean;
  untracked: boolean;
  when: ArtifactsSpecWhen;
  access: ArtifactsSpecAccess;
  paths: string[];
  exclude: string[];
  reports: Partial<Record<ArtifactsSpecReportKind, unknown>>;
  expire_in?: string | null;
  expose_as?: string | null;
}

export type PeriodDuration = string;

// oxlint-disable-next-line no-redeclare -- interface + namespace merge, not a duplicate
export interface JobSpec {
  name: string;
  stage: string;
  image: JobSpec.Image;
  services: JobSpec.Service[];

  tags: string[];
  inherit: JobSpec.Inherit;
  timeout: PeriodDuration;
  when: JobSpec.When;

  allow_failure: JobSpec.AllowFailure;
  retry: JobSpec.Retry;

  id_tokens: Record<string, JobSpec.IdToken>;

  parallel?: JobSpec.Parallel | null;
  before_script: string[];
  script: string[];
  after_script: string[];

  start_in?: PeriodDuration | null;
  hooks: JobSpec.Hooks;
  interruptible: boolean;

  run?: JobSpec.Func[] | null;

  variables: Record<string, JobVariable>;

  environment?: JobSpec.Env | null;
  coverage?: string | null;
  resource_group?: string | null;
  manual_confirmation?: string | null;

  artifacts?: ArtifactsSpec | null;
  cache?: JobSpec.Cache | null;

  release?: JobSpec.Release | null;
  trigger?: JobSpec.Trigger | null;
  secrets?: Record<string, JobSpec.Secret> | null;
  pages?: JobSpec.Pages | null;

  rules: JobSpec.Rule[];

  needs?: JobSpec.Need[] | null;
  dependencies?: string[] | null;
}

export declare namespace JobSpec {
  export type When = "on_success" | "manual" | "always" | "on_failure" | "delayed" | "never";

  export type CachePolicy = "pull" | "push" | "pull-push";

  export type CacheWhen = "always" | "on_success" | "on_failure";

  export type EnvAction = "start" | "prepare" | "stop" | "verify" | "access";

  export type ImagePullPolicy = "always" | "if-not-present" | "never";

  export type ReleaseAssetLinkType = "other" | "runbook" | "image" | "package";

  export type RetryWhen =
    | "always"
    | "unknown_failure"
    | "script_failure"
    | "api_failure"
    | "stuck_or_timeout_failure"
    | "runner_system_failure"
    | "runner_unsupported"
    | "stale_schedule"
    | "job_execution_timeout"
    | "archived_failure"
    | "unmet_prerequisites"
    | "scheduler_failure"
    | "data_integrity_failure";

  export type TriggerStrategy = "depend" | "mirror";

  export interface AllowFailure {
    value?: boolean | null;
    exit_codes: number[];
  }

  export interface CacheKey {
    value?: string | null;
    prefix?: string | null;
    files: string[];
  }

  export interface Cache {
    key: CacheKey;
    untracked: boolean;
    unprotect: boolean;
    when: CacheWhen;
    policy: CachePolicy;
    paths: string[];
    fallback_keys: string[];
  }

  export interface EnvKubernetes {
    agent?: string | null;
    namespace?: string | null;
    flux_resource_path?: string | null;
  }

  export interface Env {
    name: string;
    action: EnvAction;
    deployment_tier?: string | null;
    url?: string | null;
    on_stop?: string | null;
    auto_stop_in?: PeriodDuration | null;
    kubernetes?: EnvKubernetes | null;
  }

  export interface Hooks {
    pre_get_sources_script?: string[] | null;
  }

  export interface IdToken {
    aud: string[];
  }

  export interface ImageDocker {
    platform?: string | null;
    user?: string | null;
  }

  export interface ImageKubernetes {
    user?: string | null;
  }

  export interface Image {
    name?: string | null;
    pull_policy?: ImagePullPolicy[] | null;
    docker?: ImageDocker | null;
    kubernetes?: ImageKubernetes | null;
    entrypoint?: string[] | null;
  }

  export interface Inherit {
    default: InheritPolicy;
    variables: InheritPolicy;
  }

  export type ParallelMatrix = Record<string, string[]>;

  export interface Parallel {
    matrix: ParallelMatrix[];
  }

  export interface ReleaseAssetLink {
    name?: string | null;
    url?: string | null;
    filepath?: string | null;
    link_type?: ReleaseAssetLinkType | null;
  }

  export interface ReleaseAssets {
    links: ReleaseAssetLink[];
  }

  export interface Release {
    tag_name?: string | null;
    tag_message?: string | null;
    name?: string | null;
    description?: string | null;
    ref?: string | null;
    milestones?: string[] | null;
    released_at?: string | null;
    assets?: ReleaseAssets | null;
  }

  export interface Retry {
    max: number;
    when: RetryWhen[];
    exit_codes: number[];
  }

  export interface SecretVaultEngine {
    name?: string | null;
    path?: string | null;
  }

  export interface SecretVault {
    secret?: string | null;
    engine?: SecretVaultEngine | null;
    path?: string | null;
    field?: string | null;
  }

  export interface SecretGcpSecretManager {
    name?: string | null;
    version?: string | null;
  }

  export interface SecretAzureKeyVault {
    name?: string | null;
    version?: string | null;
  }

  export interface Secret {
    vault?: SecretVault | null;
    gcp_secret_manager?: SecretGcpSecretManager | null;
    azure_key_vault?: SecretAzureKeyVault | null;
    file?: boolean | null;
    token?: string | null;
  }

  export interface Service {
    name: string;
    alias?: string[] | null;
    entrypoint?: string[] | null;
    command?: string[] | null;
  }

  export interface Func {
    name: string;
    script?: string | null;
    func?: string | null;
    inputs?: Record<string, string> | null;
    env?: Record<string, string> | null;
  }

  export interface TriggerForward {
    yaml_variables?: boolean | null;
    pipeline_variables?: boolean | null;
  }

  export interface TriggerInclude {
    local?: string | null;
    project?: string | null;
    ref?: string | null;
    file?: string[] | null;
    template?: string | null;
    artifact?: string | null;
    job?: string | null;
    inputs: Record<string, unknown>;
  }

  export interface Trigger {
    project?: string | null;
    branch?: string | null;
    include: TriggerInclude[];
    strategy?: TriggerStrategy | null;
    forward?: TriggerForward | null;
    inputs: Record<string, unknown>;
  }

  export interface Pages {
    enabled?: boolean | null;
    publish?: string | null;
    path_prefix?: string | null;
    expire_in?: PeriodDuration | null;
  }

  export interface Need {
    project?: string | null;
    ref?: string | null;
    pipeline?: string | null;
    job?: string | null;
    parallel?: Parallel | null;
    artifacts?: boolean | null;
    optional?: boolean | null;
  }

  export interface Rule {
    if?: string | null;
    changes: RuleChangesSpec;
    exists: RuleExistsSpec;
    when: When;
    allow_failure: AllowFailure;
    needs?: Need[] | null;
    variables?: Record<string, JobRuleVariable> | null;
    interruptible?: boolean | null;
  }
}
