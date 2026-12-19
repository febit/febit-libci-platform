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
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.store.HoldoutStore;

import lombok.extern.slf4j.Slf4j;

import static org.febit.lang.protocol.IResponse.ok;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class HoldoutSyncService {

    private final PipelineRepo pipelineRepo;
    private final HoldoutStore holdoutStore;
    private final SyncService syncService;
    private final GuardMetrics metrics;

    public IResponse<Void> sync(PipelineStub stub) {
        var db = pipelineRepo.find(stub);
        if (db == null) {
            log.warn("[Cleanup] Failed to sync holdout: db missing pipeline={}", stub);
            metrics.holdouts().apiSyncFail();
            return ReconcileErrors.RECONCILE_DB_STATE_NOT_FOUND.response(
                    "Pipeline not found"
            );
        }
        var state = holdoutStore.find(stub);
        if (state == null) {
            log.warn("[Cleanup] Failed to sync holdout: holdout state missing pipeline={}", stub);
            metrics.holdouts().apiSyncFail();
            return ReconcileErrors.RECONCILE_HOLDOUT_STATE_NOT_FOUND.response(
                    "Pipeline holdout state not found"
            );
        }
        var patched = false;
        try {
            patched |= syncService.patchPipeline(stub, state);
            patched |= syncService.patchStages(stub, holdoutStore.stages(stub));
            patched |= syncService.patchJobs(stub, holdoutStore.jobs(stub));
        } catch (RuntimeException e) {
            metrics.holdouts().apiSyncFail();
            throw e;
        }

        long deleted;
        try {
            deleted = holdoutStore.delete(stub);
        } catch (RuntimeException e) {
            metrics.holdouts().apiSyncFail();
            throw e;
        }
        if (!patched) {
            metrics.holdouts().skip();
        }
        log.info("[Cleanup] Holdout synced pipeline={} deletedKeys={}", stub, deleted);
        metrics.holdouts().apiSyncOk();
        return ok();
    }
}
