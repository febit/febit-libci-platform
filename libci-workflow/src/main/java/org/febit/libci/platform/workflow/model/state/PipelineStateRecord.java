/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.PipelineStateCell;

public record PipelineStateRecord(
        PipelineStub key,
        PipelineState value,
        long version
) implements PipelineStateCell<PipelineState> {

    public static PipelineStateRecord of(PipelineStub key, PipelineState value, long version) {
        return new PipelineStateRecord(key, value, version);
    }

    @Override
    public PipelineStateCell<PipelineState> withValue(PipelineState next) {
        return new PipelineStateRecord(key, next, version);
    }

    @Override
    public PipelineStateCell<PipelineState> withVersion(long version) {
        return new PipelineStateRecord(key, value, version);
    }
}
