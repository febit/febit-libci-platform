/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.JobStateCell;

public record JobStateRecord(
        JobStub key,
        JobState value,
        long version
) implements JobStateCell<JobState> {

    public static JobStateRecord of(JobStub key, JobState value, long version) {
        return new JobStateRecord(key, value, version);
    }

    @Override
    public JobStateCell<JobState> withValue(JobState next) {
        return new JobStateRecord(key, next, version);
    }

    @Override
    public JobStateCell<JobState> withVersion(long version) {
        return new JobStateRecord(key, value, version);
    }
}
