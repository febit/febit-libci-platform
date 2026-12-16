/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.component.GuardMetrics;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateUnreadableException;
import org.febit.libci.platform.workflow.contract.state.CleanupState;
import org.febit.libci.platform.workflow.lifecycle.JobsEvaluation;
import org.febit.libci.platform.workflow.model.state.CleanupStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.store.CleanupStore;
import org.febit.libci.platform.workflow.store.JobStore;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class PipelineCleanupService {

    private final ReconciliationService reconciliationService;
    private final CleanupEtcdSupport cleanupEtcdSupport;
    private final CleanupStore cleanupStore;
    private final JobStore jobStore;
    private final GuardMetrics metrics;

    public void cleanup(PipelineStub stub, PipelineStateRecord pipe) {
        var cleanup = cleanupStore.find(stub);
        if (cleanup == null) {
            cleanup = new CleanupStateRecord(stub, CleanupState.init(), 0L);
        }

        if (cleanup.value().isInHoldoutFallback()) {
            log.debug("[Cleanup] Pipeline already in holdout fallback, skip pipeline={}", stub);
            return;
        }

        var reconcileResult = reconciliationService.reconcile(stub);
        if (reconcileResult.isFailed()) {
            recordReconcileFailure(stub, cleanup, reconcileResult.getMessage());
            return;
        }
        if (!allCleanupConditionsMet(stub)) {
            log.debug("[Cleanup] Cleanup condition not met, will retry next cycle pipeline={}", stub);
            return;
        }
        if (cleanupEtcdSupport.casBatchDelete(stub, pipe.revision())) {
            metrics.cleanup().success();
        } else {
            recordDeleteFailure(stub, cleanup);
        }
    }

    boolean allCleanupConditionsMet(PipelineStub stub) {
        var evaluation = JobsEvaluation.evaluate(jobStore.listIn(stub));
        if (!evaluation.allTerminal()) {
            log.info("[Cleanup] Non-terminal jobs exist: pipeline={}, count={}", stub, evaluation.nonTerminalCount());
            return false;
        }
        return true;
    }

    private void recordReconcileFailure(PipelineStub stub, CleanupStateRecord current, String error) {
        metrics.reconcile().fail();
        var next = current.value().withReconcileFailure(error);
        if (!casState(stub, next, current.revision(), "reconcile failure")) {
            return;
        }
        if (next.isReconcileThresholdMet()) {
            log.warn("[Cleanup] Reconcile threshold met, triggering fallback pipeline={}", stub);
            triggerHoldoutFallback(stub);
        }
    }

    private void recordDeleteFailure(PipelineStub stub, CleanupStateRecord current) {
        metrics.cleanup().deleteFail();
        var next = current.value().withDeleteFailure("CAS batch delete failed");
        if (!casState(stub, next, current.revision(), "delete failure")) {
            return;
        }
        if (next.isDeleteThresholdMet()) {
            log.warn("[Cleanup] Delete threshold met, triggering fallback pipeline={}", stub);
            triggerHoldoutFallback(stub);
        }
    }

    private boolean casState(PipelineStub stub, CleanupState next, long revision, String action) {
        if (cleanupStore.cas(stub, next, revision).isPresent()) {
            return true;
        }
        log.warn("[Cleanup] State changed concurrently, dropping {} update pipeline={}", action, stub);
        return false;
    }

    private void triggerHoldoutFallback(PipelineStub stub) {
        var cleanup = cleanupStore.find(stub);
        if (cleanup == null) {
            log.warn("[Cleanup] CleanupState disappeared, aborting fallback pipeline={}", stub);
            return;
        }
        if (cleanup.value().isInHoldoutFallback()) {
            return;
        }
        long rev;
        try {
            var found = cleanupEtcdSupport.revisionOf(stub);
            if (found.isEmpty()) {
                log.debug("[Cleanup] Fallback skipped: pipeline already deleted from etcd pipeline={}", stub);
                return;
            }
            rev = found.getAsLong();
        } catch (RuntimeStateUnreadableException e) {
            log.error("[Cleanup] Fallback deferred: pipelines revision unreadable pipeline={}", stub, e);
            return;
        }
        // The copy must precede the fallback marker.
        if (cleanupEtcdSupport.copyToHoldout(stub, rev)) {
            if (casState(stub, cleanup.value().markHoldoutFallback(), cleanup.revision(), "holdout fallback")) {
                metrics.holdouts().fallback();
            }
            return;
        }
        log.error("[Cleanup] Holdout fallback failed, will retry next cycle pipeline={}", stub);
    }
}
