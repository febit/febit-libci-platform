/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Change;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class LocalLifecycleStoreTest {

    private static PipelineState createdPipeline() {
        return PipelineState.builder()
                .status(PipelineStatus.CREATED).stageIid(1).stageCount(2)
                .initiatedAt(Instant.EPOCH).build();
    }

    private LocalLifecycleStore store() {
        return new LocalLifecycleStore();
    }

    @Test
    void commitCas_appliesAtomicallyAndAdvancesVersion() {
        var store = store();
        var pipe = PipelineStub.of(1L);
        var stage = StageStub.of(pipe, 1);

        var rev = store.commit(
                Change.ifAbsent(pipe, createdPipeline()),
                Change.ifAbsent(stage, StageState.ofWaiting()));
        assertThat(rev).isPresent();

        var next = store.commit(
                Change.cas(pipe, createdPipeline().toBuilder().status(PipelineStatus.RUNNING).build(), rev.getAsLong()),
                Change.cas(stage, StageState.ofWaiting().toBuilder().initiatedAt(Instant.EPOCH).build(), rev.getAsLong()));
        assertThat(next).isPresent();
        assertThat(next.getAsLong()).isGreaterThan(rev.getAsLong());
        assertThat(store.find(pipe).version()).isEqualTo(next.getAsLong());
        assertThat(store.find(pipe).status()).isEqualTo(PipelineStatus.RUNNING);
        assertThat(store.stagesIn(pipe)).hasSize(1);
    }

    @Test
    void commitCas_rejectsStaleVersionAtomically() {
        var store = store();
        var pipe = PipelineStub.of(1L);
        var stage = StageStub.of(pipe, 1);
        var rev = store.commit(
                Change.ifAbsent(pipe, createdPipeline()),
                Change.ifAbsent(stage, StageState.ofWaiting()));
        assertThat(rev).isPresent();

        var rejected = store.commit(
                Change.ifAbsent(StageStub.of(pipe, 2), StageState.ofWaiting()),
                Change.cas(pipe, createdPipeline(), rev.getAsLong() - 1));
        assertThat(rejected).isEmpty();
        assertThat(store.find(StageStub.of(pipe, 2))).isNull();
        assertThat(store.find(pipe).version()).isEqualTo(rev.getAsLong());
    }

    @Test
    void commitIfAbsent_rejectsExistingKey() {
        var store = store();
        var pipe = PipelineStub.of(1L);
        assertThat(store.commit(Change.ifAbsent(pipe, createdPipeline()))).isPresent();
        assertThat(store.commit(Change.ifAbsent(pipe, createdPipeline()))).isEmpty();
    }
}
