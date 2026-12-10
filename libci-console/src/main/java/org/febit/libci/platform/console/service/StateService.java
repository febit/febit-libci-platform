/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.assembler.JobStateAssembler;
import org.febit.libci.platform.console.assembler.StageStateAssembler;
import org.febit.libci.platform.console.model.runner.RunnerStateVO;
import org.febit.libci.platform.console.repository.JobAttemptRepo;
import org.febit.libci.platform.console.repository.PipelineRepo;
import org.febit.libci.platform.console.repository.StageRepo;
import org.febit.libci.platform.workflow.client.WfRunnerApi;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;
import org.febit.libci.platform.workflow.contract.model.PipelineFullStateVO;
import org.febit.libci.platform.workflow.contract.model.StageStateVO;

import lombok.extern.slf4j.Slf4j;

import java.util.Comparator;
import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class StateService {

    private final WfRunnerApi runnerApi;

    private final PipelineRepo pipelineRepo;
    private final StageRepo stageRepo;
    private final JobAttemptRepo jobAttemptRepo;
    private final StageStateAssembler stageStateAssembler;
    private final JobStateAssembler jobStateAssembler;

    public RunnerStateVO runner(Long id) {
        var response = runnerApi.alive(id);
        if (response.isFailed() || response.getData() == null) {
            log.warn("[State] Runner alive check failed id={} response={}", id, response);
            throw Errors.SYSTEM.exception("Failed to check runner alive: {0}", response.getMessage());
        }
        var vo = new RunnerStateVO();
        vo.setOnline(response.getData());
        return vo;
    }

    public PipelineFullStateVO pipeline(Long pipelineId) {
        var pipeline = pipelineRepo.require(pipelineId);
        var stageVOs = stageStateAssembler.vo(stageRepo.listByPipelineId(pipelineId)).stream()
                .sorted(Comparator.comparingInt(StageStateVO::getIid))
                .toList();
        var jobVOs = jobStateAssembler.vo(jobAttemptRepo.listLatestByPipelineId(pipelineId)).stream()
                .sorted(Comparator.comparingInt(JobStateVO::getIid))
                .toList();
        var stageCount = pipeline.getStageCount();
        return PipelineFullStateVO.builder()
                .pipelineId(pipelineId)
                .status(pipeline.getStatus())
                .stageCount(nvl(stageCount, 0))
                .stageIid(currentStageIid(stageVOs, pipelineId))
                .initiatedAt(pipeline.getCreatedAt())
                .revision(pipeline.getStatusRevision())
                .startedAt(pipeline.getStartedAt())
                .completedAt(pipeline.getCompletedAt())
                .stages(stageVOs)
                .jobs(jobVOs)
                .build();
    }

    private static int currentStageIid(List<StageStateVO> stages, Long pipelineId) {
        if (stages.isEmpty()) {
            log.warn("[State] Pipeline has no stage rows pipeline={}", pipelineId);
            return 0;
        }
        return stages.stream()
                .filter(stage -> !stage.getStatus().isTerminal())
                .findFirst()
                .orElse(stages.get(stages.size() - 1))
                .getIid();
    }
}
