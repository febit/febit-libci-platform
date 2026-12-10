/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.common.jooq.annotation.GreaterThan;
import org.febit.common.jooq.annotation.Keyword;
import org.febit.common.jooq.annotation.LessThan;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.PostMapping;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.console.assembler.GitRepoAssembler;
import org.febit.libci.platform.console.assembler.GitWebhookAssembler;
import org.febit.libci.platform.console.assembler.JobArtifactAssembler;
import org.febit.libci.platform.console.assembler.JobAssembler;
import org.febit.libci.platform.console.assembler.JobAttemptAssembler;
import org.febit.libci.platform.console.assembler.JobPlanAssembler;
import org.febit.libci.platform.console.assembler.PipelineAssembler;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.account.AccountAdminFilter;
import org.febit.libci.platform.console.model.account.AccountFilter;
import org.febit.libci.platform.console.model.ci.CiVarNamespaceFilter;
import org.febit.libci.platform.console.model.ci.CiVariableFilter;
import org.febit.libci.platform.console.model.git.GitInstanceAdminFilter;
import org.febit.libci.platform.console.model.git.GitInstanceFilter;
import org.febit.libci.platform.console.model.git.GitRepoAdminFilter;
import org.febit.libci.platform.console.model.git.GitRepoAdminVO;
import org.febit.libci.platform.console.model.git.GitRepoFilter;
import org.febit.libci.platform.console.model.git.GitWebhookAdminFilter;
import org.febit.libci.platform.console.model.git.GitWebhookAdminVO;
import org.febit.libci.platform.console.model.git.GitWebhookFilter;
import org.febit.libci.platform.console.model.job.JobAdminFilter;
import org.febit.libci.platform.console.model.job.JobAdminVO;
import org.febit.libci.platform.console.model.job.JobPlanVO;
import org.febit.libci.platform.console.model.job.JobVarVO;
import org.febit.libci.platform.console.model.lite.JobAttemptLiteVO;
import org.febit.libci.platform.console.model.pipeline.PipelineAdminFilter;
import org.febit.libci.platform.console.model.pipeline.PipelineAdminVO;
import org.febit.libci.platform.console.model.project.ProjectAdminFilter;
import org.febit.libci.platform.console.model.project.ProjectFilter;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceAdminFilter;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceFilter;
import org.febit.libci.platform.console.realtime.trace.JobTraceService;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.GitWebhookRepo;
import org.febit.libci.platform.console.repository.JobArtifactRepo;
import org.febit.libci.platform.console.repository.JobAttemptRepo;
import org.febit.libci.platform.console.repository.JobPlanRepo;
import org.febit.libci.platform.console.repository.JobRepo;
import org.febit.libci.platform.console.repository.PipelineRepo;
import org.febit.libci.platform.console.service.JobManualService;
import org.febit.libci.platform.console.service.PipelineCommandService;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.table.TGitRepo;
import org.febit.libci.platform.jmodel.table.TGitWebhook;
import org.febit.libci.platform.jmodel.table.TJob;
import org.febit.libci.platform.jmodel.table.TPipeline;

import io.swagger.v3.oas.annotations.Hidden;

import java.lang.reflect.Modifier;
import java.util.List;

import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class AdminCatalogApiTest {

    @Test
    void searchEndpointsCarryAdminAndMaintenancePermissions() throws Exception {
        assertAdminSearch(GitRepoAdminApi.class, GitRepoAdminFilter.class);
        assertAdminSearch(WebhookAdminApi.class, GitWebhookAdminFilter.class);
        assertAdminKeysetSearch(PipelineAdminApi.class, PipelineAdminFilter.class);
        assertAdminKeysetSearch(JobAdminApi.class, JobAdminFilter.class);
    }

    @Test
    void repoKeywordOnlyMatchesName() throws Exception {
        var keyword = GitRepoAdminFilter.class.getDeclaredField("q").getAnnotation(Keyword.class);
        assertNotNull(keyword);
        assertArrayEquals(new String[]{TGitRepo.Columns.NAME}, keyword.value());
    }

    @Test
    void timeRangesUseFilterAnnotations() throws Exception {
        assertTimeRange(GitRepoAdminFilter.class, TGitRepo.Columns.CREATED_AT);
        assertTimeRange(GitWebhookAdminFilter.class, TGitWebhook.Columns.CREATED_AT);
        assertTimeRange(PipelineAdminFilter.class, TPipeline.Columns.CREATED_AT);
        assertTimeRange(JobAdminFilter.class, TJob.Columns.CREATED_AT);
    }

    @Test
    void deletedSearchIsAdminOnly() throws Exception {
        for (var filter : List.of(
                GitRepoAdminFilter.class,
                GitWebhookAdminFilter.class,
                GitInstanceAdminFilter.class,
                ProjectAdminFilter.class,
                ProjectSpaceAdminFilter.class,
                AccountAdminFilter.class
        )) {
            assertDeletedVisibility(filter, true);
        }
        for (var filter : List.of(
                GitRepoFilter.class,
                GitWebhookFilter.class,
                GitInstanceFilter.class,
                ProjectFilter.class,
                ProjectSpaceFilter.class,
                CiVarNamespaceFilter.class,
                CiVariableFilter.class,
                AccountFilter.class
        )) {
            assertDeletedVisibility(filter, false);
        }
    }

    private static void assertDeletedVisibility(Class<?> filterClass, boolean adminOnly) throws Exception {
        var field = filterClass.getDeclaredField("isDeleted");
        if (adminOnly) {
            assertFalse(Modifier.isFinal(field.getModifiers()));
            assertNull(field.getAnnotation(Hidden.class));
        } else {
            assertTrue(Modifier.isFinal(field.getModifiers()));
            assertNotNull(field.getAnnotation(Hidden.class));
        }
    }

    @Test
    void gitReposSearchDelegates() {
        var repo = mock(GitRepoRepo.class);
        var assembler = mock(GitRepoAssembler.class);
        var api = new GitRepoAdminApi(repo, assembler);
        var page = Pagination.of(1, 20);
        var filter = new GitRepoAdminFilter();
        Page<GitRepoPO> pos = mock(Page.class);
        Page<GitRepoAdminVO> vos = mock(Page.class);
        when(repo.search(page, filter)).thenReturn(pos);
        when(assembler.adminVO(pos)).thenReturn(vos);
        assertThat(api.search(page, filter))
                .isOkWithStatus(200)
                .extractingData()
                .isSameAs(vos);
        verify(assembler).adminVO(pos);
    }

    @Test
    void webhooksSearchDelegates() {
        var repo = mock(GitWebhookRepo.class);
        var assembler = mock(GitWebhookAssembler.class);
        var api = new WebhookAdminApi(repo, assembler);
        var page = Pagination.of(1, 20);
        var filter = new GitWebhookAdminFilter();
        Page<GitWebhookPO> pos = mock(Page.class);
        Page<GitWebhookAdminVO> vos = mock(Page.class);
        when(repo.search(page, filter)).thenReturn(pos);
        when(assembler.adminVO(pos)).thenReturn(vos);
        assertThat(api.search(page, filter))
                .isOkWithStatus(200)
                .extractingData()
                .isSameAs(vos);
        verify(assembler).adminVO(pos);
    }

    @Test
    void pipelinesSearchDelegates() {
        var repo = mock(PipelineRepo.class);
        var assembler = mock(PipelineAssembler.class);
        var api = new PipelineAdminApi(repo, assembler, mock(PipelineCommandService.class));
        var size = 50;
        var filter = new PipelineAdminFilter();
        KeysetPage<PipelinePO, Long> pos = mock(KeysetPage.class);
        KeysetPage<PipelineAdminVO, Long> vos = mock(KeysetPage.class);
        when(repo.search(size, filter)).thenReturn(pos);
        when(assembler.adminVO(pos)).thenReturn(vos);
        assertThat(api.search(size, filter))
                .isOkWithStatus(200)
                .extractingData()
                .isSameAs(vos);
        verify(assembler).adminVO(pos);
    }

    @Test
    void jobsSearchDelegates() {
        var repo = mock(JobRepo.class);
        var assembler = mock(JobAssembler.class);
        var api = new JobAdminApi(
                repo,
                assembler,
                mock(JobManualService.class),
                mock(JobTraceService.class),
                mock(JobArtifactRepo.class),
                mock(JobArtifactAssembler.class),
                mock(JobPlanRepo.class),
                mock(JobPlanAssembler.class),
                mock(JobAttemptRepo.class),
                mock(JobAttemptAssembler.class)
        );
        var size = 50;
        var filter = new JobAdminFilter();
        KeysetPage<JobPO, Long> pos = mock(KeysetPage.class);
        KeysetPage<JobAdminVO, Long> vos = mock(KeysetPage.class);
        when(repo.search(size, filter)).thenReturn(pos);
        when(assembler.adminVO(pos)).thenReturn(vos);
        assertThat(api.search(size, filter))
                .isOkWithStatus(200)
                .extractingData()
                .isSameAs(vos);
        verify(assembler).adminVO(pos);
    }

    @Test
    void jobsPlanDelegates() {
        var planRepo = mock(JobPlanRepo.class);
        var planAssembler = mock(JobPlanAssembler.class);
        var api = new JobAdminApi(
                mock(JobRepo.class),
                mock(JobAssembler.class),
                mock(JobManualService.class),
                mock(JobTraceService.class),
                mock(JobArtifactRepo.class),
                mock(JobArtifactAssembler.class),
                planRepo,
                planAssembler,
                mock(JobAttemptRepo.class),
                mock(JobAttemptAssembler.class)
        );
        var jobId = 42L;
        var po = mock(JobPlanPO.class);
        var vo = mock(JobPlanVO.class);
        when(planRepo.requireByJobId(jobId)).thenReturn(po);
        when(planAssembler.vo(po)).thenReturn(vo);

        assertThat(api.plan(jobId))
                .isOkWithStatus(200)
                .extractingData()
                .isSameAs(vo);
        verify(planAssembler).vo(po);
    }

    @Test
    void jobsVarsDelegates() {
        var planRepo = mock(JobPlanRepo.class);
        var planAssembler = mock(JobPlanAssembler.class);
        var api = new JobAdminApi(
                mock(JobRepo.class),
                mock(JobAssembler.class),
                mock(JobManualService.class),
                mock(JobTraceService.class),
                mock(JobArtifactRepo.class),
                mock(JobArtifactAssembler.class),
                planRepo,
                planAssembler,
                mock(JobAttemptRepo.class),
                mock(JobAttemptAssembler.class)
        );
        var jobId = 42L;
        List<JobVar> vars = List.of(JobVar.of("K", "v"));
        var vos = List.of(mock(JobVarVO.class));
        when(planRepo.listVarsByJobId(jobId)).thenReturn(vars);
        when(planAssembler.varsVO(vars)).thenReturn(vos);

        assertThat(api.vars(jobId))
                .isOkWithStatus(200)
                .extractingData()
                .isSameAs(vos);
        verify(planAssembler).varsVO(vars);
    }

    @Test
    void jobsAttemptsDelegates() {
        var attemptRepo = mock(JobAttemptRepo.class);
        var attemptAssembler = mock(JobAttemptAssembler.class);
        var api = new JobAdminApi(
                mock(JobRepo.class),
                mock(JobAssembler.class),
                mock(JobManualService.class),
                mock(JobTraceService.class),
                mock(JobArtifactRepo.class),
                mock(JobArtifactAssembler.class),
                mock(JobPlanRepo.class),
                mock(JobPlanAssembler.class),
                attemptRepo,
                attemptAssembler
        );
        var jobId = 42L;
        var pos = List.of(mock(JobAttemptPO.class));
        var vos = List.of(mock(JobAttemptLiteVO.class));
        when(attemptRepo.listByJobId(jobId)).thenReturn(pos);
        when(attemptAssembler.liteVO(pos)).thenReturn(vos);

        assertThat(api.listAttempts(jobId))
                .isOkWithStatus(200)
                .extractingData()
                .isSameAs(vos);
        verify(attemptAssembler).liteVO(pos);
    }

    private static void assertTimeRange(Class<?> filterClass, String column) throws Exception {
        var after = filterClass.getDeclaredField("createdAfter").getAnnotation(GreaterThan.class);
        var before = filterClass.getDeclaredField("createdBefore").getAnnotation(LessThan.class);
        assertNotNull(after);
        assertNotNull(before);
        assertEquals(column, after.value());
        assertEquals(column, before.value());
    }

    private static void assertAdminSearch(Class<?> apiClass, Class<?> filterClass) throws Exception {
        var method = apiClass.getDeclaredMethod("search", Pagination.class, filterClass);
        var mapping = method.getAnnotation(PostMapping.class);
        assertNotNull(mapping);
        assertArrayEquals(new String[]{"/search"}, mapping.value());
        assertNotNull(method.getAnnotation(Permissions.Admin.class));
        assertNotNull(method.getAnnotation(Permissions.Maintenance.class));
    }

    private static void assertAdminKeysetSearch(Class<?> apiClass, Class<?> filterClass) throws Exception {
        var method = apiClass.getDeclaredMethod("search", int.class, filterClass);
        var mapping = method.getAnnotation(PostMapping.class);
        assertNotNull(mapping);
        assertArrayEquals(new String[]{"/search"}, mapping.value());
        assertNotNull(method.getAnnotation(Permissions.Admin.class));
        assertNotNull(method.getAnnotation(Permissions.Maintenance.class));
    }
}
