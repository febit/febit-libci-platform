/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/jobSpec keys must stay identical to zh-CN.ts (guarded by test).
export default {
  jobSpec: {
    empty: {
      none: "No job definition",
      notSpecified: "Not specified",
    },
    props: {
      afterScript: {
        label: "after_script (runs after the job)",
      },
      allowFailure: {
        break: {
          label: "Job failure will interrupt the pipeline",
        },
        exitCodesIgnored: {
          label: "(only exit codes {codes} are ignored)",
        },
        label: "Allow failure",
        noBreak: {
          label: "Job failure will not interrupt the pipeline",
        },
      },
      artifacts: {
        archiveName: {
          label: "Archive name",
        },
        collectWhen: {
          label: "Collect when",
        },
        exclude: {
          label: "Exclude",
        },
        expire: {
          label: "Retain artifacts for",
        },
        label: "Build artifacts",
        paths: {
          label: "Artifact paths",
        },
        reports: {
          label: "Reports",
        },
      },
      beforeScript: {
        label: "before_script (runs before the job)",
      },
      cache: {
        key: {
          label: "Cache key",
        },
        label: "Cache",
        paths: {
          label: "Cache paths",
        },
        policy: {
          label: "Policy",
        },
        pull: {
          label: "Pull only",
        },
        pullPush: {
          label: "Pull and push",
        },
        push: {
          label: "Push only",
        },
        when: {
          label: "Effective when",
        },
      },
      coverage: {
        label: "Coverage regex",
      },
      environment: {
        action: {
          label: "Action",
        },
        label: "Deployment target environment",
        name: {
          label: "Environment name",
        },
        prepare: {
          label: "Prepare environment",
        },
        start: {
          label: "Start environment",
        },
        stop: {
          label: "Stop environment",
        },
        stopTask: {
          label: "Stop task",
        },
        url: {
          label: "URL",
        },
      },
      idTokens: {
        label: "OIDC identity token",
      },
      image: {
        label: "Container image",
      },
      interruptible: {
        label: "Interruptible",
      },
      needs: {
        label: "Upstream jobs (DAG deps)",
      },
      pages: {
        pathPrefix: {
          label: "Path prefix",
        },
        publish: {
          label: "Publish to GitLab Pages",
        },
      },
      parallel: {
        config: {
          label: "Parallel config: {value}",
        },
        dimension: {
          label: "Dimension {n}",
        },
        matrix: {
          label: "Matrix build ({count} combinations)",
        },
        runs: {
          label: "Start {n} jobs in parallel",
        },
        runsSimple: {
          label: "Start {n} jobs in parallel",
        },
      },
      release: {
        description: {
          label: "Description",
        },
        label: "GitLab Release",
        milestones: {
          label: "Milestones",
        },
        ref: {
          label: "Source ref",
        },
        tag: {
          label: "Release tag",
        },
      },
      resourceGroup: {
        label: "Resource group (serializes the group)",
      },
      retryMax: {
        label: "Retry up to {n} times",
      },
      rules: {
        allowFailure: {
          label: "Allow failure",
        },
        blockPipeline: {
          label: "Blocks pipeline",
        },
        default: {
          label: "Default (takes effect with no matching condition)",
        },
        hint: "Rules are matched top-down; the first match takes effect.",
        index: {
          label: "Rule {n}",
        },
        when: {
          always: {
            label: "Regardless of outcome",
          },
          delayed: {
            label: "Delayed",
          },
          manual: {
            label: "Manual trigger",
          },
          never: {
            label: "Never",
          },
          on: {
            label: "Run on success",
          },
          onFailure: {
            label: "Run on failure",
          },
        },
      },
      script: {
        label: "script (main)",
      },
      scripts: {
        label: "Job scripts",
      },
      secrets: {
        label: "Secrets (Vault / File)",
      },
      services: {
        label: "Service containers (e.g. DB, cache)",
      },
      startIn: {
        label: "Delayed start (when: delayed)",
      },
      tags: {
        label: "Runner tags (must all match)",
      },
      timeout: {
        label: "Job timeout (overrides project / pipeline)",
      },
      trigger: {
        branch: {
          label: "Branch",
        },
        condition: {
          label: "Trigger condition",
        },
        label: "Trigger a child pipeline (cross-project)",
        project: {
          label: "Downstream project",
        },
        strategy: {
          label: "Strategy",
        },
      },
      untrackedFiles: {
        label: "Untracked files",
      },
      variables: {
        label: "CI variables for this job",
      },
      when: {
        always: {
          desc: "Runs regardless of previous job outcome",
          label: "Regardless of outcome",
        },
        default: {
          desc: "Default behavior when unspecified",
          label: "When previous job succeeds",
        },
        delayed: {
          desc: "Starts at the specified time",
          label: "Delayed",
        },
        manual: {
          desc: "Requires a manual click to run",
          label: "Manual trigger",
        },
        never: {
          desc: "Never runs this job",
          label: "Never",
        },
        notSpecified: {
          label: "Not specified",
        },
        onFailure: {
          desc: "Runs only when the previous job fails",
          label: "When previous job fails",
        },
        onSuccess: {
          desc: "Runs only when the previous job succeeds",
          label: "When previous job succeeds",
        },
      },
    },
    section: {
      delivery: {
        label: "Delivery",
        sub: {
          label: "Environment, artifacts, cache and release",
        },
      },
      exec: {
        label: "Execution",
        sub: {
          label: "Image, services, scripts and timeout",
        },
      },
      flow: {
        label: "Flow control",
        sub: {
          label: "Timing, dependencies, parallel and rules",
        },
      },
    },
  },
};
