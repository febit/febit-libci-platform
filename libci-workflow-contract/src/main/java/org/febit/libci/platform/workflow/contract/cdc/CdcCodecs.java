/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.CdcConst;
import org.febit.libci.platform.workflow.contract.cdc.event.CdcEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateRemovedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Keys;

import lombok.experimental.UtilityClass;

@UtilityClass
class CdcCodecs {

    static final CdcCodec<PipelineStub, PipelineState, PipelineStateChangedEvent> PIPELINE = new CdcCodec<>(
            CdcConst.Rules.PIPELINES,
            Keys.Schemas.PIPELINE,
            PipelineState.class,
            (stub, prev, next, revision) -> next == null
                    ? null
                    : PipelineStateChangedEvent.of(stub, next, prev, revision)
    );

    static final CdcCodec<StageStub, StageState, StageStateChangedEvent> STAGE = new CdcCodec<>(
            CdcConst.Rules.STAGES,
            Keys.Schemas.STAGE,
            StageState.class,
            (stub, prev, next, revision) -> next == null
                    ? null
                    : StageStateChangedEvent.of(stub, next, prev, revision)
    );

    static final CdcCodec<JobStub, JobState, CdcEvent> JOB = new CdcCodec<>(
            CdcConst.Rules.JOBS,
            Keys.Schemas.JOB,
            JobState.class,
            (stub, prev, next, revision) -> {
                if (next != null) {
                    return JobStateChangedEvent.of(stub, next, prev, revision);
                }
                return prev == null ? null : JobStateRemovedEvent.of(stub, prev, revision);
            }
    );
}
