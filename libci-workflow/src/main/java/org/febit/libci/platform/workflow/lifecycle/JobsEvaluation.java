/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.state.JobStateCell;
import org.febit.libci.platform.workflow.contract.state.JobStateSpec;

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
        int skipped,
        boolean allSettled,
        boolean hasCriticalFailure,
        boolean hasCanceled,
        boolean hasCanceling
) {

    public static <J extends JobStateSpec> JobsEvaluation of(List<? extends JobStateCell<J>> jobs) {
        var total = jobs.size();
        var terminal = 0;
        var created = 0;
        var hasCriticalFailure = false;
        var hasCanceled = false;
        var hasCanceling = false;
        var skipped = 0;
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
                case SKIPPED -> skipped++;
                case CANCELING -> hasCanceling = true;
                case MANUAL, PENDING, PREPARING, SCHEDULED, RUNNING, DELAYED -> {
                }
            }
        }
        return JobsEvaluation.builder()
                .total(total)
                .terminal(terminal)
                .created(created)
                .skipped(skipped)
                .allSettled(terminal == total && !hasRetryingFailure)
                .hasCriticalFailure(hasCriticalFailure)
                .hasCanceled(hasCanceled)
                .hasCanceling(hasCanceling)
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

    public boolean hasSkipped() {
        return skipped > 0;
    }

    public boolean allSkipped() {
        return total > 0 && skipped == total;
    }

    public StageFate toFate() {
        // GitLab semantics: a canceled job fails on_success downstream but still allows always / on_failure.
        if (hasCriticalFailure || hasCanceled) {
            return StageFate.FAIL;
        }
        return StageFate.FINE;
    }
}
