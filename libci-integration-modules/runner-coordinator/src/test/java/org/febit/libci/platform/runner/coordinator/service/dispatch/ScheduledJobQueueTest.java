/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.runner.coordinator.model.fetch.CandidateQuery;
import org.febit.libci.platform.runner.coordinator.model.fetch.ScheduledJobRow;
import org.febit.libci.platform.runner.coordinator.util.h2.Bindings;
import org.febit.libci.platform.runner.coordinator.util.h2.Jdbc;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduledJobQueueTest {

    private ScheduledJobQueue queue;
    private DataSource ds;

    private static CandidateQuery systemQuery() {
        return CandidateQuery.builder()
                .scope(RunnerScope.SYSTEM).refProtected(false).runUntagged(true).limit(64).build();
    }

    private static ScheduledJobRow baseRecord(long jobId, int attempt, long rev) {
        return baseRecordWithProject(jobId, attempt, 100L, rev);
    }

    private static ScheduledJobRow baseRecordWithProject(long jobId, int attempt, long projectId, long rev) {
        return ScheduledJobRow.builder()
                .jobId(jobId).attempt(attempt)
                .pipelineId(100L).stageIid(1).jobIid(1)
                .projectId(projectId).gitRepoId(null)
                .tags(List.of("a")).tagCount(1)
                .protectedRef(true).sharedEnabled(true).timeoutSec(60)
                .scheduledAt(Instant.EPOCH).stateRevision(rev).failCount(0)
                .build();
    }

    private static ScheduledJobRow baseRecordWithRepo(long jobId, int attempt, Long repoId, long rev) {
        return ScheduledJobRow.builder()
                .jobId(jobId).attempt(attempt)
                .pipelineId(100L).stageIid(1).jobIid(1)
                .projectId(null).gitRepoId(repoId)
                .tags(List.of("a")).tagCount(1)
                .protectedRef(true).sharedEnabled(true).timeoutSec(60)
                .scheduledAt(Instant.EPOCH).stateRevision(rev).failCount(0)
                .build();
    }

    private static ScheduledJobRow baseRecordShared(long jobId, int attempt, boolean sharedEnabled, long rev) {
        return ScheduledJobRow.builder()
                .jobId(jobId).attempt(attempt)
                .pipelineId(100L).stageIid(1).jobIid(1)
                .projectId(100L).gitRepoId(null)
                .tags(List.of("a")).tagCount(1)
                .protectedRef(true).sharedEnabled(sharedEnabled).timeoutSec(60)
                .scheduledAt(Instant.EPOCH).stateRevision(rev).failCount(0)
                .build();
    }

    @AfterEach
    void cleanup() {
        if (queue != null) {
            queue.truncate();
            queue = null;
        }
    }

    private ScheduledJobQueue newQueue() {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:store_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        ds.setUser("sa");
        var s = new ScheduledJobQueue(ds);
        this.queue = s;
        this.ds = ds;
        return s;
    }

    private void backdate(long jobId, int attempt, Instant createdAt) {
        Jdbc.update(ds,
                "UPDATE scheduled_job SET created_at = ? WHERE job_id = ? AND attempt = ?",
                "backdate scheduled_job",
                Bindings.of(createdAt), Bindings.of(jobId), Bindings.of(attempt));
    }

    @Test
    void compiles() {
        newQueue();
    }

    @Test
    void upsertEnqueuesVisibleCandidate() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 2, 10));
        var actual = queue.queryCandidate(systemQuery());
        assertTrue(actual.stream().anyMatch(r -> new ScheduledJobRow.Id(1L, 2).equals(r.id())));
    }

    @Test
    void upsertSkipsStaleRevision() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.upsert(baseRecord(1L, 1, 9));
        assertEquals(10, queue.queryCandidate(systemQuery()).getFirst().stateRevision());
    }

    /**
     * A redelivered or startup-replayed event carries the very revision the row already reflects. Treating it as a
     * fresh enqueue would clear the backoff and let every restart unfreeze the whole queue.
     */
    @Test
    void upsertOfTheSameRevisionKeepsTheCooldownState() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.setCooldown(1L, 1, Instant.EPOCH, 3);

        queue.upsert(baseRecord(1L, 1, 10));

        assertEquals(3, queue.queryCandidate(systemQuery()).getFirst().failCount());
    }

    @Test
    void upsertOfTheSameRevisionKeepsCreatedAt() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        backdate(1L, 1, Instant.parse("2020-01-01T00:00:00Z"));

        queue.upsert(baseRecord(1L, 1, 10));

        assertEquals(1, queue.listStuck(Instant.parse("2020-01-02T00:00:00Z"), 10).size());
    }

    @Test
    void removeDequeuedByClaimed() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 5));
        queue.remove(1L, 1, 5);
        assertTrue(queue.queryCandidate(systemQuery()).isEmpty());
    }

    @Test
    void removeIsRevGated() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.remove(1L, 1, 5);
        assertEquals(1, queue.queryCandidate(systemQuery()).size());
    }

    @Test
    void setCooldownDequeuesCandidate() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.setCooldown(1L, 1, Instant.now().plusSeconds(30), 0);
        assertTrue(queue.queryCandidate(systemQuery()).isEmpty());
    }

    @Test
    void expiredCooldownIsDirectlyClaimable() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.setCooldown(1L, 1, Instant.EPOCH, 0);
        assertEquals(1, queue.queryCandidate(systemQuery()).size());
    }

    @Test
    void reconcileRemoveDequeuesStaleRows() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.upsert(baseRecord(2L, 1, 12));
        queue.reconcileRemoveStale(Set.of(), 12);
        var actual = queue.queryCandidate(systemQuery());
        assertEquals(1, actual.size());
        assertEquals(new ScheduledJobRow.Id(2L, 1), actual.getFirst().id());
    }

    @Test
    void reconcileRemoveIsRevGated() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 20));
        queue.reconcileRemoveStale(Set.of(), 15);
        assertEquals(1, queue.queryCandidate(systemQuery()).size());
    }

    @Test
    void queryCandidate_projectScope_requiresProjectId() {
        var queue = newQueue();
        queue.upsert(baseRecordWithProject(1L, 1, 200L, 10));
        assertTrue(queue.queryCandidate(CandidateQuery.builder()
                .scope(RunnerScope.PROJECT).refProtected(false).runUntagged(true).limit(64).build()).isEmpty());
        assertTrue(queue.queryCandidate(CandidateQuery.builder()
                        .scope(RunnerScope.PROJECT).projectId(200L).refProtected(false).runUntagged(true).limit(64).build())
                .stream().anyMatch(r -> new ScheduledJobRow.Id(1L, 1).equals(r.id())));
    }

    @Test
    void queryCandidate_repoScope_requiresRepoId() {
        var queue = newQueue();
        Long repoId = 9101L;
        queue.upsert(baseRecordWithRepo(1L, 1, repoId, 10));
        assertTrue(queue.queryCandidate(CandidateQuery.builder()
                .scope(RunnerScope.GIT_REPO).refProtected(false).runUntagged(true).limit(64).build()).isEmpty());
        assertTrue(queue.queryCandidate(CandidateQuery.builder()
                        .scope(RunnerScope.GIT_REPO).gitRepoId(repoId).refProtected(false).runUntagged(true).limit(64).build())
                .stream().anyMatch(r -> new ScheduledJobRow.Id(1L, 1).equals(r.id())));
    }

    @Test
    void queryCandidate_systemScope_excludesSharedDisabled() {
        var queue = newQueue();
        queue.upsert(baseRecordShared(1L, 1, true, 10));
        queue.upsert(baseRecordShared(2L, 1, false, 10));
        var ids = queue.queryCandidate(systemQuery()).stream().map(ScheduledJobRow::id).toList();
        assertThat(ids.contains(new ScheduledJobRow.Id(1L, 1))).as("shared_enabled=TRUE job is hit by the SYSTEM bucket").isTrue();
        assertThat(ids.contains(new ScheduledJobRow.Id(2L, 1))).as("shared_enabled=FALSE job is not hit by the SYSTEM bucket").isFalse();
    }

    @Test
    void queryCandidate_excludesCooldownRows() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.setCooldown(1L, 1, Instant.now().plusSeconds(30), 0);
        assertTrue(queue.queryCandidate(systemQuery()).isEmpty());
        queue.setCooldown(1L, 1, Instant.EPOCH, 0);
        assertEquals(1, queue.queryCandidate(systemQuery()).size());
    }

    @Test
    void reconcileRemoveStale_keepsLiveAndRemovesStale() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.upsert(baseRecord(1L, 2, 10));
        var removed = queue.reconcileRemoveStale(Set.of(new ScheduledJobRow.Id(1L, 1)), 100L);
        assertEquals(1, removed);
        var ids = queue.queryCandidate(systemQuery()).stream().map(ScheduledJobRow::id).toList();
        assertEquals(List.of(new ScheduledJobRow.Id(1L, 1)), ids);
    }

    @Test
    void reconcileRemoveStale_removesAllStaleWhenLiveEmpty() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.upsert(baseRecord(2L, 1, 10));
        assertEquals(2, queue.reconcileRemoveStale(Set.of(), 100L));
        assertTrue(queue.queryCandidate(systemQuery()).isEmpty());
    }

    @Test
    void statsOf_bucketsByAgeAndCooldown() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.upsert(baseRecord(2L, 1, 10));
        queue.upsert(baseRecord(3L, 1, 10));
        queue.upsert(baseRecord(4L, 1, 10));
        var now = Instant.now();
        backdate(2L, 1, now.minus(Duration.ofMinutes(2)));
        backdate(3L, 1, now.minus(Duration.ofMinutes(10)));
        queue.setCooldown(4L, 1, now.plusSeconds(60), 1);

        var stats = queue.statsOf(now);

        assertEquals(4, stats.total());
        assertEquals(2, stats.freshCount());
        assertEquals(1, stats.midCount());
        assertEquals(1, stats.oldCount());
        assertEquals(1, stats.cooldownCount());
    }

    @Test
    void statsOf_onEmptyQueueIsAllZeroes() {
        assertEquals(new ScheduledJobQueue.QueueStats(0, 0, 0, 0, 0), newQueue().statsOf(Instant.now()));
    }

    @Test
    void listStuck_returnsOldestFirstAndHonoursLimit() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));
        queue.upsert(baseRecord(2L, 1, 10));
        queue.upsert(baseRecord(3L, 1, 10));
        var t0 = Instant.parse("2026-01-01T00:00:00Z");
        backdate(1L, 1, t0.plusSeconds(30));
        backdate(2L, 1, t0);
        backdate(3L, 1, t0.plusSeconds(60));

        var stuck = queue.listStuck(t0.plusSeconds(45), 2);

        assertEquals(List.of(2L, 1L), stuck.stream().map(ScheduledJobQueue.StuckJob::jobId).toList());
        assertEquals("job=2@1 stage=1/1 tags=[a] protected=true since=2026-01-01T00:00:00Z",
                stuck.getFirst().toString());
    }

    @Test
    void listStuck_isEmptyWhenNothingIsOldEnough() {
        var queue = newQueue();
        queue.upsert(baseRecord(1L, 1, 10));

        assertTrue(queue.listStuck(Instant.EPOCH, 10).isEmpty());
    }

    @Test
    void reconcileRemoveStale_deletesAcrossChunks() {
        var queue = newQueue();
        var total = 1200;
        for (var jobId = 1; jobId <= total; jobId++) {
            queue.upsert(baseRecord(jobId, 1, 10));
        }
        assertEquals(total, queue.reconcileRemoveStale(Set.of(), 100L));
        assertTrue(queue.queryCandidate(systemQuery()).isEmpty());
    }
}
