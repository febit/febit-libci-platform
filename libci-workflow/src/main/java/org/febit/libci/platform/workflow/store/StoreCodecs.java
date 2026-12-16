/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import org.febit.common.etcd.store.codec.GenericKVCodec;
import org.febit.common.etcd.store.codec.KVCodec;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.state.CleanupState;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.RelationState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Keys;

import lombok.experimental.UtilityClass;

@UtilityClass
public class StoreCodecs {

    public static final KVCodec<PipelineStub, PipelineState> PIPELINE
            = GenericKVCodec.ofJsonified(Keys.Schemas.PIPELINE, PipelineState.class);

    public static final KVCodec<StageStub, StageState> STAGE
            = GenericKVCodec.ofJsonified(Keys.Schemas.STAGE, StageState.class);

    public static final KVCodec<JobStub, JobState> JOB
            = GenericKVCodec.ofJsonified(Keys.Schemas.JOB, JobState.class);

    public static final KVCodec<PipelineStub, CleanupState> CLEANUP
            = GenericKVCodec.ofJsonified(Keys.Schemas.PIPELINE_CLEANUP, CleanupState.class);

    public static final KVCodec<RelationStub, RelationState> RELATION
            = GenericKVCodec.ofJsonified(Keys.Schemas.RELATION, RelationState.class);

    public static final KVCodec<PipelineStub, PipelineState> HOLDOUT_PIPELINE
            = GenericKVCodec.ofJsonified(Keys.Schemas.HOLDOUT_PIPELINE, PipelineState.class);

    public static final KVCodec<JobStub, JobState> HOLDOUT_JOB
            = GenericKVCodec.ofJsonified(Keys.Schemas.HOLDOUT_JOB, JobState.class);

    public static final KVCodec<StageStub, StageState> HOLDOUT_STAGE
            = GenericKVCodec.ofJsonified(Keys.Schemas.HOLDOUT_STAGE, StageState.class);
}
