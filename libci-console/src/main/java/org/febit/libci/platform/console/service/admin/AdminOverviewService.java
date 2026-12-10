/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service.admin;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.console.assembler.PipelineAssembler;
import org.febit.libci.platform.console.model.account.AccountFilter;
import org.febit.libci.platform.console.model.ci.CiVariableFilter;
import org.febit.libci.platform.console.model.git.GitInstanceFilter;
import org.febit.libci.platform.console.model.git.GitRepoFilter;
import org.febit.libci.platform.console.model.job.JobFilter;
import org.febit.libci.platform.console.model.overview.AdminOverviewCountsVO;
import org.febit.libci.platform.console.model.overview.AdminOverviewRunnerMaintenanceVO;
import org.febit.libci.platform.console.model.pipeline.HoldoutPipelineVO;
import org.febit.libci.platform.console.model.pipeline.PipelineFilter;
import org.febit.libci.platform.console.model.project.ProjectFilter;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceFilter;
import org.febit.libci.platform.console.model.runner.RunnerFilter;
import org.febit.libci.platform.console.repository.AccountRepo;
import org.febit.libci.platform.console.repository.CiVariableRepo;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.JobRepo;
import org.febit.libci.platform.console.repository.PipelineRepo;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.console.repository.ProjectSpaceRepo;
import org.febit.libci.platform.console.repository.RunnerRepo;
import org.febit.libci.platform.console.service.HoldoutPipelineService;

import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class AdminOverviewService {

    private static final int HOLDOUT_PREVIEW_LIMIT = 10;

    private final ProjectSpaceRepo projectSpaceRepo;
    private final ProjectRepo projectRepo;
    private final GitRepoRepo gitRepoRepo;
    private final PipelineRepo pipelineRepo;
    private final JobRepo jobRepo;
    private final AccountRepo accountRepo;
    private final GitInstanceRepo gitInstanceRepo;
    private final RunnerRepo runnerRepo;
    private final CiVariableRepo ciVariableRepo;
    private final HoldoutPipelineService holdoutPipelineService;
    private final PipelineAssembler pipelineAssembler;

    public AdminOverviewCountsVO counts() {
        var systemVarFilter = new CiVariableFilter();
        systemVarFilter.setScope(CiVariableScope.SYSTEM);

        return AdminOverviewCountsVO.builder()
                .projectSpaces(projectSpaceRepo.countBy(new ProjectSpaceFilter()))
                .projects(projectRepo.countBy(new ProjectFilter()))
                .gitRepos(gitRepoRepo.countBy(new GitRepoFilter()))
                .pipelines(pipelineRepo.countBy(new PipelineFilter()))
                .jobs(jobRepo.countBy(new JobFilter()))
                .accounts(accountRepo.countBy(new AccountFilter()))
                .gitInstances(gitInstanceRepo.countBy(new GitInstanceFilter()))
                .runners(runnerRepo.countBy(new RunnerFilter()))
                .systemCiVariables(ciVariableRepo.countBy(systemVarFilter))
                .holdoutPipelines(holdoutPipelineService.count())
                .build();
    }

    public AdminOverviewRunnerMaintenanceVO runnerMaintenance() {
        var counts = runnerRepo.countByMaintenance();
        return AdminOverviewRunnerMaintenanceVO.builder()
                .enabled(counts.enabled())
                .paused(counts.paused())
                .locked(counts.locked())
                .deregistered(counts.deregistered())
                .build();
    }

    public List<HoldoutPipelineVO> holdouts() {
        var page = pipelineAssembler.vo(holdoutPipelineService.page(null, HOLDOUT_PREVIEW_LIMIT));
        return page.rows();
    }
}
