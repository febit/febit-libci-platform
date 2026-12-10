/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc.event;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.state.JobState;

/**
 * The job state key was removed (cleanup / reclaim), carrying the last state before deletion.
 */
public record JobStateRemovedEvent(
        @lombok.NonNull JobStub job,
        @lombok.NonNull JobState state,
        long revision
) implements CdcEvent {

    public static JobStateRemovedEvent of(JobStub job, JobState state, long revision) {
        return new JobStateRemovedEvent(job, state, revision);
    }
}
