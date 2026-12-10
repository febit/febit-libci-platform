/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.aware.PipelineAware;
import org.febit.libci.platform.console.model.aware.TriggeredByAware;
import org.febit.libci.platform.console.model.lite.PipelineLiteVO;
import org.febit.libci.platform.console.model.lite.PipelinePlanLiteVO;
import org.febit.libci.platform.console.model.pipeline.HoldoutPipelineVO;
import org.febit.libci.platform.console.model.pipeline.PipelineAdminVO;
import org.febit.libci.platform.console.model.pipeline.PipelineStatsVO;
import org.febit.libci.platform.console.model.pipeline.PipelineVO;
import org.febit.libci.platform.console.repository.dao.PipelineDao;
import org.febit.libci.platform.console.repository.dao.StageDao;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.workflow.contract.model.PipelineStateVO;
import org.febit.libci.platform.workflow.contract.model.StageStateVO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class PipelineAssembler {

    private final PipelinePlanAssembler pipelinePlanAssembler;
    private final GitRepoAssembler gitRepoAssembler;
    private final ProjectAssembler projectAssembler;
    private final GitCommitAssembler gitCommitAssembler;
    private final StageDao stageDao;
    private final SubjectNames subjectNames;
    private final LiteAssembler<PipelineAware, Long, PipelinePO, PipelineLiteVO> delegate;

    public PipelineAssembler(
            PipelineDao pipelineDao,
            PipelinePlanAssembler pipelinePlanAssembler,
            GitRepoAssembler gitRepoAssembler,
            ProjectAssembler projectAssembler,
            GitCommitAssembler gitCommitAssembler,
            StageDao stageDao,
            SubjectNames subjectNames
    ) {
        this.pipelinePlanAssembler = pipelinePlanAssembler;
        this.gitRepoAssembler = gitRepoAssembler;
        this.projectAssembler = projectAssembler;
        this.gitCommitAssembler = gitCommitAssembler;
        this.stageDao = stageDao;
        this.subjectNames = subjectNames;
        this.delegate = LiteAssembler.<PipelineAware, Long, PipelinePO, PipelineLiteVO>builder()
                .idExtractor(PipelineAware::getPipelineId)
                .liteSetter(PipelineAware::setPipeline)
                .lister(pipelineDao::listByIds)
                .toLite(PipelineLiteVO::of)
                .keyOf(PipelinePO::getId)
                .postProcess(this::fillAssembled)
                .build();
    }

    private void fillAssembled(Collection<PipelineLiteVO> lites) {
        pipelinePlanAssembler.fillAll(lites);
        gitRepoAssembler.fillAll(lites);
    }

    public void fill(@Nullable PipelineAware aware) {
        delegate.fill(aware);
    }

    public void fillAll(@Nullable Collection<? extends PipelineAware> collection) {
        delegate.fillAll(collection);
    }

    public PipelineVO vo(PipelinePO po) {
        var vo = PipelineVO.of(po);
        pipelinePlanAssembler.fill(vo);
        gitRepoAssembler.fill(vo);
        fillFull(List.of(vo));
        return vo;
    }

    public List<PipelineVO> vo(List<PipelinePO> pos) {
        var vos = Lists.collect(pos, PipelineVO::of);
        pipelinePlanAssembler.fillAll(vos);
        gitRepoAssembler.fillAll(vos);
        fillFull(vos);
        return vos;
    }

    public Page<PipelineVO> vo(Page<PipelinePO> page) {
        var result = page.map(PipelineVO::of);
        pipelinePlanAssembler.fillAll(result.getRows());
        gitRepoAssembler.fillAll(result.getRows());
        fillFull(result.getRows());
        return result;
    }

    public PipelineAdminVO adminVO(PipelinePO po) {
        var vo = PipelineAdminVO.of(po);
        pipelinePlanAssembler.fill(vo);
        gitRepoAssembler.fill(vo);
        projectAssembler.fill(vo);
        if (vo.getPlan() != null) {
            fillPlanCommits(List.of(vo.getPlan()));
        }
        fillTriggeredByName(List.of(vo));
        return vo;
    }

    public List<PipelineAdminVO> adminVO(List<PipelinePO> pos) {
        var vos = Lists.collect(pos, PipelineAdminVO::of);
        pipelinePlanAssembler.fillAll(vos);
        gitRepoAssembler.fillAll(vos);
        projectAssembler.fillAll(vos);
        fillPlanCommits(vos.stream().map(PipelineAdminVO::getPlan).filter(Objects::nonNull).toList());
        fillTriggeredByName(vos);
        return vos;
    }

    public KeysetPage<PipelineAdminVO, Long> adminVO(KeysetPage<PipelinePO, Long> page) {
        return new KeysetPage<>(adminVO(page.rows()), page.nextAfter());
    }

    public KeysetPage<HoldoutPipelineVO, String> vo(KeysetPage<PipelineStateVO, String> page) {
        var rows = page.rows().stream()
                .map(HoldoutPipelineVO::of)
                .toList();
        fillAll(rows);
        return new KeysetPage<>(rows, page.nextAfter());
    }

    private void fillFull(List<PipelineVO> vos) {
        fillStageStates(vos);
        fillTriggeredByName(vos);
        fillPlanCommits(vos.stream().map(PipelineVO::getPlan).filter(Objects::nonNull).toList());
    }

    private void fillPlanCommits(List<PipelinePlanLiteVO> plans) {
        gitCommitAssembler.fillAll(plans);
    }

    private void fillStageStates(List<PipelineVO> vos) {
        var pipelineIds = vos.stream()
                .map(PipelineVO::getId)
                .toList();
        var allStages = stageDao.listByPipelineIds(pipelineIds);
        if (allStages.isEmpty()) {
            return;
        }
        var byPipeline = Maps.grouping(allStages, StagePO::getPipelineId);
        for (var vo : vos) {
            var stages = byPipeline.get(vo.getId());
            if (stages != null) {
                vo.setStageStates(stages.stream()
                        .map(StageStateVO::of)
                        .sorted(Comparator.comparingInt(StageStateVO::getIid))
                        .toList()
                );
            }
        }
    }

    private void fillTriggeredByName(List<? extends TriggeredByAware> vos) {
        var identities = vos.stream()
                .map(TriggeredByAware::getTriggeredBy)
                .filter(Objects::nonNull)
                .toList();
        if (identities.isEmpty()) {
            return;
        }
        var names = subjectNames.displayNames(identities);
        for (var vo : vos) {
            vo.setTriggeredByName(names.get(vo.getTriggeredBy()));
        }
    }

    public PipelineLiteVO liteVO(PipelinePO po) {
        var vo = PipelineLiteVO.of(po);
        pipelinePlanAssembler.fill(vo);
        gitRepoAssembler.fill(vo);
        return vo;
    }

    public List<PipelineLiteVO> liteVO(List<PipelinePO> pos) {
        var vos = Lists.collect(pos, PipelineLiteVO::of);
        pipelinePlanAssembler.fillAll(vos);
        gitRepoAssembler.fillAll(vos);
        return vos;
    }

    public Page<PipelineLiteVO> liteVO(Page<PipelinePO> page) {
        var result = page.map(PipelineLiteVO::of);
        pipelinePlanAssembler.fillAll(result.getRows());
        gitRepoAssembler.fillAll(result.getRows());
        return result;
    }

    public PipelineStatsVO statsVO(Map<PipelineStatus, Integer> counts) {
        return PipelineStatsVO.of(counts);
    }
}
