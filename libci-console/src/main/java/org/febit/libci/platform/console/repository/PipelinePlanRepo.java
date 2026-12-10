/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.console.model.plan.PipelinePlanFilter;
import org.febit.libci.platform.console.repository.dao.PipelinePlanDao;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;

import org.jspecify.annotations.Nullable;

@Repository
@lombok.RequiredArgsConstructor
public class PipelinePlanRepo {

    private final PipelinePlanDao dao;

    public PipelinePlanPO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Pipeline-plan not found: {0}", id);
        assert po != null;
        return po;
    }

    @Nullable
    public PipelinePlanPO find(Long id) {
        return dao.findById(id);
    }

    @Nullable
    public Long findProjectIdById(Long id) {
        return dao.findProjectIdById(id);
    }

    @Nullable
    public PipelinePlanPO findByEventId(Long gitRepoId, String eventId) {
        return dao.findByEventId(gitRepoId, eventId);
    }

    public Page<PipelinePlanPO> search(Pagination page, PipelinePlanFilter form) {
        return dao.page(page, form);
    }

    public PipelinePlanPO requireByPipelineId(Long pipelineId) {
        var po = dao.findByPipelineId(pipelineId);
        Errors.NOT_FOUND.whenNull(po, "Pipeline not found: {0}", pipelineId);
        assert po != null;
        return po;
    }
}
