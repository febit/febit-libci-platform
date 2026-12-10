/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;

import lombok.AccessLevel;

import java.util.List;

@lombok.Builder(
        builderClassName = "Builder",
        access = AccessLevel.PRIVATE
)
public record JobsEvaluation(
        int total,
        int terminal,
        int created,
        boolean allFinalTerminal,
        boolean hasCriticalFailure,
        boolean hasCanceled,
        boolean hasCanceling,
        boolean hasSkipped
) {

    public static JobsEvaluation evaluate(List<JobStateRecord> jobs) {
        var total = jobs.size();
        var terminal = 0;
        var created = 0;
        var hasCriticalFailure = false;
        var hasCanceled = false;
        var hasCanceling = false;
        var hasSkipped = false;
        var hasRetryingFailure = false;

        for (var job : jobs) {
            var jobState = job.value();
            if (jobState.isTerminal()) {
                terminal++;
            }
            switch (jobState.status()) {
                case CREATED -> created++;
                case SUCCESS -> {
                }
                case FAILED -> {
                    if (jobState.shouldRetry()) {
                        hasRetryingFailure = true;
                    } else if (!jobState.failureAllowed()) {
                        hasCriticalFailure = true;
                    }
                }
                case CANCELED -> hasCanceled = true;
                case SKIPPED -> hasSkipped = true;
                case CANCELING -> hasCanceling = true;
                case MANUAL, PENDING, PREPARING, SCHEDULED, RUNNING, DELAYED -> {
                }
            }
        }
        return JobsEvaluation.builder()
                .total(total)
                .terminal(terminal)
                .created(created)
                .allFinalTerminal(terminal == total && !hasRetryingFailure)
                .hasCriticalFailure(hasCriticalFailure)
                .hasCanceled(hasCanceled)
                .hasCanceling(hasCanceling)
                .hasSkipped(hasSkipped)
                .build();
    }

    public boolean isEmpty() {
        return total == 0;
    }

    public boolean allTerminal() {
        return terminal == total;
    }

    public boolean allCreated() {
        return total > 0 && created == total;
    }

    public int nonTerminalCount() {
        return total - terminal;
    }

    public StageFate toFate() {
        if (hasCriticalFailure) {
            return StageFate.FAIL;
        }
        if (hasCanceled) {
            // GitLab semantics: a canceled job fails on_success downstream but still allows always / on_failure.
            return StageFate.FAIL;
        }
        return StageFate.FINE;
    }
}
