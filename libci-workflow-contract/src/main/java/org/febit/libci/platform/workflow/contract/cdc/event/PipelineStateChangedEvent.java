/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc.event;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.PipelineState;

import org.jspecify.annotations.Nullable;

public record PipelineStateChangedEvent(
        @lombok.NonNull PipelineStub pipeline,
        @lombok.NonNull PipelineState state,
        @Nullable PipelineState prev,
        long revision
) implements CdcEvent {

    public static PipelineStateChangedEvent of(
            PipelineStub pipeline,
            PipelineState next,
            @Nullable PipelineState prev,
            long revision
    ) {
        return new PipelineStateChangedEvent(pipeline, next, prev, revision);
    }
}
