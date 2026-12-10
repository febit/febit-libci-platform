/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.fetch;

import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

import static org.febit.lang.util.Defaults.nvl;

@lombok.Builder(
        builderClassName = "Builder"
)
public record RunnerFetchCriteria(
        long id,
        RunnerScope scope,
        @Nullable Long projectId,
        @Nullable Long gitRepoId,
        boolean refProtected,
        boolean runUntagged,
        @Nullable Integer timeoutMaxSec,
        List<String> tags,
        boolean locked,
        boolean enabled,
        @Nullable String description,
        @Nullable String version,
        @Nullable String revision,
        @Nullable String architecture
) {

    public static RunnerFetchCriteria from(RunnerPO po) {
        var tags = nvl(po.getTags(), List.<String>of());
        var info = po.getInfo();
        return RunnerFetchCriteria.builder()
                .id(po.getId())
                .scope(po.getScope())
                .projectId(po.getProjectId())
                .gitRepoId(po.getGitRepoId())
                .refProtected(po.getAccessLevel() == RunnerAccessLevel.REF_PROTECTED)
                .runUntagged(Boolean.TRUE.equals(po.getRunUntagged()))
                .timeoutMaxSec(po.getTimeoutMaxSec())
                .tags(tags)
                .locked(Boolean.TRUE.equals(po.getLocked()))
                .enabled(Boolean.TRUE.equals(po.getEnabled()))
                .description(po.getDescription())
                .version(info == null ? null : info.version())
                .revision(info == null ? null : info.revision())
                .architecture(info == null ? null : info.architecture())
                .build();
    }

    public CandidateQuery toQuery(int limit) {
        return CandidateQuery.builder()
                .scope(scope)
                .projectId(projectId)
                .gitRepoId(gitRepoId)
                .refProtected(refProtected)
                .runUntagged(runUntagged)
                .timeoutMaxSec(timeoutMaxSec)
                .limit(limit)
                .build();
    }

    public Set<RoutingKey> routingKeys() {
        return switch (scope) {
            case PROJECT -> projectId != null ? Set.of(RoutingKey.project(projectId)) : Set.of();
            case GIT_REPO -> gitRepoId != null ? Set.of(RoutingKey.repo(gitRepoId)) : Set.of();
            case SYSTEM -> Set.of(RoutingKey.system());
        };
    }
}
