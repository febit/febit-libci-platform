/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc.event;

import org.febit.libci.platform.common.domain.stub.RunnerStub;

public record RunnerHeartbeatLostEvent(
        @lombok.NonNull RunnerStub runner
) implements CdcEvent {

    public static RunnerHeartbeatLostEvent of(RunnerStub runner) {
        return new RunnerHeartbeatLostEvent(runner);
    }
}
