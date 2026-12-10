/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/job keys must stay identical to zh-CN.ts (guarded by test).
export default {
  job: {
    action: {
      cancel: {
        confirm: "Cancel?",
        tooltip: "Only pending or running jobs can be canceled",
      },
      manual: {
        hint: "Confirm to release the job to scheduling; reject to cancel it",
      },
      retry: {
        confirm: "Retry?",
        pipelineNotRetryable: {
          tooltip: "Only running, failed, or canceled pipelines can be retried",
        },
        tooltip: "Only failed or canceled jobs can be retried",
      },
      run: {
        confirm: "Release this job?",
      },
      reject: {
        confirm: "Reject this job? This has the same effect as canceling it; downstream jobs won't run.",
      },
    },
    empty: {
      none: "No jobs yet",
      noMatch: "No jobs match the filters.",
    },
    feedback: {
      cancel: {
        success: "The job has been canceled.",
      },
      reject: {
        success: "The job has been rejected.",
      },
      retry: {
        success: "Retry submitted; a new run record is being created.",
      },
      run: {
        success: "Run submitted; the job will start shortly.",
      },
    },
    filters: {
      gitRepo: {
        placeholder: "All",
      },
    },
    lifecycle: {
      create: {
        label: "Initializing",
      },
      result: {
        label: "Finished",
      },
      running: {
        label: "Running",
      },
      scheduled: {
        label: "Scheduled",
      },
    },
    props: {
      commit: {
        label: "Commit",
      },
      gitRepo: {
        label: "Git repo",
      },
      id: {
        label: "Job ID",
      },
      iid: {
        label: "No.",
      },
      included: {
        label: "Included",
      },
      name: {
        label: "Name",
      },
      pipeline: {
        label: "Pipeline",
      },
      pipelinePlan: {
        label: "Pipeline plan",
      },
      project: {
        label: "Project",
      },
      queuedDuration: {
        label: "{duration}",
      },
      retryCount: {
        label: "Attempt #{n}",
      },
      stage: {
        label: "Stage",
      },
    },
    status: {
      manualConfirm: {
        label: "Manual confirmation required",
      },
      noAttempt: {
        label: "No attempts",
      },
      queued: {
        label: "Queued {duration}",
      },
      waitManualConfirm: {
        label: "Waiting for manual confirmation",
      },
      waitingRunner: {
        label: "Waiting for Runner assignment",
      },
    },
  },
};
