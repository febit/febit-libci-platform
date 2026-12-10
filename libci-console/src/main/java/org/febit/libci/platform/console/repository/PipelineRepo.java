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

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.pipeline.PipelineAdminFilter;
import org.febit.libci.platform.console.model.pipeline.PipelineFilter;
import org.febit.libci.platform.console.repository.dao.PipelineDao;
import org.febit.libci.platform.jmodel.po.PipelinePO;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

@Repository
@lombok.RequiredArgsConstructor
public class PipelineRepo {

    private static final String NOT_FOUND = "Pipeline not found: {0}";

    private final PipelineDao dao;

    public PipelinePO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, NOT_FOUND, id);
        assert po != null;
        return po;
    }

    @Nullable
    public Long findProjectIdById(Long id) {
        return dao.findProjectIdById(id);
    }

    public PipelinePO require(PipelineStub stub) {
        var po = dao.findById(stub.pipelineId());
        Errors.NOT_FOUND.whenNull(po, NOT_FOUND, stub);
        assert po != null;
        return po;
    }

    @Nullable
    public PipelinePO find(PipelineStub stub) {
        return dao.findById(stub.pipelineId());
    }

    public Page<PipelinePO> search(Pagination page, PipelineFilter form) {
        return dao.page(page, form);
    }

    public KeysetPage<PipelinePO, Long> search(int size, PipelineAdminFilter form) {
        return KeysetPage.of(dao.keyset(size, form), size, PipelinePO::getId);
    }

    public long countBy(PipelineFilter form) {
        return dao.countBy(form);
    }

    public Map<PipelineStatus, Integer> statusCounts(Long projectId, @Nullable List<Long> gitRepoIds) {
        return dao.countByStatus(projectId, gitRepoIds);
    }
}
