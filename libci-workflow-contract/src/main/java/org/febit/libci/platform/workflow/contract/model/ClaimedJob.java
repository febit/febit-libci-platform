/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.state.JobState;

public record ClaimedJob(
        JobStateVO state
) implements JobClaimResult {

    public static ClaimedJob of(JobStub stub, JobState state, long revision) {
        return new ClaimedJob(JobStateVO.of(stub, state, revision));
    }
}
