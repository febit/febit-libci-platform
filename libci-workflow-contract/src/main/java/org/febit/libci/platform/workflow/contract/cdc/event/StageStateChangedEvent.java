/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc.event;

import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.state.StageState;

import org.jspecify.annotations.Nullable;

public record StageStateChangedEvent(
        @lombok.NonNull StageStub stage,
        @lombok.NonNull StageState state,
        @Nullable StageState prev,
        long revision
) implements CdcEvent {

    public static StageStateChangedEvent of(
            StageStub stage,
            StageState state,
            @Nullable StageState prev,
            long revision
    ) {
        return new StageStateChangedEvent(stage, state, prev, revision);
    }
}
