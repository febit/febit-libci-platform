/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.guard.GuardMetrics;
import org.febit.libci.platform.workflow.model.ReconcileErrors;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import lombok.extern.slf4j.Slf4j;

import static org.febit.lang.protocol.IResponse.ok;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class ReconciliationService {

    private final PipelineStore pipelineStore;
    private final JobStore jobStore;
    private final StageStore stageStore;
    private final SyncService syncService;
    private final GuardMetrics metrics;

    public IResponse<Void> reconcile(PipelineStub stub) {
        var pipe = pipelineStore.find(stub);
        if (pipe == null) {
            return ReconcileErrors.RECONCILE_ETCD_STATE_NOT_FOUND.response(
                    "Pipeline state not found in /running/: {0}", stub
            );
        }

        var patched = false;
        patched |= syncService.patchPipeline(stub, pipe);

        var stages = stageStore.listIn(stub);
        patched |= syncService.patchStages(stub, stages);

        var jobs = jobStore.listIn(stub);
        patched |= syncService.patchJobs(stub, jobs);

        if (!patched) {
            log.debug("[Guard] Reconcile skipped: no drift pipeline={}", stub);
            metrics.reconcile().skip();
            return ok();
        }
        log.info("[Guard] Reconcile applied: drift repaired pipeline={}", stub);
        return ok();
    }
}
