/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.febit.lang.protocol.IResponse;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.runner.coordinator.config.JobFetchProps;
import org.febit.libci.platform.runner.coordinator.model.fetch.CandidateQuery;
import org.febit.libci.platform.runner.coordinator.model.fetch.JobSignal;
import org.febit.libci.platform.runner.coordinator.model.fetch.RunnerFetchCriteria;
import org.febit.libci.platform.runner.coordinator.model.fetch.ScheduledJobRow;
import org.febit.libci.platform.runner.coordinator.repository.GitRepoRepo;
import org.febit.libci.platform.workflow.client.WfJobApi;
import org.febit.libci.platform.workflow.client.WfRunnerApi;
import org.febit.libci.platform.workflow.contract.model.ClaimedJob;
import org.febit.libci.platform.workflow.contract.model.JobClaimResult;
import org.febit.libci.platform.workflow.contract.model.JobClaimVO;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;
import org.febit.libci.platform.workflow.contract.state.JobState;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobDispatcherTest {

    private static final JobFetchProps PROPS = new JobFetchProps(
            Duration.ofMillis(500),
            Duration.ofMillis(100),
            64,
            Duration.ofSeconds(1),
            Duration.ofSeconds(10),
            Duration.ofSeconds(30),
            Duration.ofMinutes(5),
            10,
            Duration.ofMinutes(5),
            new JobFetchProps.H2Props("jdbc:h2:mem:unused", "sa", SecretString.of(""), 8)
    );

    private static final long DELETED_REPO_ID = 9201L;
    private static final long ARCHIVED_REPO_ID = 9202L;

    private static final CandidateQuery ALL = CandidateQuery.builder()
            .scope(RunnerScope.SYSTEM)
            .refProtected(false)
            .runUntagged(true)
            .limit(64)
            .build();
    @Spy
    private final NotifyHub hub = new NotifyHub();

    @Mock
    private WfJobApi jobApi;
    @Mock
    private WfRunnerApi runnerApi;
    @Mock
    private GitRepoRepo gitRepoRepo;
    private ScheduledJobQueue queue;

    private static ClaimedJob claimed() {
        var state = JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                .status(JobAttemptStatus.SCHEDULED).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS).initiatedAt(Instant.EPOCH)
                .build();
        return new ClaimedJob<>(JobStub.of(1L, 1, 1), state, 10L);
    }

    private static RunnerFetchCriteria criteria(boolean runUntagged) {
        return RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.PROJECT).projectId(1L).gitRepoId(9101L)
                .refProtected(false).runUntagged(runUntagged)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
    }

    private static ScheduledJobRow row(long jobId, int attempt, List<String> tags) {
        return rowShared(jobId, attempt, tags, true);
    }

    private static ScheduledJobRow rowShared(long jobId, int attempt, List<String> tags, boolean sharedEnabled) {
        return ScheduledJobRow.builder()
                .jobId(jobId).attempt(attempt)
                .pipelineId(10L).stageIid(1).jobIid(1)
                .projectId(1L).gitRepoId(null)
                .tags(tags).tagCount(tags.size())
                .protectedRef(false).sharedEnabled(sharedEnabled).timeoutSec(3600)
                .scheduledAt(Instant.now())
                .stateRevision(10L)
                .failCount(0)
                .build();
    }

    private static RunnerFetchCriteria lockedRunner(long projectId) {
        return RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.PROJECT).projectId(projectId).gitRepoId(null)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(true).enabled(true)
                .build();
    }

    private static ScheduledJobRow rowForProject(long jobId, int attempt, List<String> tags, long projectId) {
        return ScheduledJobRow.builder()
                .jobId(jobId).attempt(attempt)
                .pipelineId(10L).stageIid(1).jobIid(1)
                .projectId(projectId).gitRepoId(null)
                .tags(tags).tagCount(tags.size())
                .protectedRef(false).sharedEnabled(true).timeoutSec(3600)
                .scheduledAt(Instant.now())
                .stateRevision(10L)
                .failCount(0)
                .build();
    }

    private static ScheduledJobRow rowWithRepo(long jobId, int attempt, List<String> tags, Long repoId, long projectId) {
        return ScheduledJobRow.builder()
                .jobId(jobId).attempt(attempt)
                .pipelineId(10L).stageIid(1).jobIid(1)
                .projectId(projectId).gitRepoId(repoId)
                .tags(tags).tagCount(tags.size())
                .protectedRef(false).sharedEnabled(true).timeoutSec(3600)
                .scheduledAt(Instant.now())
                .stateRevision(10L)
                .failCount(0)
                .build();
    }

    private static RunnerFetchCriteria gitRepoRunner(long repoId) {
        return RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.GIT_REPO).projectId(null).gitRepoId(repoId)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
    }

    private static RunnerFetchCriteria systemRunner() {
        return RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.SYSTEM).projectId(null).gitRepoId(null)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
    }

    private static ScheduledJobRow rowWithRepoAt(long jobId, int attempt, Long repoId, Instant scheduledAt) {
        return ScheduledJobRow.builder()
                .jobId(jobId).attempt(attempt)
                .pipelineId(10L).stageIid(1).jobIid(1)
                .projectId(1L).gitRepoId(repoId)
                .tags(List.of()).tagCount(0)
                .protectedRef(false).sharedEnabled(true).timeoutSec(3600)
                .scheduledAt(scheduledAt)
                .stateRevision(10L)
                .failCount(0)
                .build();
    }

    private static GitRepoPO repo(boolean archived) {
        var po = new GitRepoPO();
        po.setArchived(archived);
        return po;
    }

    private static GitRepoPO archivedRepo() {
        return repo(true);
    }

    private static ScheduledJobRow rowWithProtected(long jobId, int attempt, List<String> tags, boolean protectedRef) {
        return ScheduledJobRow.builder()
                .jobId(jobId).attempt(attempt)
                .pipelineId(10L).stageIid(1).jobIid(1)
                .projectId(1L).gitRepoId(null)
                .tags(tags).tagCount(tags.size())
                .protectedRef(protectedRef).sharedEnabled(true).timeoutSec(3600)
                .scheduledAt(Instant.now())
                .stateRevision(10L)
                .failCount(0)
                .build();
    }

    private static ScheduledJobRow rowWithTimeout(long jobId, int attempt, List<String> tags, int timeoutSec) {
        return ScheduledJobRow.builder()
                .jobId(jobId).attempt(attempt)
                .pipelineId(10L).stageIid(1).jobIid(1)
                .projectId(1L).gitRepoId(null)
                .tags(tags).tagCount(tags.size())
                .protectedRef(false).sharedEnabled(true).timeoutSec(timeoutSec)
                .scheduledAt(Instant.now())
                .stateRevision(10L)
                .failCount(0)
                .build();
    }

    @BeforeEach
    void setUp() {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:fetch_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        ds.setUser("sa");
        queue = new ScheduledJobQueue(ds);
    }

    @Test
    void fetchReturnsNullImmediatelyWhenHubStopping() {
        // While draining, fetch must not block or claim: return null at once so the runner stops renewing.
        hub.stop();

        var start = System.nanoTime();
        var result = biz().fetch(criteria(true));
        var elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertNull(result);
        assertThat(elapsed.toMillis() < 200).as("fetch must return at once after shutdown, elapsed=" + elapsed.toMillis()).isTrue();
        verify(jobApi, never()).claim(any(), any(), any());
    }

    private JobDispatcher biz() {
        return new JobDispatcher(hub, jobApi, runnerApi, gitRepoRepo, queue, PROPS);
    }

    @Test
    void claimsEligibleCandidate() {
        queue.upsert(row(1L, 1, List.of()));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var result = biz().fetch(criteria(true));

        assertNotNull(result);
        assertTrue(queue.queryCandidate(ALL).isEmpty());
    }

    @Test
    void wakesOnSignalAfterEmptyQuery() throws Exception {
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));
        var executor = Executors.newSingleThreadExecutor();
        try {
            var future = executor.submit(() -> biz().fetch(criteria(true)));
            Thread.sleep(150);
            queue.upsert(row(1L, 1, List.of()));
            hub.signal(new JobSignal(1L, null, true));

            var result = future.get(3, TimeUnit.SECONDS);
            assertNotNull(result);
            assertTrue(queue.queryCandidate(ALL).isEmpty());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void notFoundRemovesRowAndReturnsNull() {
        queue.upsert(row(1L, 1, List.of()));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(JobClaimResult.Rejected.NOT_FOUND)));

        var result = biz().fetch(criteria(true));

        assertNull(result);
        assertTrue(queue.queryCandidate(ALL).isEmpty());
    }

    @Test
    void notScheduledKeepsRowForWatch() {
        queue.upsert(row(1L, 1, List.of()));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(JobClaimResult.Rejected.NOT_SCHEDULED)));

        var result = biz().fetch(criteria(true));

        assertNull(result);
        assertEquals(1, queue.queryCandidate(ALL).size());
    }

    @Test
    void casConflictKeepsRowWhenNoLongerScheduled() {
        queue.upsert(row(1L, 1, List.of()));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(JobClaimResult.Rejected.CAS_CONFLICT)));
        when(jobApi.state(any(), any())).thenReturn(IResponse.ok((JobStateVO) null));

        var result = biz().fetch(criteria(true));

        assertNull(result);
        assertEquals(1, queue.queryCandidate(ALL).size());
    }

    @Test
    void casConflictCooldownsHeadWhenStillScheduled() {
        queue.upsert(row(1L, 1, List.of()));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(JobClaimResult.Rejected.CAS_CONFLICT)));
        var state = mock(JobStateVO.class);
        when(state.isScheduled()).thenReturn(true);
        when(jobApi.state(any(), any())).thenReturn(IResponse.ok(state));

        var result = biz().fetch(criteria(true));

        assertNull(result);
        assertTrue(queue.queryCandidate(ALL).isEmpty());
        queue.setCooldown(1L, 1, Instant.EPOCH, 1);
        assertEquals(1, queue.queryCandidate(ALL).size());
    }

    @Test
    void claimFailureFailsTheFetch() {
        queue.upsert(row(1L, 1, List.of()));
        when(jobApi.claim(any(), any(), any()))
                .thenReturn(IResponse.<JobClaimVO>failed("WORKFLOW_UNAVAILABLE", "boom"));

        assertThatThrownBy(() -> biz().fetch(criteria(true)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to claim job");
    }

    @Test
    void cooldownRecheckFailureKeepsTheRowAndSkipsCooldown() {
        queue.upsert(row(1L, 1, List.of()));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(JobClaimResult.Rejected.CAS_CONFLICT)));
        when(jobApi.state(any(), any())).thenThrow(new IllegalStateException("workflow down"));

        var result = biz().fetch(criteria(true));

        // A failing re-check must never fail the fetch nor apply a backoff: the next window retries.
        assertNull(result);
        assertEquals(1, queue.queryCandidate(ALL).size());
    }

    @Test
    void ineligibleByTagsSkipsClaim() {
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.PROJECT).projectId(1L)
                .refProtected(false).runUntagged(false)
                .timeoutMaxSec(null).tags(List.of("a")).locked(false).enabled(true)
                .build();
        queue.upsert(row(1L, 1, List.of("b")));

        var result = biz().fetch(runner);

        assertNull(result);
        verify(jobApi, never()).claim(any(), any(), any());
    }

    @Test
    void timesOutWhenNoCandidate() {
        var start = System.nanoTime();
        var result = biz().fetch(criteria(true));
        var elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertNull(result);
        assertThat(elapsed.toMillis() >= 250).as("elapsed=" + elapsed.toMillis()).isTrue();
    }

    @Test
    void offlineRunnerRejectedUpfront() {
        queue.upsert(row(1L, 1, List.of()));
        var offline = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.PROJECT).projectId(1L)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(false)
                .build();

        assertNull(biz().fetch(offline));
        verify(jobApi, never()).claim(any(), any(), any());
    }

    @Test
    void cooldownCarriesSharedEnabledFromCandidateRow() {
        // CAS_CONFLICT at the head while still SCHEDULED backs off; sharedEnabled must pass through unchanged.
        queue.upsert(rowShared(1L, 1, List.of(), false));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(JobClaimResult.Rejected.CAS_CONFLICT)));
        var state = mock(JobStateVO.class);
        when(state.isScheduled()).thenReturn(true);
        when(jobApi.state(any(), any())).thenReturn(IResponse.ok(state));

        assertNull(biz().fetch(criteria(true)));

        verify(hub).signalAt(argThat(e -> !e.sharedEnabled()), any());
    }

    @Test
    void systemRunnerSkipsSharedDisabledJob() {
        queue.upsert(rowShared(1L, 1, List.of(), false));

        var systemRunner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.SYSTEM).projectId(null).gitRepoId(null)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();

        var result = biz().fetch(systemRunner);

        assertThat(result).as("SYSTEM runner must not claim a shared_enabled=FALSE job").isNull();
        verify(jobApi, never()).claim(any(), any(), any());
        assertFalse(queue.queryCandidate(CandidateQuery.builder()
                .scope(RunnerScope.PROJECT).projectId(1L).refProtected(false).runUntagged(true).limit(64).build()).isEmpty());
    }

    @Test
    void lockedRunnerClaimsOnlyItsOwnProject() {
        var runner = lockedRunner(100L);
        queue.upsert(rowForProject(1L, 1, List.of(), 100L));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("locked runner may claim when its project binding matches the job").isNotNull();
    }

    @Test
    void lockedRunnerSkipsOtherProjectCandidate() {
        var runner = lockedRunner(100L);
        queue.upsert(rowForProject(1L, 1, List.of(), 200L));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("locked runner must not claim a job outside its project binding").isNull();
        assertFalse(queue.queryCandidate(CandidateQuery.builder()
                .scope(RunnerScope.PROJECT).projectId(200L).refProtected(false).runUntagged(true).limit(64).build()).isEmpty());
    }

    @Test
    void untaggedJobSkippedWhenRunnerRunUntaggedFalse() {
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.SYSTEM).projectId(null).gitRepoId(null)
                .refProtected(false).runUntagged(false)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
        queue.upsert(row(1L, 1, List.of()));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("untagged job must be skipped when runner.runUntagged=false").isNull();
    }

    @Test
    void taggedJobSkippedWhenRunnerHasNoTags() {
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.SYSTEM).projectId(null).gitRepoId(null)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
        queue.upsert(row(1L, 1, List.of("linux")));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("job with tags must be skipped when the runner has none").isNull();
    }

    @Test
    void mixedQueueSkipsIneligibleThenClaimsEligible() {
        var runner = criteria(true);
        queue.upsert(row(1L, 1, List.of("linux")));
        queue.upsert(row(2L, 1, List.of()));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("skip the ineligible candidate (job1 needs a tag), then claim the first eligible one (job2, untagged)").isNotNull();
    }

    @Test
    void repoRunnerClaimsMatchingRepoJob() {
        Long repoA = 9101L;
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.GIT_REPO).projectId(null).gitRepoId(repoA)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
        queue.upsert(rowWithRepo(1L, 1, List.of(), repoA, 1L));
        when(gitRepoRepo.find(repoA)).thenReturn(repo(false));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("REPO runner claims a job with the same git_repo_id").isNotNull();
    }

    @Test
    void repoRunnerSkipsOtherRepoJob() {
        Long repoA = 9102L;
        Long repoB = 9103L;
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.GIT_REPO).projectId(null).gitRepoId(repoA)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
        queue.upsert(rowWithRepo(1L, 1, List.of(), repoB, 1L));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("REPO runner must not claim a job with a different git_repo_id").isNull();
        assertFalse(queue.queryCandidate(CandidateQuery.builder()
                .scope(RunnerScope.GIT_REPO).gitRepoId(repoB).refProtected(false).runUntagged(true).limit(64).build()).isEmpty());
    }

    @Test
    void repoRunnerWithNullRepoIdClaimsNothing() {
        // REPO scope without gitRepoId must match nothing, never everything.
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.GIT_REPO).projectId(null).gitRepoId(null)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
        queue.upsert(row(1L, 1, List.of()));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("REPO scope with gitRepoId=null matches no job").isNull();
    }

    @Test
    void deletedRepoCandidateSkippedWithoutClaimOrCooldown() {
        // Unlinked repo: find() returns null because GitRepoDao filters DELETED_AT.
        queue.upsert(rowWithRepo(1L, 1, List.of(), DELETED_REPO_ID, 1L));
        when(gitRepoRepo.find(DELETED_REPO_ID)).thenReturn(null);

        var result = biz().fetch(gitRepoRunner(DELETED_REPO_ID));

        assertThat(result).as("unlinked repo must not be dispatched").isNull();
        verify(gitRepoRepo, atLeastOnce()).find(DELETED_REPO_ID);
        verify(jobApi, never()).claim(any(), any(), any());
        verify(hub, never()).signalAt(any(), any());
        assertTrue(queue.contains(1L, 1), "skipped candidate stays queued, with no cooldown");
    }

    @Test
    void archivedRepoCandidateStillClaimed() {
        // Archived != deleted: GitRepoRepo.find still returns the PO, so the candidate stays eligible.
        queue.upsert(rowWithRepo(1L, 1, List.of(), ARCHIVED_REPO_ID, 1L));
        when(gitRepoRepo.find(ARCHIVED_REPO_ID)).thenReturn(archivedRepo());
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var result = biz().fetch(gitRepoRunner(ARCHIVED_REPO_ID));

        assertThat(result).as("archived repo is reversible; queued job must still run").isNotNull();
        verify(gitRepoRepo, atLeastOnce()).find(ARCHIVED_REPO_ID);
        verify(jobApi).claim(eq(1L), eq(1), eq(1L));
        assertFalse(queue.contains(1L, 1));
    }

    @Test
    void mixedQueueSkipsDeletedRepoThenClaimsNextEligible() {
        var base = Instant.now().minusSeconds(10);
        queue.upsert(rowWithRepoAt(1L, 1, DELETED_REPO_ID, base));
        queue.upsert(rowWithRepoAt(2L, 1, ARCHIVED_REPO_ID, base.plusSeconds(1)));
        queue.upsert(rowWithRepoAt(3L, 1, null, base.plusSeconds(2)));
        when(gitRepoRepo.find(DELETED_REPO_ID)).thenReturn(null);
        when(gitRepoRepo.find(ARCHIVED_REPO_ID)).thenReturn(archivedRepo());
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var result = biz().fetch(systemRunner());

        assertThat(result).as("skip the unlinked-repo job, then claim the archived-repo job").isNotNull();
        verify(jobApi, never()).claim(eq(1L), any(), any());
        verify(jobApi).claim(eq(2L), eq(1), eq(1L));
        assertTrue(queue.contains(1L, 1));
        assertFalse(queue.contains(2L, 1));
    }

    @Test
    void nullGitRepoIdCandidateClaimedWithoutRepoLookup() {
        // SYSTEM-scope jobs have no repo; they must never be treated as deleted.
        queue.upsert(row(1L, 1, List.of()));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var result = biz().fetch(criteria(true));

        assertThat(result).as("job without gitRepoId stays dispatchable").isNotNull();
        verifyNoInteractions(gitRepoRepo);
    }

    @Test
    void refProtectedRunnerClaimsOnlyProtectedRefJob() {
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.SYSTEM).projectId(null).gitRepoId(null)
                .refProtected(true).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
        queue.upsert(rowWithProtected(1L, 1, List.of(), true));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("REF_PROTECTED runner claims a protected-ref job").isNotNull();
    }

    @Test
    void nonRefProtectedRunnerClaimsProtectedRefJob() {
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.SYSTEM).projectId(null).gitRepoId(null)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
        queue.upsert(rowWithProtected(1L, 1, List.of(), true));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("runner without ref protection may still claim a protected-ref job").isNotNull();
    }

    @Test
    void runnerWithTimeoutCapSkipsLongerJob() {
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.SYSTEM).projectId(null).gitRepoId(null)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(100).tags(List.of()).locked(false).enabled(true)
                .build();
        queue.upsert(rowWithTimeout(1L, 1, List.of(), 200));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("job timeout above the runner limit must not match").isNull();
    }

    @Test
    void runnerWithTimeoutCapClaimsShorterJob() {
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.SYSTEM).projectId(null).gitRepoId(null)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(100).tags(List.of()).locked(false).enabled(true)
                .build();
        queue.upsert(rowWithTimeout(1L, 1, List.of(), 50));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("job timeout below the runner limit may be claimed").isNotNull();
    }

    @Test
    void projectRunnerWithoutProjectIdClaimsNothing() {
        // PROJECT scope without projectId must match nothing, never everything.
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.PROJECT).projectId(null).gitRepoId(null)
                .refProtected(false).runUntagged(true)
                .timeoutMaxSec(null).tags(List.of()).locked(false).enabled(true)
                .build();
        queue.upsert(row(1L, 1, List.of()));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("PROJECT scope with projectId=null matches no job").isNull();
    }

    @Test
    void taggedJobVisibleOnlyWhenRunUntaggedFalse() {
        var runner = RunnerFetchCriteria.builder()
                .id(1).scope(RunnerScope.SYSTEM).projectId(null).gitRepoId(null)
                .refProtected(false).runUntagged(false)
                .timeoutMaxSec(null).tags(List.of("linux")).locked(false).enabled(true)
                .build();
        queue.upsert(row(1L, 1, List.of()));
        queue.upsert(row(2L, 1, List.of("linux")));
        when(jobApi.claim(any(), any(), any())).thenReturn(IResponse.ok(JobClaimVO.of(claimed())));

        var claimed = biz().fetch(runner);
        assertThat(claimed).as("with runUntagged=false only tagged jobs are visible and claimable").isNotNull();
    }
}
