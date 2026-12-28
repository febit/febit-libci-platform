/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.state.JobStateSpec;

public record ClaimedJob<J extends JobStateSpec>(
        JobStub key,
        J state,
        long version
) implements JobClaimResult {
}
