/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.protocol.IResponse;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.scheduling.TaskScheduler;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.cdc.CdcChange;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.runner.coordinator.config.JobFetchProps;
import org.febit.libci.platform.runner.coordinator.model.fetch.CandidateQuery;
import org.febit.libci.platform.runner.coordinator.model.fetch.JobSignal;
import org.febit.libci.platform.runner.coordinator.model.fetch.ScheduledJobRow;
import org.febit.libci.platform.runner.coordinator.repository.JobPlanRepo;
import org.febit.libci.platform.workflow.client.WfJobApi;
import org.febit.libci.platform.workflow.contract.CdcConst;
import org.febit.libci.platform.workflow.contract.cdc.CdcConvert;
import org.febit.libci.platform.workflow.contract.cdc.event.CdcEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateRemovedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;
import org.febit.libci.platform.workflow.contract.model.ScheduledJobPage;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.store.Keys;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ScheduledJobIndexTest {

    private static final Long GIT_REPO_ID = 9101L;

    @Mock
    private WfJobApi jobApi;
    @Mock
    private JobPlanRepo jobPlanRepo;
    @Mock
    private NotifyHub notifyHub;
    @Mock
    private JobFetchProps props;
    @Mock
    private TaskScheduler taskScheduler;

    private ScheduledJobQueue queue;
    private ScheduledJobIndex jobIndex;

    private static CandidateQuery allQuery() {
        return CandidateQuery.builder()
                .scope(RunnerScope.SYSTEM)
                .refProtected(false)
                .runUntagged(true)
                .limit(64)
                .build();
    }

    @BeforeEach
    void setUp() {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:index_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        ds.setUser("sa");
        queue = new ScheduledJobQueue(ds);
        jobIndex = new ScheduledJobIndex(
                jobApi, jobPlanRepo, queue, notifyHub, props, taskScheduler);
        when(props.reconcileInterval()).thenReturn(Duration.ofMinutes(5));
        when(jobApi.scheduled(any(), anyInt()))
                .thenReturn(IResponse.ok(new ScheduledJobPage(List.of(), null, 0L)));
    }

    @AfterEach
    void tearDown() {
        jobIndex.stop();
    }

    private JobStub stub(long pipelineId, long jobId) {
        return JobStub.of(pipelineId, 1, (int) jobId);
    }

    private static JobState stateWith(long jobId, int attempt) {
        return stateWith(jobId, attempt, JobAttemptStatus.SCHEDULED);
    }

    private static JobState stateWith(long jobId, int attempt, JobAttemptStatus status) {
        return JobState.builder()
                .jobId(jobId)
                .stageIid(1)
                .jobIid((int) jobId)
                .attempt(attempt)
                .status(status)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ALWAYS)
                .initiatedAt(Instant.now())
                .scheduledAt(status == JobAttemptStatus.SCHEDULED ? Instant.now() : null)
                .build();
    }

    private static CdcEvent event(
            JobStub stub,
            @Nullable JobState prev,
            @Nullable JobState next,
            CdcChange.Kind kind,
            long revision
    ) {
        var change = new CdcChange(
                CdcConst.Rules.JOBS, kind, null, null, null,
                Keys.Schemas.JOB.format(stub),
                next == null ? null : JacksonUtils.toJsonString(next),
                prev == null ? null : JacksonUtils.toJsonString(prev),
                null, revision, null, null
        );
        var event = CdcConvert.toEvent(change);
        assertNotNull(event);
        return event;
    }

    private void stubRepos(JobStub stub, JobState state) {
        var job = new JobPlanPO();
        job.setProjectId(1L);
        job.setGitRepoId(GIT_REPO_ID);
        var attrs = new JobAttrs();
        attrs.setRefProtected(true);
        job.setAttrs(attrs);
        var spec = mock(JobSpec.class);
        when(spec.tags()).thenReturn(List.of("t1"));
        when(spec.timeout()).thenReturn(null);
        when(jobPlanRepo.requireByJobId(state.jobId())).thenReturn(job);
        when(jobPlanRepo.requireSpecBy(stub)).thenReturn(spec);
    }

    @Test
    void scheduledEnterUpsertsProjectionAndSignals() {
        var stub = stub(1L, 1L);
        var scheduled = stateWith(1L, 1);
        stubRepos(stub, scheduled);

        jobIndex.activateIndex();
        jobIndex.onEvent(event(stub, null, scheduled, CdcChange.Kind.PUT, 100L));

        var rows = queue.queryCandidate(allQuery());
        assertEquals(1, rows.size());
        assertEquals(1L, rows.getFirst().jobId());
        assertEquals(1, rows.getFirst().tagCount());
        verify(notifyHub).signal(new JobSignal(1L, GIT_REPO_ID, true));
    }

    @Test
    void scheduledLeaveOnStatusChangeRemovesProjection() {
        var stub = stub(1L, 1L);
        var scheduled = stateWith(1L, 1);
        stubRepos(stub, scheduled);

        jobIndex.activateIndex();
        jobIndex.onEvent(event(stub, null, scheduled, CdcChange.Kind.PUT, 100L));
        assertEquals(1, queue.queryCandidate(allQuery()).size());

        var running = stateWith(1L, 1, JobAttemptStatus.RUNNING);
        jobIndex.onEvent(event(stub, scheduled, running, CdcChange.Kind.PUT, 101L));

        assertTrue(queue.queryCandidate(allQuery()).isEmpty());
    }

    @Test
    void deleteEventRemovesProjection() {
        var stub = stub(1L, 1L);
        var scheduled = stateWith(1L, 1);
        stubRepos(stub, scheduled);

        jobIndex.activateIndex();
        jobIndex.onEvent(event(stub, null, scheduled, CdcChange.Kind.PUT, 100L));
        jobIndex.onEvent(event(stub, scheduled, null, CdcChange.Kind.DELETE, 102L));

        assertTrue(queue.queryCandidate(allQuery()).isEmpty());
    }

    @Test
    void nonScheduledEnterIsIgnored() {
        var stub = stub(1L, 1L);
        var created = stateWith(1L, 1, JobAttemptStatus.CREATED);

        jobIndex.activateIndex();
        jobIndex.onEvent(event(stub, null, created, CdcChange.Kind.PUT, 100L));

        assertTrue(queue.queryCandidate(allQuery()).isEmpty());
    }

    @Test
    void reconcileRemovesStaleRowsNotInEtcdSnapshot() {
        var stub1 = stub(1L, 1L);
        var state1 = stateWith(1L, 1);
        stubRepos(stub1, state1);

        var stub2 = stub(2L, 2L);
        var state2 = stateWith(2L, 1);
        stubRepos(stub2, state2);

        jobIndex.activateIndex();
        jobIndex.onEvent(event(stub1, null, state1, CdcChange.Kind.PUT, 100L));
        jobIndex.onEvent(event(stub2, null, state2, CdcChange.Kind.PUT, 100L));
        assertEquals(2, queue.queryCandidate(allQuery()).size());

        jobIndex.doReconcile(200L, Set.of(new ScheduledJobRow.Id(1L, 1)));

        var rows = queue.queryCandidate(allQuery());
        assertEquals(1, rows.size());
        assertEquals(1L, rows.getFirst().jobId());
    }

    @Test
    void reconcileKeepsRowsWithRevisionGteSnapshot() {
        var stub1 = stub(1L, 1L);
        var state1 = stateWith(1L, 1);
        stubRepos(stub1, state1);

        var stub3 = stub(3L, 3L);
        var state3 = stateWith(3L, 1);
        stubRepos(stub3, state3);

        jobIndex.activateIndex();
        jobIndex.onEvent(event(stub1, null, state1, CdcChange.Kind.PUT, 100L));
        jobIndex.onEvent(event(stub3, null, state3, CdcChange.Kind.PUT, 200L));
        assertEquals(2, queue.queryCandidate(allQuery()).size());

        jobIndex.doReconcile(150L, Set.of(new ScheduledJobRow.Id(1L, 1)));

        var rows = queue.queryCandidate(allQuery());
        assertEquals(2, rows.size());
    }

    @Test
    void reconcileFullViaMockedSnapshotDelegatesToDiff() {
        var stub1 = stub(1L, 1L);
        var state1 = stateWith(1L, 1);
        stubRepos(stub1, state1);

        var stub2 = stub(2L, 2L);
        var state2 = stateWith(2L, 1);
        stubRepos(stub2, state2);

        jobIndex.activateIndex();
        jobIndex.onEvent(event(stub1, null, state1, CdcChange.Kind.PUT, 100L));
        jobIndex.onEvent(event(stub2, null, state2, CdcChange.Kind.PUT, 100L));
        assertEquals(2, queue.queryCandidate(allQuery()).size());

        var record1 = JobStateVO.of(stub1, state1, 200L);
        when(jobApi.scheduled(any(), anyInt()))
                .thenReturn(IResponse.ok(new ScheduledJobPage(List.of(record1), null, 200L)));

        jobIndex.reconcile();

        var rows = queue.queryCandidate(allQuery());
        assertEquals(1, rows.size());
        assertEquals(1L, rows.getFirst().jobId());
    }

    @Test
    void reconcileStopsWhenCursorDoesNotAdvance() {
        jobIndex.activateIndex();
        when(jobApi.scheduled(isNull(), anyInt()))
                .thenReturn(IResponse.ok(new ScheduledJobPage(List.of(), "cursor", 200L)));
        when(jobApi.scheduled(eq("cursor"), anyInt()))
                .thenReturn(IResponse.ok(new ScheduledJobPage(List.of(), "cursor", 200L)));

        jobIndex.reconcile();

        verify(jobApi, times(2)).scheduled(any(), anyInt());
    }

    @Test
    void duplicateDeliveryKeepsSingleRow() {
        var stub = stub(1L, 1L);
        var scheduled = stateWith(1L, 1);
        stubRepos(stub, scheduled);

        jobIndex.activateIndex();
        var event = event(stub, null, scheduled, CdcChange.Kind.PUT, 100L);
        jobIndex.onEvent(event);
        jobIndex.onEvent(event);

        var rows = queue.queryCandidate(allQuery());
        assertEquals(1, rows.size());
        assertEquals(1L, rows.getFirst().jobId());
    }

    @Test
    void scheduledJobWithoutScheduledAtIsSkipped() {
        var stub = stub(1L, 1L);
        var scheduled = JobState.builder()
                .jobId(1L)
                .stageIid(1)
                .jobIid(1)
                .attempt(1)
                .status(JobAttemptStatus.SCHEDULED)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ALWAYS)
                .initiatedAt(Instant.now())
                .build();

        jobIndex.activateIndex();
        jobIndex.onEvent(event(stub, null, scheduled, CdcChange.Kind.PUT, 100L));

        assertTrue(queue.queryCandidate(allQuery()).isEmpty());
    }

    @Test
    void reconcileBackfillsRowsMissingLocally() {
        var stub = stub(1L, 1L);
        var scheduled = stateWith(1L, 1);
        stubRepos(stub, scheduled);

        jobIndex.activateIndex();
        when(jobApi.scheduled(any(), anyInt())).thenReturn(IResponse.ok(new ScheduledJobPage(List.of(
                JobStateVO.of(stub, scheduled, 190L)
        ), null, 200L)));

        jobIndex.reconcile();

        var rows = queue.queryCandidate(allQuery());
        assertEquals(1, rows.size());
        assertEquals(1L, rows.getFirst().jobId());
    }

    @Test
    void eventsAreIgnoredBeforeStart() {
        var stub = stub(1L, 1L);
        var scheduled = stateWith(1L, 1);
        stubRepos(stub, scheduled);

        jobIndex.onEvent(event(stub, null, scheduled, CdcChange.Kind.PUT, 100L));

        assertTrue(queue.queryCandidate(allQuery()).isEmpty());
    }

    @Test
    void removedEventsAndReconcileAreIgnoredBeforeStart() {
        var stub = stub(1L, 1L);
        var scheduled = stateWith(1L, 1);

        jobIndex.onEvent(JobStateRemovedEvent.of(stub, scheduled, 100L));
        jobIndex.reconcile();

        assertTrue(queue.queryCandidate(allQuery()).isEmpty());
    }

    @Test
    void stopCancelsThePeriodicReconcile() {
        ScheduledFuture<?> future = mock(ScheduledFuture.class);
        doReturn(future).when(taskScheduler).scheduleWithFixedDelay(any(Runnable.class), any(Duration.class));

        jobIndex.activateIndex();
        jobIndex.stop();

        verify(taskScheduler).scheduleWithFixedDelay(any(Runnable.class), any(Duration.class));
        verify(future).cancel(false);
    }

    @Test
    void onApplicationReadyReconcilesAndReplaysPendingPages() {
        var stub = stub(1L, 1L);
        var scheduled = stateWith(1L, 1);
        stubRepos(stub, scheduled);
        when(jobApi.scheduled(isNull(), anyInt()))
                .thenReturn(IResponse.ok(new ScheduledJobPage(
                        List.of(JobStateVO.of(stub, scheduled, 200L)), "next", 200L)));
        when(jobApi.scheduled(eq("next"), anyInt()))
                .thenReturn(IResponse.ok(new ScheduledJobPage(List.of(), null, 200L)));

        jobIndex.activateIndex();
        jobIndex.onApplicationReady();

        assertEquals(1, queue.queryCandidate(allQuery()).size());
        verify(jobApi, atLeastOnce()).scheduled(eq("next"), anyInt());
    }

    private static JobStateVO unidentifiedState() {
        var state = new JobStateVO();
        state.setPipelineId(1L);
        state.setStageIid(1);
        state.setIid(1);
        state.setAttempt(1);
        state.setStatus(JobAttemptStatus.SCHEDULED);
        state.setScheduledAt(Instant.now());
        return state;
    }

    @Test
    void reconcileSkipsScheduledRowsWithoutJobIdAndStillBackfillsTheRest() {
        var stub = stub(1L, 1L);
        var scheduled = stateWith(1L, 1);
        stubRepos(stub, scheduled);
        when(jobApi.scheduled(any(), anyInt())).thenReturn(IResponse.ok(new ScheduledJobPage(List.of(
                unidentifiedState(), JobStateVO.of(stub, scheduled, 200L)
        ), null, 200L)));

        jobIndex.activateIndex();
        assertDoesNotThrow(jobIndex::reconcile);

        var rows = queue.queryCandidate(allQuery());
        assertEquals(1, rows.size());
        assertEquals(1L, rows.getFirst().jobId());
    }

    @Test
    void reconcileStillDropsStaleRowsWhenThePageCarriesABadRow() {
        var stub9 = stub(9L, 9L);
        var state9 = stateWith(9L, 1);
        stubRepos(stub9, state9);
        jobIndex.activateIndex();
        jobIndex.onEvent(event(stub9, null, state9, CdcChange.Kind.PUT, 100L));
        assertEquals(1, queue.queryCandidate(allQuery()).size());

        when(jobApi.scheduled(any(), anyInt())).thenReturn(IResponse.ok(new ScheduledJobPage(
                List.of(unidentifiedState()), null, 200L)));
        jobIndex.reconcile();

        assertTrue(queue.queryCandidate(allQuery()).isEmpty());
    }

    @Test
    void scanAndReplayFailuresAreLoggedAndSwallowed() {
        when(jobApi.scheduled(any(), anyInt()))
                .thenReturn(IResponse.<ScheduledJobPage>failed("WORKFLOW_UNAVAILABLE", "boom"));

        jobIndex.activateIndex();

        assertDoesNotThrow(jobIndex::onApplicationReady);
        assertTrue(queue.queryCandidate(allQuery()).isEmpty());
    }

    @Test
    void scanAndReplayFailuresWithoutMessageAreLoggedAndSwallowed() {
        when(jobApi.scheduled(any(), anyInt()))
                .thenReturn(IResponse.<ScheduledJobPage>failed(500, "WORKFLOW_UNAVAILABLE", null, null));

        jobIndex.activateIndex();

        assertDoesNotThrow(jobIndex::onApplicationReady);
        assertTrue(queue.queryCandidate(allQuery()).isEmpty());
    }

    @Test
    void ignoresNonJobCdcEvents() {
        jobIndex.activateIndex();

        jobIndex.onEvent(PipelineStateChangedEvent.of(
                PipelineStub.of(1L),
                PipelineState.builder().status(PipelineStatus.RUNNING).initiatedAt(Instant.now()).build(),
                null,
                100L
        ));

        assertTrue(queue.queryCandidate(allQuery()).isEmpty());
    }

    @Test
    void cdcFailuresAreLoggedAndSwallowed() {
        var failingQueue = mock(ScheduledJobQueue.class);
        when(failingQueue.remove(anyLong(), anyInt(), anyLong()))
                .thenThrow(new IllegalStateException("boom"));
        var failing = new ScheduledJobIndex(
                jobApi, jobPlanRepo, failingQueue, notifyHub, props, taskScheduler);
        failing.activateIndex();

        var stub = stub(1L, 1L);
        var scheduled = stateWith(1L, 1);
        var running = stateWith(1L, 1, JobAttemptStatus.RUNNING);

        assertDoesNotThrow(() -> failing.onEvent(event(stub, scheduled, running, CdcChange.Kind.PUT, 101L)));
        verify(failingQueue).remove(1L, 1, 101L);
        failing.stop();
    }
}
