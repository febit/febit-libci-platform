/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.common.etcd.store.KVRecord;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.state.JobState;

import org.jspecify.annotations.Nullable;

import java.util.Optional;

public record JobStateRecord(
        JobStub key,
        @lombok.With JobState value,
        @lombok.With long revision
) implements KVRecord<JobStub, JobState> {

    public static JobStateRecord of(JobStub key, JobState value, long revision) {
        return new JobStateRecord(key, value, revision);
    }

    public static JobStateRecord of(KVRecord<JobStub, JobState> src) {
        return of(src.key(), src.value(), src.revision());
    }

    @Nullable
    public static JobStateRecord of(Optional<KVRecord<JobStub, JobState>> src) {
        return src.map(JobStateRecord::of)
                .orElse(null);
    }

    public JobAttemptStub attempt() {
        return JobAttemptStub.of(key, value.attempt());
    }

    public JobAttemptStatus status() {
        return value.status();
    }

    public boolean isScheduled() {
        return value.isScheduled();
    }

    public boolean isTerminal() {
        return value.isTerminal();
    }
}
