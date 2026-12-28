/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;

public interface JobStateCell<J extends JobStateSpec> extends StateCell<JobStub, J> {

    @Override
    JobStateCell<J> withValue(J value);

    @Override
    JobStateCell<J> withVersion(long version);

    default JobAttemptStub attempt() {
        return JobAttemptStub.of(key(), value().attempt());
    }

    default JobAttemptStatus status() {
        return value().status();
    }

    default boolean isScheduled() {
        return status() == JobAttemptStatus.SCHEDULED;
    }

    default boolean isTerminal() {
        return status().isTerminal();
    }
}
