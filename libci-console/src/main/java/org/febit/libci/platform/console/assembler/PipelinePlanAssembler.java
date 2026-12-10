/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.aware.PipelinePlanAware;
import org.febit.libci.platform.console.model.lite.PipelinePlanLiteVO;
import org.febit.libci.platform.console.model.plan.PipelinePlanBriefVO;
import org.febit.libci.platform.console.model.plan.PipelinePlanVO;
import org.febit.libci.platform.console.repository.dao.PipelinePlanDao;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

@Service
public class PipelinePlanAssembler {

    private final GitRepoAssembler gitRepoAssembler;
    private final LiteAssembler<PipelinePlanAware, Long, PipelinePlanPO, PipelinePlanLiteVO> delegate;

    public PipelinePlanAssembler(PipelinePlanDao pipelinePlanDao, GitRepoAssembler gitRepoAssembler) {
        this.gitRepoAssembler = gitRepoAssembler;
        this.delegate = LiteAssembler.<PipelinePlanAware, Long, PipelinePlanPO, PipelinePlanLiteVO>builder()
                .idExtractor(PipelinePlanAware::getPipelinePlanId)
                .liteSetter(PipelinePlanAware::setPipelinePlan)
                .lister(pipelinePlanDao::listByIds)
                .toLite(PipelinePlanLiteVO::of)
                .keyOf(PipelinePlanPO::getId)
                .build();
    }

    public void fill(@Nullable PipelinePlanAware aware) {
        delegate.fill(aware);
    }

    public void fillAll(@Nullable Collection<? extends PipelinePlanAware> collection) {
        delegate.fillAll(collection);
    }

    public PipelinePlanVO vo(PipelinePlanPO po) {
        return PipelinePlanVO.of(po);
    }

    public List<PipelinePlanVO> vo(List<PipelinePlanPO> pos) {
        return Lists.collect(pos, PipelinePlanVO::of);
    }

    public Page<PipelinePlanVO> vo(Page<PipelinePlanPO> page) {
        return page.map(PipelinePlanVO::of);
    }

    public Page<PipelinePlanBriefVO> briefVO(Page<PipelinePlanPO> page) {
        var result = page.map(PipelinePlanBriefVO::of);
        gitRepoAssembler.fillAll(result.getRows());
        return result;
    }

    public PipelinePlanLiteVO liteVO(PipelinePlanPO po) {
        return PipelinePlanLiteVO.of(po);
    }

    public List<PipelinePlanLiteVO> liteVO(List<PipelinePlanPO> pos) {
        return Lists.collect(pos, PipelinePlanLiteVO::of);
    }

    public Page<PipelinePlanLiteVO> liteVO(Page<PipelinePlanPO> page) {
        return page.map(PipelinePlanLiteVO::of);
    }
}
