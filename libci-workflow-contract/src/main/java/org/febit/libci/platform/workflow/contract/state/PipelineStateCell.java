/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;

public interface PipelineStateCell<P extends PipelineStateSpec> extends StateCell<PipelineStub, P> {

    @Override
    PipelineStateCell<P> withValue(P value);

    @Override
    PipelineStateCell<P> withVersion(long version);

    default StageStub currentStage() {
        return StageStub.of(key(), value().stageIid());
    }

    default PipelineStatus status() {
        return value().status();
    }

    default boolean isRunning() {
        return status() == PipelineStatus.RUNNING;
    }

    default boolean isTerminal() {
        return status().isTerminal();
    }
}
