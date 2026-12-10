/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.febit.libci.platform.runner.coordinator.model.fetch.CandidateQuery;
import org.febit.libci.platform.runner.coordinator.model.fetch.ScheduledJobRow;
import org.febit.libci.platform.runner.coordinator.util.h2.Binding;
import org.febit.libci.platform.runner.coordinator.util.h2.Bindings;
import org.febit.libci.platform.runner.coordinator.util.h2.Jdbc;
import org.febit.libci.platform.runner.coordinator.util.h2.ResultReaders;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import javax.sql.DataSource;

@Slf4j
public class ScheduledJobQueue {

    public static final Duration STATS_FRESH_WINDOW = Duration.ofMinutes(1);
    public static final Duration STATS_MID_WINDOW = Duration.ofMinutes(5);

    private static final int RECONCILE_DELETE_CHUNK = 500;

    private static final String AND_FALSE = " AND FALSE";

    private static final String DDL = """
            CREATE TABLE IF NOT EXISTS scheduled_job (
                job_id BIGINT NOT NULL,
                attempt INT NOT NULL,
                pipeline_id BIGINT NOT NULL,
                stage_iid INT NOT NULL,
                job_iid INT NOT NULL,
                project_id BIGINT,
                git_repo_id BIGINT,
                tags VARCHAR ARRAY,
                tag_count INT NOT NULL,
                protected_ref BOOLEAN NOT NULL,
                shared_enabled BOOLEAN NOT NULL,
                timeout_sec INT NOT NULL,
                scheduled_at TIMESTAMP NOT NULL,
                cooldown_until TIMESTAMP,
                fail_count INT NOT NULL,
                state_revision BIGINT NOT NULL,
                created_at TIMESTAMP NOT NULL,
                PRIMARY KEY (job_id, attempt)
            );
            CREATE INDEX IF NOT EXISTS idx_project ON scheduled_job (project_id, scheduled_at);
            CREATE INDEX IF NOT EXISTS idx_git_repo ON scheduled_job (git_repo_id, scheduled_at);
            CREATE INDEX IF NOT EXISTS idx_scheduled ON scheduled_job (scheduled_at);
            """;

    private final DataSource ds;

    public ScheduledJobQueue(DataSource ds) {
        this.ds = ds;
        initSchema();
    }

    private static String buildQuerySql(CandidateQuery q, Consumer<Binding> bind) {
        var sql = new StringBuilder(
                "SELECT pipeline_id, stage_iid, job_iid, attempt, job_id, project_id, git_repo_id, " +
                        "shared_enabled, tags, tag_count, fail_count, state_revision, " +
                        "protected_ref, timeout_sec, scheduled_at, cooldown_until, created_at " +
                        "FROM scheduled_job WHERE (cooldown_until IS NULL OR cooldown_until <= ?)");
        bind.accept(Bindings.of(Instant.now()));

        appendScopePredicate(q, sql, bind);
        if (q.refProtected()) {
            sql.append(" AND protected_ref = TRUE");
        }
        if (!q.runUntagged()) {
            sql.append(" AND tag_count > 0");
        }
        if (q.timeoutMaxSec() != null) {
            sql.append(" AND (? >= timeout_sec)");
            bind.accept(Bindings.of(q.timeoutMaxSec()));
        }
        sql.append(" ORDER BY scheduled_at ASC LIMIT ?");
        bind.accept(Bindings.of(q.limit()));
        return sql.toString();
    }

    private static void appendScopePredicate(CandidateQuery q, StringBuilder sql, Consumer<Binding> bind) {
        switch (q.scope()) {
            case PROJECT -> {
                if (q.projectId() == null) {
                    sql.append(AND_FALSE);
                    return;
                }
                sql.append(" AND project_id = ?");
                bind.accept(Bindings.of(q.projectId()));
            }
            case GIT_REPO -> {
                if (q.gitRepoId() == null) {
                    sql.append(AND_FALSE);
                    return;
                }
                sql.append(" AND git_repo_id = ?");
                bind.accept(Bindings.ofNullable(q.gitRepoId()));
            }
            case SYSTEM -> {
                sql.append(" AND shared_enabled = TRUE");
            }
        }
    }

    private static List<Binding> insertBinds(ScheduledJobRow rec) {
        var now = Instant.now();
        return List.of(
                Bindings.of(rec.jobId()),
                Bindings.of(rec.attempt()),
                Bindings.of(rec.pipelineId()),
                Bindings.of(rec.stageIid()),
                Bindings.of(rec.jobIid()),
                Bindings.ofNullable(rec.projectId()),
                Bindings.ofNullable(rec.gitRepoId()),
                Bindings.of(rec.tags()),
                Bindings.of(rec.tagCount()),
                Bindings.of(rec.protectedRef()),
                Bindings.of(rec.sharedEnabled()),
                Bindings.of(rec.timeoutSec()),
                Bindings.of(rec.scheduledAt()),
                Bindings.of(rec.stateRevision()),
                Bindings.of(now)
        );
    }

    private static List<Binding> updateBinds(ScheduledJobRow rec) {
        var now = Instant.now();
        return List.of(
                Bindings.of(rec.pipelineId()),
                Bindings.of(rec.stageIid()),
                Bindings.of(rec.jobIid()),
                Bindings.ofNullable(rec.projectId()),
                Bindings.ofNullable(rec.gitRepoId()),
                Bindings.of(rec.tags()),
                Bindings.of(rec.tagCount()),
                Bindings.of(rec.protectedRef()),
                Bindings.of(rec.sharedEnabled()),
                Bindings.of(rec.timeoutSec()),
                Bindings.of(rec.scheduledAt()),
                Bindings.of(rec.stateRevision()),
                Bindings.of(now),
                Bindings.of(rec.jobId()),
                Bindings.of(rec.attempt())
        );
    }

    private void initSchema() {
        try (var conn = ds.getConnection();
             var stmt = conn.createStatement()) {
            for (var ddl : DDL.split(";")) {
                var sql = ddl.strip();
                if (!sql.isEmpty()) {
                    stmt.execute(sql);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to init scheduled_job schema", e);
        }
    }

    public synchronized int upsert(ScheduledJobRow rec) {
        var affected = 0;
        try {
            affected = Jdbc.transact(ds, conn -> doUpsert(conn, rec));
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Failed to upsert scheduled_job: " + rec.jobId() + '/' + rec.attempt(), e
            );
        }
        if (affected > 0) {
            log.trace(
                    "[Queue] ENQUEUE jobId={} attempt={} projectId={} gitRepoId={} rev={} tags={} protectedRef={} sharedEnabled={} timeoutSec={}",
                    rec.jobId(), rec.attempt(), rec.projectId(), rec.gitRepoId(), rec.stateRevision(),
                    rec.tags(), rec.protectedRef(), rec.sharedEnabled(), rec.timeoutSec()
            );
        } else {
            log.trace(
                    "[Queue] ENQUEUE skipped(stale rev) jobId={} attempt={} rev={}",
                    rec.jobId(), rec.attempt(), rec.stateRevision()
            );
        }
        return affected;
    }

    private int doUpsert(Connection conn, ScheduledJobRow rec) throws SQLException {
        var currentRev = selectRev(conn, rec.jobId(), rec.attempt());
        if (currentRev == null) {
            return insertRow(conn, rec);
        }
        // Same revision means the very event this row already reflects: the cooldown and fail count the row
        // accumulated must not be reset.
        if (rec.stateRevision() <= currentRev) {
            return 0;
        }
        return updateRow(conn, rec);
    }

    private @Nullable Long selectRev(Connection conn, long jobId, int attempt) throws SQLException {
        var sql = "SELECT state_revision FROM scheduled_job WHERE job_id = ? AND attempt = ? FOR UPDATE";
        try (var ps = conn.prepareStatement(sql)) {
            ps.setLong(1, jobId);
            ps.setInt(2, attempt);
            try (var rs = ps.executeQuery()) {
                if (rs.next()) {
                    return ResultReaders.readLong(rs, "state_revision");
                }
                return null;
            }
        }
    }

    private int insertRow(Connection conn, ScheduledJobRow rec) throws SQLException {
        var sql = """
                INSERT INTO scheduled_job
                  (job_id, attempt, pipeline_id,  stage_iid, job_iid,
                   project_id, git_repo_id, tags, tag_count, protected_ref, shared_enabled, timeout_sec,
                   scheduled_at, cooldown_until, fail_count, state_revision, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, 0, ?, ?)
                """;
        try (var ps = conn.prepareStatement(sql)) {
            Bindings.applyAll(ps, insertBinds(rec));
            return ps.executeUpdate();
        }
    }

    private int updateRow(Connection conn, ScheduledJobRow rec) throws SQLException {
        var sql = """
                UPDATE scheduled_job SET
                   pipeline_id = ?,  stage_iid = ?, job_iid = ?,
                   project_id = ?, git_repo_id = ?, tags = ?, tag_count = ?,
                   protected_ref = ?, shared_enabled = ?, timeout_sec = ?, scheduled_at = ?,
                   cooldown_until = NULL, fail_count = 0,
                   state_revision = ?, created_at = ?
                WHERE job_id = ? AND attempt = ?
                """;
        try (var ps = conn.prepareStatement(sql)) {
            Bindings.applyAll(ps, updateBinds(rec));
            return ps.executeUpdate();
        }
    }

    public synchronized int remove(long jobId, int attempt, long eventRev) {
        var sql = "DELETE FROM scheduled_job WHERE job_id = ? AND attempt = ? AND state_revision <= ?";
        var affected = deleteBy(sql, jobId, attempt, eventRev);
        log.trace(
                "[Queue] DEQUEUE reason=claimed jobId={} attempt={} rev={} removed={}",
                jobId, attempt, eventRev, affected
        );
        return affected;
    }

    public synchronized boolean contains(long jobId, int attempt) {
        return !Jdbc.query(
                ds,
                "SELECT 1 FROM scheduled_job WHERE job_id = ? AND attempt = ?",
                rs -> Boolean.TRUE,
                Bindings.of(jobId),
                Bindings.of(attempt)
        ).isEmpty();
    }

    public synchronized int reconcileRemoveStale(Set<ScheduledJobRow.Id> live, long snapshotRev) {
        var stale = listStaleIds(snapshotRev);
        if (stale.isEmpty()) {
            return 0;
        }
        var doomed = new ArrayList<ScheduledJobRow.Id>(stale.size());
        for (var id : stale) {
            if (!live.contains(id)) {
                doomed.add(id);
            }
        }
        var affected = 0;
        for (var from = 0; from < doomed.size(); from += RECONCILE_DELETE_CHUNK) {
            var to = Math.min(from + RECONCILE_DELETE_CHUNK, doomed.size());
            affected += deleteStale(doomed.subList(from, to), snapshotRev);
        }
        if (affected > 0) {
            log.trace(
                    "[Queue] DEQUEUE reason=reconcile removed={} snapshotRev={} liveSize={} staleSize={}",
                    affected, snapshotRev, live.size(), stale.size()
            );
        }
        return affected;
    }

    private List<ScheduledJobRow.Id> listStaleIds(long snapshotRev) {
        return Jdbc.query(
                ds,
                "SELECT job_id, attempt FROM scheduled_job WHERE state_revision < ?",
                rs -> new ScheduledJobRow.Id(rs.getLong("job_id"), rs.getInt("attempt")),
                Bindings.of(snapshotRev)
        );
    }

    private int deleteStale(List<ScheduledJobRow.Id> ids, long snapshotRev) {
        var sql = new StringBuilder("DELETE FROM scheduled_job WHERE state_revision < ? AND (job_id, attempt) IN (")
                .repeat("(?, ?), ", ids.size() - 1)
                .append("(?, ?))");
        var binds = new ArrayList<Binding>(1 + ids.size() * 2);
        binds.add(Bindings.of(snapshotRev));
        for (var id : ids) {
            binds.add(Bindings.of(id.jobId()));
            binds.add(Bindings.of(id.attempt()));
        }
        return Jdbc.update(
                ds, sql.toString(), "reconcile remove stale scheduled_job",
                binds.toArray(new Binding[0])
        );
    }

    private int deleteBy(String sql, long jobId, int attempt, long rev) {
        return Jdbc.update(
                ds, sql, "delete scheduled_job: " + jobId + '/' + attempt,
                Bindings.of(jobId), Bindings.of(attempt), Bindings.of(rev)
        );
    }

    public synchronized int setCooldown(long jobId, int attempt, Instant cooldownUntil, int failCount) {
        var sql = """
                UPDATE scheduled_job
                SET cooldown_until = ?, fail_count = ?
                WHERE job_id = ? AND attempt = ?
                """;
        var affected = Jdbc.update(
                ds, sql, "set COOLDOWN: " + jobId + '/' + attempt,
                Bindings.of(cooldownUntil), Bindings.of(failCount), Bindings.of(jobId), Bindings.of(attempt)
        );
        log.trace(
                "[Queue] COOLDOWN applied jobId={} attempt={} until={} failCount={} rowsUpdated={}",
                jobId, attempt, cooldownUntil, failCount, affected
        );
        return affected;
    }

    public synchronized void truncate() {
        Jdbc.update(ds, "TRUNCATE TABLE scheduled_job", "truncate scheduled_job");
    }

    public QueueStats statsOf(Instant now) {
        var sql = """
                SELECT
                    COUNT(*) AS total,
                    COALESCE(SUM(CASE WHEN created_at > ? THEN 1 ELSE 0 END), 0) AS fresh,
                    COALESCE(SUM(CASE WHEN created_at <= ? AND created_at >= ? THEN 1 ELSE 0 END), 0) AS mid,
                    COALESCE(SUM(CASE WHEN created_at < ? THEN 1 ELSE 0 END), 0) AS old,
                    COALESCE(SUM(CASE WHEN cooldown_until > ? THEN 1 ELSE 0 END), 0) AS cooldown
                FROM scheduled_job
                """;
        var freshAfter = now.minus(STATS_FRESH_WINDOW);
        var midAfter = now.minus(STATS_MID_WINDOW);

        return Jdbc.query(
                ds, sql,
                rs -> new QueueStats(
                        Math.toIntExact(rs.getLong("total")),
                        Math.toIntExact(rs.getLong("fresh")),
                        Math.toIntExact(rs.getLong("mid")),
                        Math.toIntExact(rs.getLong("old")),
                        Math.toIntExact(rs.getLong("cooldown"))
                ),
                Bindings.of(freshAfter),
                Bindings.of(freshAfter),
                Bindings.of(midAfter),
                Bindings.of(midAfter),
                Bindings.of(now)
        ).getFirst();
    }

    public List<StuckJob> listStuck(Instant before, int limit) {
        var sql = """
                SELECT job_id, attempt, pipeline_id, stage_iid, job_iid,
                       tags, protected_ref, shared_enabled, created_at
                FROM scheduled_job
                WHERE created_at < ?
                ORDER BY created_at ASC
                LIMIT ?
                """;
        return Jdbc.query(ds, sql, rs -> new StuckJob(
                rs.getLong("job_id"),
                rs.getInt("attempt"),
                rs.getLong("pipeline_id"),
                rs.getInt("stage_iid"),
                rs.getInt("job_iid"),
                ResultReaders.readTags(rs),
                rs.getBoolean("protected_ref"),
                rs.getBoolean("shared_enabled"),
                ResultReaders.readInstant(rs, "created_at")
        ), Bindings.of(before), Bindings.of(limit));
    }

    public List<ScheduledJobRow> queryCandidate(CandidateQuery q) {
        var binds = new ArrayList<Binding>();
        var sql = buildQuerySql(q, binds::add);

        return Jdbc.query(ds, sql, rs -> new ScheduledJobRow(
                rs.getLong("job_id"),
                rs.getInt("attempt"),
                rs.getLong("pipeline_id"),
                rs.getInt("stage_iid"),
                rs.getInt("job_iid"),
                ResultReaders.readLong(rs, "project_id"),
                ResultReaders.readLong(rs, "git_repo_id"),
                ResultReaders.readTags(rs),
                rs.getInt("tag_count"),
                rs.getBoolean("protected_ref"),
                rs.getBoolean("shared_enabled"),
                rs.getInt("timeout_sec"),
                ResultReaders.readInstant(rs, "scheduled_at"),
                rs.getLong("state_revision"),
                rs.getInt("fail_count")
        ), binds.toArray(new Binding[0]));
    }

    public record QueueStats(
            int total,
            int freshCount,
            int midCount,
            int oldCount,
            int cooldownCount
    ) {
    }

    public record StuckJob(
            long jobId,
            int attempt,
            long pipelineId,
            int stageIid,
            int jobIid,
            List<String> tags,
            boolean protectedRef,
            boolean sharedEnabled,
            Instant createdAt
    ) {

        @Override
        public String toString() {
            return "job=" + jobId + "@" + attempt
                    + " stage=" + stageIid + "/" + jobIid
                    + " tags=" + tags
                    + " protected=" + protectedRef
                    + " since=" + createdAt;
        }
    }
}
