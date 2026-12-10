/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
import org.febit.libci.platform.jmodel.po.ProjectMemberPO;
import org.febit.libci.platform.jmodel.po.ProjectSpaceMemberPO;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthingCacheTest {

    private static final Long REPO_ID = 9101L;
    private static final UUID ENTITY_ID = UUID.fromString("6b1e6f4a-0e5a-4a5e-9d5f-9c8f2f1a3b4c");

    @Mock
    private ProjectSpaceMemberDao spaceMemberDao;
    @Mock
    private ProjectMemberDao projectMemberDao;
    @Mock
    private GitRepoRepo gitRepoRepo;
    @Mock
    private GitWebhookRepo gitWebhookRepo;
    @Mock
    private PipelinePlanRepo pipelinePlanRepo;
    @Mock
    private JobRepo jobRepo;
    @Mock
    private PipelineRepo pipelineRepo;
    @Mock
    private StageRepo stageRepo;
    @Mock
    private JobAttemptRepo jobAttemptRepo;

    @InjectMocks
    private AuthingCache cache;

    @Test
    void spaceRoleIsResolvedFromMemberRow() {
        var po = new ProjectSpaceMemberPO();
        po.setSpaceId(21L);
        po.setRole(ProjectSpaceRole.OWNER.name());
        when(spaceMemberDao.findBySpaceAndAccount(21L, 3L)).thenReturn(po);

        assertEquals(ProjectSpaceRole.OWNER, cache.spaceRoleOf(21L, 3L));
    }

    @Test
    void spaceRoleIsNullWithoutMemberRow() {
        when(spaceMemberDao.findBySpaceAndAccount(21L, 3L)).thenReturn(null);

        assertNull(cache.spaceRoleOf(21L, 3L));
    }

    @Test
    void projectRolesAreResolvedAndDeduplicated() {
        var po = new ProjectMemberPO();
        po.setProjectId(7L);
        po.setRoles(List.of(ProjectRole.OWNER, ProjectRole.VIEWER, ProjectRole.OWNER));
        when(projectMemberDao.findByProjectAndAccount(7L, 3L)).thenReturn(po);

        assertThat(cache.projectRoleOf(7L, 3L))
                .containsExactlyInAnyOrder(ProjectRole.OWNER, ProjectRole.VIEWER);
    }

    @Test
    void projectRolesAreEmptyWithoutMemberRow() {
        when(projectMemberDao.findByProjectAndAccount(7L, 3L)).thenReturn(null);

        assertThat(cache.projectRoleOf(7L, 3L)).isEmpty();
    }

    @Test
    void projectIdOfProjectTypeIsTheIdItself() {
        assertEquals(11L, cache.resolveProjectId(ResourceType.PROJECT, 11L));
    }

    @Test
    void projectIdIsResolvedPerResourceType() {
        when(pipelinePlanRepo.findProjectIdById(12L)).thenReturn(7L);
        when(jobRepo.findProjectIdById(13L)).thenReturn(7L);
        when(pipelineRepo.findProjectIdById(14L)).thenReturn(7L);
        when(gitRepoRepo.findProjectIdById(REPO_ID)).thenReturn(7L);
        when(gitWebhookRepo.findProjectIdById(REPO_ID)).thenReturn(7L);
        when(stageRepo.findProjectIdById(ENTITY_ID)).thenReturn(7L);
        when(jobAttemptRepo.findProjectIdById(ENTITY_ID)).thenReturn(7L);

        assertEquals(7L, cache.resolveProjectId(ResourceType.PIPELINE_PLAN, 12L));
        assertEquals(7L, cache.resolveProjectId(ResourceType.JOB, 13L));
        assertEquals(7L, cache.resolveProjectId(ResourceType.PIPELINE, 14L));
        assertEquals(7L, cache.resolveProjectId(ResourceType.GIT_REPO, REPO_ID));
        assertEquals(7L, cache.resolveProjectId(ResourceType.GIT_WEBHOOK, REPO_ID));
        assertEquals(7L, cache.resolveProjectId(ResourceType.STAGE, ENTITY_ID));
        assertEquals(7L, cache.resolveProjectId(ResourceType.JOB_ATTEMPT, ENTITY_ID));
    }

    @Test
    void projectIdOfSpaceTypeIsUnsupported() {
        assertThatThrownBy(() -> cache.resolveProjectId(ResourceType.SPACE, 11L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SPACE");
    }

    @Test
    void projectIdOfSystemRunnerIsNull() {
        assertNull(cache.resolveProjectId(ResourceType.RUNNER, ScopedRunnerStub.ofSystem(1L)));
    }

    @Test
    void projectIdOfProjectRunnerIsCarriedByStub() {
        assertEquals(7L, cache.resolveProjectId(ResourceType.RUNNER, ScopedRunnerStub.ofProject(7L, 1L)));
    }

    @Test
    void projectIdOfGitRepoRunnerIsResolvedFromRepo() {
        when(gitRepoRepo.findProjectIdById(REPO_ID)).thenReturn(7L);

        assertEquals(7L, cache.resolveProjectId(ResourceType.RUNNER, ScopedRunnerStub.ofGitRepo(REPO_ID, 1L)));
    }
}
