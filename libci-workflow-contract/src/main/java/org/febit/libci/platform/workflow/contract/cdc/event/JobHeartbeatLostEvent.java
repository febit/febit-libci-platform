/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc.event;

import org.febit.libci.platform.common.domain.stub.JobStub;

public record JobHeartbeatLostEvent(
        @lombok.NonNull JobStub job
) implements CdcEvent {

    public static JobHeartbeatLostEvent of(JobStub job) {
        return new JobHeartbeatLostEvent(job);
    }
}
