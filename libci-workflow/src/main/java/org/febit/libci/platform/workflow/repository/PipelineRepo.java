/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.febit.boot.util.Errors;
import org.jooq.exception.DataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.boot.util.SqlStates;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.repository.dao.PipelineDao;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@Slf4j
@Repository
@lombok.RequiredArgsConstructor
public class PipelineRepo {

    private static final int MAX_INSERT_IID_RETRY = 3;

    private final Actor actor;
    private final PipelineDao dao;

    public PipelinePO require(PipelineStub stub) {
        var po = dao.findById(stub.pipelineId());
        Errors.NOT_FOUND.whenNull(po, "Pipelines not found: {0}", stub);
        assert po != null;
        return po;
    }

    @Nullable
    public PipelinePO find(PipelineStub stub) {
        return dao.findById(stub.pipelineId());
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean patch(PipelineStub stub, PipelineState state, long revision) {
        return dao.patch(stub, state, revision);
    }

    public int cancelOrphan(PipelineStub stub, Instant completedAt) {
        return dao.cancelOrphan(stub, completedAt);
    }

    public int failOrphan(PipelineStub stub, String failureReason, Instant completedAt) {
        return dao.failOrphan(stub, failureReason, completedAt);
    }

    @Transactional(rollbackFor = Exception.class)
    public PipelinePO create(PipelinePlanPO plan) {
        var po = new PipelinePO();
        po.setPlanId(plan.getId());
        po.setProjectId(plan.getProjectId());
        po.setGitRepoId(plan.getGitRepoId());
        po.setStageCount(plan.getStageCount());
        po.setStatus(PipelineStatus.CREATED);
        po.setStatusRevision(0L);
        po.setTriggeredBy(triggeredBy());
        po.setCreatedAt(Instant.now());

        insertWithIidRetry(po);
        return po;
    }

    private String triggeredBy() {
        var current = actor.unwrap();
        return current == null ? "" : current.identifier();
    }

    private void insertWithIidRetry(PipelinePO po) {
        for (int i = 0; ; i++) {
            try {
                var iid = dao.nextIid(po.getProjectId());
                po.setIid(iid);
                dao.insert(po);
                return;
            } catch (DataAccessException e) {
                if (!SqlStates.isUniqueViolation(e)) {
                    throw e;
                }
                if (i == MAX_INSERT_IID_RETRY - 1) {
                    throw e;
                }
                log.warn(
                        "[Repo] pipeline_exec insert failed, retrying {}/{} pipelineIid={}",
                        i + 1, MAX_INSERT_IID_RETRY, po.getIid(), e
                );
            }
        }
    }

}
