/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.fetch;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.runner.RunnerScope;

import java.time.Instant;
import java.util.List;

import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;

class FetchSerializationTest {

    private static final Long REPO = 9101L;

    @Test
    void query() {
        var q = CandidateQuery.builder()
                .scope(RunnerScope.PROJECT)
                .projectId(7L)
                .gitRepoId(REPO)
                .refProtected(true)
                .runUntagged(false)
                .timeoutMaxSec(120)
                .limit(10)
                .build();
        assertJsonPath(JacksonUtils.toNamedMap(q))
                .isEqualTo("$.projectId", 7L)
                .isEqualTo("$.limit", 10)
                .isNotNull("$.scope");
    }

    @Test
    void signal() {
        var s = new JobSignal(7L, REPO, true);
        assertJsonPath(JacksonUtils.toNamedMap(s))
                .isEqualTo("$.sharedEnabled", true)
                .isEqualTo("$.projectId", 7L);
    }

    @Test
    void routeKey() {
        var k = RoutingKey.project(7L);
        assertJsonPath(JacksonUtils.toNamedMap(k))
                .isEqualTo("$.scopeId", 7L)
                .isNotNull("$.scope");
    }

    @Test
    void criteria() {
        var c = RunnerFetchCriteria.builder()
                .id(42L)
                .scope(RunnerScope.GIT_REPO)
                .projectId(7L)
                .gitRepoId(REPO)
                .refProtected(true)
                .runUntagged(false)
                .timeoutMaxSec(120)
                .tags(List.of("linux"))
                .locked(false)
                .enabled(true)
                .description("d")
                .version("v1")
                .revision("r1")
                .architecture("amd64")
                .build();
        assertJsonPath(JacksonUtils.toNamedMap(c))
                .isEqualTo("$.id", 42L)
                .isEqualTo("$.locked", false)
                .isNotNull("$.tags");
    }

    @Test
    void scheduledRow() {
        var row = ScheduledJobRow.builder()
                .jobId(1L).attempt(1).pipelineId(2L).stageIid(1).jobIid(1)
                .projectId(7L).gitRepoId(REPO)
                .tags(List.of("a")).tagCount(1)
                .protectedRef(true).sharedEnabled(true).timeoutSec(60)
                .scheduledAt(Instant.parse("2026-10-05T00:00:00Z"))
                .stateRevision(1L).failCount(0)
                .build();
        assertJsonPath(JacksonUtils.toNamedMap(row))
                .isEqualTo("$.jobId", 1L)
                .isEqualTo("$.failCount", 0)
                .isNotNull("$.scheduledAt");
    }
}
