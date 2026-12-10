/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.domain.activity.data.PipelineCanceledData;
import org.febit.libci.platform.common.domain.activity.data.PipelineFailedData;
import org.febit.libci.platform.common.domain.activity.data.PipelineSucceededData;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.repository.PipelinePlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class PipelineTerminalActivity {

    private final PipelineRepo pipelineRepo;
    private final PipelinePlanRepo pipelinePlanRepo;

    private final Activities activities;

    public void publish(PipelineStub stub, PipelineStatus status, @Nullable Instant completedAt) {
        var po = pipelineRepo.find(stub);
        if (po == null) {
            log.warn("[Activity] Skip pipeline terminal activity: pipeline not found pipelineId={}",
                    stub.pipelineId());
            return;
        }
        publish(po, status, completedAt);
    }

    public void publish(PipelinePO po, PipelineStatus status, @Nullable Instant completedAt) {
        var plan = pipelinePlanRepo.find(po.getPlanId());
        var name = plan != null ? plan.getName() : null;
        var branch = plan != null ? plan.getRef() : null;
        var iid = po.getIid();
        var projectId = po.getProjectId();
        var endAt = nvl(completedAt, Instant::now);
        var du = Duration.between(po.getCreatedAt(), endAt).toMillis();
        var object = ObjectRef.of(po.getId(), "#" + iid);
        switch (status) {
            case SUCCESS -> {
                log.info("[Activity] Pipeline succeeded pipelineIid={} projectId={} du={}", iid, projectId, du);
                activities.publish(PipelineSucceededData.builder()
                        .pipelineName(name)
                        .pipelineIid(iid)
                        .branch(branch)
                        .du(du)
                        .toEvent(projectId, object)
                );
            }
            case FAILED -> {
                log.info("[Activity] Pipeline failed pipelineIid={} projectId={} reason={} du={}",
                        iid, projectId, po.getFailureReason(), du);
                activities.publish(PipelineFailedData.builder()
                        .pipelineName(name)
                        .pipelineIid(iid)
                        .branch(branch)
                        .reason(po.getFailureReason())
                        .du(du)
                        .toEvent(projectId, object)
                );
            }
            case CANCELED -> {
                log.info("[Activity] Pipeline canceled pipelineIid={} projectId={} du={}", iid, projectId, du);
                activities.publish(PipelineCanceledData.builder()
                        .pipelineName(name)
                        .pipelineIid(iid)
                        .branch(branch)
                        .toEvent(projectId, object)
                );
            }
            case CREATED, RUNNING, RETRY_RESETTING, CANCELING -> {
            }
        }
    }
}
