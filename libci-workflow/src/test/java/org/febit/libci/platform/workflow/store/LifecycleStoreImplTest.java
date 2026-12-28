/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.common.etcd.store.SidePut;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.component.etcd.HeartbeatLease;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.RelationState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Change;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.JobPlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;

import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StateStoreImplTest {

    private static final PipelineStub PIPE = PipelineStub.of(7L);
    private static final StageStub STAGE = StageStub.of(PIPE, 1);
    private static final JobStub JOB = JobStub.of(PIPE.pipelineId(), 1, 1);

    @Mock
    private EtcdFactory factory;
    @Mock
    private EtcdAccessor<PipelineStub, PipelineState> pipelineAccessor;
    @Mock
    private EtcdAccessor<JobStub, JobState> jobAccessor;
    @Mock
    private EtcdAccessor<RelationStub, RelationState> relationAccessor;
    @Mock
    private PipelineRepo pipelineRepo;
    @Mock
    private JobAttemptRepo attemptRepo;
    @Mock
    private JobPlanRepo jobPlanRepo;
    @Mock
    private JobStore jobStore;
    @Mock
    private PipelineStore pipelineStore;
    @Mock
    private StageStore stageStore;
    @Mock
    private HeartbeatLease<JobStub> heartbeat;

    private LifecycleStoreImpl store;

    @BeforeEach
    void setUp() {
        when(factory.<PipelineStub, PipelineState>accessor(StoreCodecs.PIPELINE)).thenReturn(pipelineAccessor);
        when(factory.<JobStub, JobState>accessor(StoreCodecs.JOB)).thenReturn(jobAccessor);
        when(factory.<RelationStub, RelationState>accessor(StoreCodecs.RELATION)).thenReturn(relationAccessor);
        when(jobStore.heartbeat()).thenReturn(heartbeat);
        store = new LifecycleStoreImpl(
                factory, pipelineRepo, attemptRepo, jobPlanRepo, jobStore, pipelineStore, stageStore);
    }

    @Test
    void commit_submitsAllChangesInOneTransactionWithNoMainEntry() {
        var pipeState = mock(PipelineState.class);
        var stageState = mock(StageState.class);
        var jobState = mock(JobState.class);
        when(jobState.status()).thenReturn(JobAttemptStatus.CREATED);
        var pipeChange = Change.cas(PIPE, pipeState, 5L);
        var stageChange = Change.put(STAGE, stageState);
        var jobChange = Change.put(JOB, jobState);
        when(pipelineAccessor.putBatch(eq(List.of()), any(SidePut[].class))).thenReturn(OptionalLong.of(42L));

        var rev = store.commit(pipeChange, stageChange, jobChange);

        assertThat(rev).hasValue(42L);
        var captor = ArgumentCaptor.forClass(SidePut[].class);
        verify(pipelineAccessor).putBatch(eq(List.of()), captor.capture());
        assertThat(captor.getValue()).containsExactly(
                SidePut.ofCas(StoreCodecs.PIPELINE, PIPE, pipeState, 5L),
                SidePut.of(StoreCodecs.STAGE, STAGE, stageState),
                SidePut.of(StoreCodecs.JOB, JOB, jobState));
    }

    @Test
    void commit_ifAbsentAndRelationChanges_useOwningCodecs() {
        var pipeState = mock(PipelineState.class);
        var relKey = RelationStub.of(JOB, new JobRelation(1, 2, false, false));
        var relState = RelationState.undetermined();
        when(pipelineAccessor.putBatch(eq(List.of()), any(SidePut[].class))).thenReturn(OptionalLong.of(42L));

        var rev = store.commit(
                Change.ifAbsent(PIPE, pipeState),
                Change.cas(relKey, relState, 5L),
                Change.put(relKey, relState),
                Change.ifAbsent(relKey, relState));

        assertThat(rev).hasValue(42L);
        var captor = ArgumentCaptor.forClass(SidePut[].class);
        verify(pipelineAccessor).putBatch(eq(List.of()), captor.capture());
        assertThat(captor.getValue()).containsExactly(
                SidePut.ofIfAbsent(StoreCodecs.PIPELINE, PIPE, pipeState),
                SidePut.ofCas(StoreCodecs.RELATION, relKey, relState, 5L),
                SidePut.of(StoreCodecs.RELATION, relKey, relState),
                SidePut.ofIfAbsent(StoreCodecs.RELATION, relKey, relState));
    }

    @Test
    void initRetry_delegatesToAttemptRepo() {
        var state = mock(JobState.class);
        var states = List.of(state);

        store.initRetry(states);

        verify(attemptRepo).createForRetry(states);
    }

    @Test
    void commit_empty_returnsEmpty() {
        assertThat(store.commit()).isEmpty();
        assertThat(store.commit(List.of())).isEmpty();
    }

    @Test
    void commit_runningJob_touchesHeartbeat() {
        commitJobStatus(JobAttemptStatus.RUNNING);

        verify(heartbeat).touch(JOB);
        verify(heartbeat, never()).tryStop(any());
    }

    @Test
    void commit_terminalJob_stopsHeartbeat() {
        for (var status : new JobAttemptStatus[]{
                JobAttemptStatus.SUCCESS, JobAttemptStatus.FAILED,
                JobAttemptStatus.CANCELED, JobAttemptStatus.SKIPPED}) {
            clearInvocations((Object) heartbeat);
            commitJobStatus(status);
            verify(heartbeat).tryStop(JOB);
            verify(heartbeat, never()).touch(any());
        }
    }

    @Test
    void commit_nonRunningNonTerminalJob_leavesHeartbeat() {
        for (var status : new JobAttemptStatus[]{
                JobAttemptStatus.CREATED, JobAttemptStatus.MANUAL, JobAttemptStatus.PENDING,
                JobAttemptStatus.PREPARING, JobAttemptStatus.SCHEDULED, JobAttemptStatus.DELAYED,
                JobAttemptStatus.CANCELING}) {
            clearInvocations((Object) heartbeat);
            commitJobStatus(status);
            verify(heartbeat, never()).touch(any());
            verify(heartbeat, never()).tryStop(any());
        }
    }

    @Test
    void commit_casFailed_doesNotSyncHeartbeat() {
        var state = mock(JobState.class);
        when(state.status()).thenReturn(JobAttemptStatus.RUNNING);
        when(pipelineAccessor.putBatch(eq(List.of()), any(SidePut[].class))).thenReturn(OptionalLong.empty());

        store.commit(Change.cas(JOB, state, 5L));

        verify(heartbeat, never()).touch(any());
        verify(heartbeat, never()).tryStop(any());
    }

    @Test
    void commit_nonJobPut_doesNotSyncHeartbeat() {
        var state = mock(PipelineState.class);
        when(state.status()).thenReturn(PipelineStatus.RUNNING);
        when(pipelineAccessor.putBatch(eq(List.of()), any(SidePut[].class))).thenReturn(OptionalLong.of(42L));

        store.commit(Change.put(PIPE, state));

        verify(heartbeat, never()).touch(any());
        verify(heartbeat, never()).tryStop(any());
    }

    private void commitJobStatus(JobAttemptStatus status) {
        var state = mock(JobState.class);
        when(state.status()).thenReturn(status);
        when(pipelineAccessor.putBatch(eq(List.of()), any(SidePut[].class))).thenReturn(OptionalLong.of(42L));
        store.commit(Change.cas(JOB, state, 5L));
    }

    @Test
    void reads_delegateToOwningStore() {
        store.find(PIPE);
        store.find(STAGE);
        store.find(JOB);
        store.find(jobAttempt());
        store.stagesIn(PIPE);
        store.jobsIn(STAGE);
        store.jobsIn(PIPE);
        store.relationsIn(JOB);

        verify(pipelineStore).find(PIPE);
        verify(stageStore).find(STAGE);
        verify(jobStore).find(JOB);
        verify(jobStore).find(jobAttempt());
        verify(stageStore).listIn(PIPE);
        verify(jobStore).listIn(STAGE);
        verify(jobStore).listIn(PIPE);
        verify(relationAccessor).listWithPrefix(any());
    }

    private static JobAttemptStub jobAttempt() {
        return JobAttemptStub.of(JOB, 1);
    }

    @Test
    void stageChanges_buildOneWaitingChangePerStage() {
        var changes = stageChangesFor(2);

        assertThat(changes).hasSize(2);
        assertThat(changes.get(0).key()).isEqualTo(StageStub.of(PIPE, 1));
        assertThat(changes.get(1).key()).isEqualTo(StageStub.of(PIPE, 2));
        assertThat(((StageState) changes.getFirst().value()).status())
                .isEqualTo(StageStatus.WAITING);
        assertThat(((StageState) changes.getLast().value()).status())
                .isEqualTo(StageStatus.WAITING);
    }

    @SuppressWarnings("unchecked")
    private List<SidePut<?, ?>> stageChangesFor(int stageCount) {
        var po = mock(PipelinePO.class);
        when(po.getStageCount()).thenReturn(stageCount);
        when(pipelineRepo.require(PIPE)).thenReturn(po);
        when(pipelineAccessor.putIfAbsent(eq(PIPE), any(), any(SidePut[].class)))
                .thenReturn(OptionalLong.of(11L));
        when(attemptRepo.list(PIPE)).thenReturn(List.of());

        store.init(PIPE);

        var captor = ArgumentCaptor.forClass(SidePut[].class);
        Mockito.verify(pipelineAccessor).putIfAbsent(eq(PIPE), any(), captor.capture());
        return List.of(captor.getValue());
    }

    @Test
    void relationChanges_nonTerminalStateIsUndetermined() {
        var rel = new JobRelation(1, 2, false, false);
        var jobState = mock(JobState.class);
        when(jobState.isTerminal()).thenReturn(false);
        when(jobState.dependents()).thenReturn(List.of(rel));

        var puts = store.relationChanges(JOB, jobState);

        assertThat(puts).hasSize(1);
        assertThat(puts.getFirst().key()).isEqualTo(RelationStub.of(JOB, rel));
        assertThat(((RelationState) puts.getFirst().value()).depStatus()).isNull();
    }

    @Test
    void relationChanges_terminalStateIsDetermined() {
        var rel = new JobRelation(1, 2, false, false);
        var jobState = mock(JobState.class);
        when(jobState.isTerminal()).thenReturn(true);
        when(jobState.status()).thenReturn(JobAttemptStatus.SUCCESS);
        when(jobState.dependents()).thenReturn(List.of(rel));

        var puts = store.relationChanges(JOB, jobState);

        assertThat(puts).hasSize(1);
        var state = (RelationState) puts.getFirst().value();
        assertThat(state.depStatus()).isEqualTo(JobAttemptStatus.SUCCESS);
    }

    @Test
    void init_jobsRelationStateFollowsUpstreamStatus() {
        var po = mock(PipelinePO.class);
        when(po.getStageCount()).thenReturn(1);
        when(pipelineRepo.require(PIPE)).thenReturn(po);
        when(pipelineAccessor.putIfAbsent(eq(PIPE), any(), any(SidePut[].class)))
                .thenReturn(OptionalLong.of(11L));

        var rel = new JobRelation(2, 1, false, false);
        var upstream = mock(JobPlanPO.class);
        when(upstream.getIid()).thenReturn(1);
        when(upstream.getAttrs()).thenReturn(attrs());
        when(upstream.getRelations()).thenReturn(List.of());
        var upstreamSpec = mock(JobSpec.class);
        when(upstreamSpec.when()).thenReturn(JobSpec.When.ALWAYS);
        when(upstream.getSpec()).thenReturn(upstreamSpec);
        var downstream = mock(JobPlanPO.class);
        when(downstream.getIid()).thenReturn(2);
        when(downstream.getAttrs()).thenReturn(attrs());
        when(downstream.getRelations()).thenReturn(List.of(rel));
        var spec = mock(JobSpec.class);
        when(spec.when()).thenReturn(JobSpec.When.ALWAYS);
        when(downstream.getSpec()).thenReturn(spec);
        when(jobPlanRepo.listByIds(any())).thenReturn(List.of(upstream, downstream));

        var upAttempt = attempt(1, JobAttemptStatus.SUCCESS);
        var downAttempt = attempt(2, JobAttemptStatus.CREATED);
        when(attemptRepo.list(PIPE)).thenReturn(List.of(upAttempt, downAttempt));
        when(jobAccessor.putBatch(any(), any(SidePut[].class))).thenReturn(OptionalLong.of(12L));

        var result = store.init(PIPE);

        assertThat(result.isOk()).isTrue();
        var captor = ArgumentCaptor.forClass(SidePut[].class);
        verify(jobAccessor).putBatch(any(), captor.capture());
        var relState = (RelationState) captor.getValue()[0].value();
        assertThat(captor.getValue()[0].key()).isEqualTo(RelationStub.of(JobStub.of(downAttempt), rel));
        assertThat(relState.depStatus()).isEqualTo(JobAttemptStatus.SUCCESS);
    }

    private static JobAttrs attrs() {
        var attrs = new JobAttrs();
        attrs.setRetryMax(0);
        return attrs;
    }

    private static JobAttemptPO attempt(
            int jobIid, JobAttemptStatus status) {
        var po = new JobAttemptPO();
        po.setPipelineId(PIPE.pipelineId());
        po.setJobIid(jobIid);
        po.setStageIid(1);
        po.setAttempt(1);
        po.setJobId((long) jobIid);
        po.setStatus(status);
        po.setCreatedAt(Instant.EPOCH);
        po.setJobPlanId((long) jobIid);
        return po;
    }

    @Test
    void init_readsPlanAndWritesPipelineStagesAndJobs() {
        var po = mock(PipelinePO.class);
        when(po.getStageCount()).thenReturn(2);
        when(pipelineRepo.require(PIPE)).thenReturn(po);
        when(pipelineAccessor.putIfAbsent(eq(PIPE), any(), any(SidePut[].class)))
                .thenReturn(OptionalLong.of(11L));
        when(attemptRepo.list(PIPE)).thenReturn(List.of());

        var result = store.init(PIPE);

        assertThat(result.isOk()).isTrue();
        var captor = ArgumentCaptor.forClass(SidePut[].class);
        verify(pipelineAccessor).putIfAbsent(eq(PIPE), any(), captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        assertThat(captor.getValue()[0].key()).isEqualTo(StageStub.of(PIPE, 1));
        assertThat(captor.getValue()[1].key()).isEqualTo(StageStub.of(PIPE, 2));
    }

}
