/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.metrics;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.git.event.GitEventDecision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GitEventMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    private final GitEventMetrics metrics = new GitEventMetrics(registry);

    @Test
    void countsFinishedByDecision() {
        metrics.record(GitEventDecision.OK);
        metrics.record(GitEventDecision.OK);
        metrics.record(GitEventDecision.TOKEN_STALE);

        assertEquals(2.0, finished("ok"));
        assertEquals(1.0, finished("token-stale"));
    }

    @Test
    void countsRejectionsSeparately() {
        metrics.record(GitEventDecision.OK);
        metrics.record(GitEventDecision.BOUND_MISMATCH);

        assertEquals(1.0, rejected("bound-mismatch"));
        assertThat(registry.getMeters())
                .as("only failure statuses get a rejection counter")
                .noneMatch(m -> GitEventMetrics.REJECTED.equals(m.getId().getName())
                        && "ok".equals(m.getId().getTag("status")));
    }

    @Test
    void countsLogWriteFailuresByDecision() {
        metrics.recordLogWriteFailure(GitEventDecision.OK);
        metrics.recordLogWriteFailure(GitEventDecision.OK);

        assertEquals(2.0, registry.get(GitEventMetrics.LOG_WRITE_FAILED)
                .tag("status", "ok")
                .counter()
                .count());
    }

    @Test
    void countsRefArchiveFailures() {
        metrics.recordRefArchiveFailure();
        metrics.recordRefArchiveFailure();

        assertEquals(2.0, registry.get(GitEventMetrics.REF_ARCHIVE_FAILED)
                .counter()
                .count());
    }

    private double finished(String status) {
        return registry.get(GitEventMetrics.FINISHED)
                .tag("status", status)
                .counter()
                .count();
    }

    private double rejected(String status) {
        return registry.get(GitEventMetrics.REJECTED)
                .tag("status", status)
                .counter()
                .count();
    }
}
