/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.util.Millis;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.repository.dao.StageDao;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Repository
@lombok.RequiredArgsConstructor
public class StageRepo {

    private final StageDao dao;

    public List<StagePO> listByPipeline(PipelineStub pipe) {
        return dao.listBy(pipe);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean patch(StageStub stub, StageState state, long revision) {
        return dao.patch(stub, state, revision);
    }

    public void cancelOrphan(PipelineStub pipe, Instant completedAt) {
        dao.cancelUnfinished(pipe, completedAt);
        dao.skipNotStarted(pipe, completedAt);
    }

    public void failOrphan(PipelineStub pipe, Instant completedAt) {
        dao.failUnfinished(pipe, completedAt);
        dao.skipNotStarted(pipe, completedAt);
    }

    @Transactional(rollbackFor = Exception.class)
    public List<StagePO> create(PipelinePO pipe, PipelinePlanPO plan) {
        var stages = plan.getStages();
        var pos = new ArrayList<StagePO>(stages.size());
        var now = Millis.now();
        for (var stage : stages) {
            var po = new StagePO();

            po.setId(Uuid7.next(now));
            po.setCreatedAt(now);

            po.setProjectId(plan.getProjectId());
            po.setPipelineId(pipe.getId());
            po.setStatus(StageStatus.WAITING);
            po.setStageIid(stage.iid());
            po.setName(stage.name());
            po.setStatusRevision(0L);
            pos.add(po);
        }
        dao.insert(pos);
        return pos;
    }

}
