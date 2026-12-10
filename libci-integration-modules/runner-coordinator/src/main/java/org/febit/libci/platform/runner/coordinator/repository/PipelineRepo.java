/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.runner.coordinator.repository.dao.PipelineDao;


@Repository
@lombok.RequiredArgsConstructor
public class PipelineRepo {

    private final PipelineDao dao;

    public PipelinePO require(PipelineStub stub) {
        var po = dao.findById(stub.pipelineId());
        Errors.NOT_FOUND.whenNull(po, "Pipelines not found: {0}", stub);
        assert po != null;
        return po;
    }
}
