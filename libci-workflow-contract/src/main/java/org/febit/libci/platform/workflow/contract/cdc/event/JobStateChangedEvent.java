/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc.event;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.state.JobState;

import org.jspecify.annotations.Nullable;

public record JobStateChangedEvent(
        @lombok.NonNull JobStub job,
        @lombok.NonNull JobState state,
        @Nullable JobState prev,
        long revision
) implements CdcEvent {

    public static JobStateChangedEvent of(JobStub job, JobState state, @Nullable JobState prev, long revision) {
        return new JobStateChangedEvent(job, state, prev, revision);
    }
}
