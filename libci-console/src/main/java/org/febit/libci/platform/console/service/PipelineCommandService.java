/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.console.model.audit.data.PipelineAdvancedData;
import org.febit.libci.platform.console.model.audit.data.PipelineCancelOrphanedAuditData;
import org.febit.libci.platform.console.model.audit.data.PipelineCanceledAuditData;
import org.febit.libci.platform.console.model.audit.data.PipelineRerunAuditData;
import org.febit.libci.platform.console.realtime.RealtimePipelineStateNotifier;
import org.febit.libci.platform.console.repository.PipelinePlanRepo;
import org.febit.libci.platform.console.repository.PipelineRepo;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.workflow.client.WfPipelineApi;

@Service
@lombok.RequiredArgsConstructor
public class PipelineCommandService {

    private final WfPipelineApi workflowApi;
    private final RealtimePipelineStateNotifier pipelineStateNotifier;
    private final PipelineRepo pipelineRepo;
    private final PipelinePlanRepo pipelinePlanRepo;
    private final ArchivedGuard guard;
    private final Actor actor;
    private final Audits audits;

    public IResponse<Void> cancel(long id) {
        requireActive(id);
        return Actors.scope(actor.unwrap(), () -> workflowApi.cancel(id));
    }

    public IResponse<Void> cancelOrphan(long id) {
        requireActive(id);
        var response = Actors.scope(actor.unwrap(), () -> workflowApi.cancelOrphan(id));
        if (response.isSuccess()) {
            pipelineStateNotifier.notifyPersisted(id);
        }
        return response;
    }

    public IResponse<PipelineStub> rerun(long id) {
        requireActive(id);
        return Actors.scope(actor.unwrap(), () -> workflowApi.rerun(id));
    }

    public IResponse<Void> advance(long id) {
        requireActive(id);
        var result = Actors.scope(actor.unwrap(), () -> workflowApi.advance(id));
        if (result.isSuccess()) {
            audits.publish(PipelineAdvancedData.builder()
                    .pipelineId(id)
                    .toEvent(ObjectRef.of(id, null))
            );
        }
        return result;
    }

    public IResponse<Void> adminCancel(long id) {
        var result = cancel(id);
        if (result.isSuccess()) {
            audits.publish(PipelineCanceledAuditData.builder()
                    .pipelineId(id)
                    .toEvent(ObjectRef.of(id, null))
            );
        }
        return result;
    }

    public IResponse<Void> adminCancelOrphan(long id) {
        var result = cancelOrphan(id);
        if (result.isSuccess()) {
            audits.publish(PipelineCancelOrphanedAuditData.builder()
                    .pipelineId(id)
                    .toEvent(ObjectRef.of(id, null))
            );
        }
        return result;
    }

    public IResponse<PipelineStub> adminRerun(long id) {
        var result = rerun(id);
        if (result.isSuccess()) {
            audits.publish(PipelineRerunAuditData.builder()
                    .pipelineId(id)
                    .toEvent(ObjectRef.of(id, null))
            );
        }
        return result;
    }

    private void requireActive(long pipelineId) {
        guard.requireProjectActive(pipelineRepo.findProjectIdById(pipelineId));
        guard.requireRepoActive(pipelinePlanRepo.requireByPipelineId(pipelineId).getGitRepoId());
    }
}
