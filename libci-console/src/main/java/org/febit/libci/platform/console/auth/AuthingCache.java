/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import com.alicp.jetcache.anno.CacheInvalidate;
import com.alicp.jetcache.anno.CacheType;
import com.alicp.jetcache.anno.Cached;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.cache.JetCacheNames;
import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.console.model.runner.ScopedRunnerStub;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.GitWebhookRepo;
import org.febit.libci.platform.console.repository.JobAttemptRepo;
import org.febit.libci.platform.console.repository.JobRepo;
import org.febit.libci.platform.console.repository.PipelinePlanRepo;
import org.febit.libci.platform.console.repository.PipelineRepo;
import org.febit.libci.platform.console.repository.StageRepo;
import org.febit.libci.platform.console.repository.dao.ProjectMemberDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceMemberDao;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
@lombok.RequiredArgsConstructor
public class AuthingCache {

    private final ProjectSpaceMemberDao spaceMemberDao;
    private final ProjectMemberDao projectMemberDao;
    private final GitRepoRepo gitRepoRepo;
    private final GitWebhookRepo gitWebhookRepo;
    private final PipelinePlanRepo pipelinePlanRepo;
    private final JobRepo jobRepo;
    private final PipelineRepo pipelineRepo;
    private final StageRepo stageRepo;
    private final JobAttemptRepo jobAttemptRepo;

    @Cached(
            name = JetCacheNames.AUTHING_SPACE_ROLE,
            expire = 5,
            timeUnit = TimeUnit.MINUTES,
            cacheType = CacheType.BOTH,
            syncLocal = true
    )
    @Nullable
    public ProjectSpaceRole spaceRoleOf(long spaceId, long accountId) {
        var po = spaceMemberDao.findBySpaceAndAccount(spaceId, accountId);
        if (po == null) {
            return null;
        }
        return ProjectSpaceRole.of(po.getRole());
    }

    @Cached(
            name = JetCacheNames.AUTHING_PROJECT_ROLE,
            expire = 5,
            timeUnit = TimeUnit.MINUTES,
            cacheType = CacheType.BOTH,
            syncLocal = true
    )
    public Set<ProjectRole> projectRoleOf(long projectId, long accountId) {
        var po = projectMemberDao.findByProjectAndAccount(projectId, accountId);
        return Set.copyOf(po == null ? List.of() : List.copyOf(po.getRoles()));
    }

    /**
     * {@code null} must not be cached: a fresh resource resolved as no project answers 403.
     */
    @Cached(
            name = JetCacheNames.AUTHING_PROJECT_ID,
            expire = 2,
            timeUnit = TimeUnit.MINUTES,
            cacheType = CacheType.LOCAL
    )
    @Nullable
    public Long resolveProjectId(ResourceType resType, Object instanceId) {
        return switch (resType) {
            case SPACE -> throw new IllegalArgumentException(String.format("Unsupported domain type: %s", resType));
            case PROJECT -> (Long) instanceId;
            case GIT_REPO -> gitRepoRepo.findProjectIdById((Long) instanceId);
            case GIT_WEBHOOK -> gitWebhookRepo.findProjectIdById((Long) instanceId);
            case PIPELINE_PLAN -> pipelinePlanRepo.findProjectIdById((Long) instanceId);
            case JOB -> jobRepo.findProjectIdById((Long) instanceId);
            case PIPELINE -> pipelineRepo.findProjectIdById((Long) instanceId);
            case STAGE -> stageRepo.findProjectIdById((UUID) instanceId);
            case JOB_ATTEMPT -> jobAttemptRepo.findProjectIdById((UUID) instanceId);
            case RUNNER -> resolveRunnerProjectId((ScopedRunnerStub) instanceId);
        };
    }

    /**
     * Name and parameter order must match {@link #spaceRoleOf}, or the wrong keys are evicted.
     */
    @CacheInvalidate(name = JetCacheNames.AUTHING_SPACE_ROLE)
    public void evictSpaceRole(long spaceId, long accountId) {
    }

    /**
     * Name and parameter order must match {@link #projectRoleOf}, or the wrong keys are evicted.
     */
    @CacheInvalidate(name = JetCacheNames.AUTHING_PROJECT_ROLE)
    public void evictProjectRole(long projectId, long accountId) {
    }

    @Nullable
    private Long resolveRunnerProjectId(ScopedRunnerStub stub) {
        return switch (stub) {
            case ScopedRunnerStub.System _ -> null;
            case ScopedRunnerStub.Project p -> p.projectId();
            case ScopedRunnerStub.GitRepo r -> gitRepoRepo.findProjectIdById(r.gitRepoId());
        };
    }
}
