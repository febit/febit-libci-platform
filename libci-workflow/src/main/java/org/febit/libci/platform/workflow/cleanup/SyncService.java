/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import org.febit.lang.util.Maps;
import org.febit.lang.util.Sets;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.workflow.model.ReconcileErrors;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.repository.StageRepo;

import org.jspecify.annotations.Nullable;

import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class SyncService {

    private final PipelineRepo pipelineRepo;
    private final StageRepo stageRepo;
    private final JobAttemptRepo attemptRepo;

    public boolean patchPipeline(PipelineStub stub, PipelineStateRecord state) {
        var patched = Auths.scope(Auths.SYSTEM,
                () -> pipelineRepo.patch(stub, state.value(), state.version())
        );
        if (!patched) {
            var db = Auths.scope(Auths.SYSTEM, () -> pipelineRepo.find(stub));
            requireAligned(db == null ? null : db.getStatusRevision(), state.version(), stub);
        }
        return patched;
    }

    public boolean patchStages(PipelineStub pipe, List<StageStateRecord> states) {
        if (states.isEmpty()) {
            return false;
        }
        var stored = Maps.mapping(
                stageRepo.listByPipeline(pipe),
                StagePO::getStageIid,
                StagePO::getStatusRevision
        );
        var patched = false;
        for (var state : states) {
            var db = stored.get(state.key().stageIid());
            if (db != null && db >= state.version()) {
                continue;
            }
            var didPatch = Auths.scope(Auths.SYSTEM,
                    () -> stageRepo.patch(state.key(), state.value(), state.version())
            );
            if (!didPatch) {
                var after = Maps.mapping(
                        Auths.scope(Auths.SYSTEM, () -> stageRepo.listByPipeline(pipe)),
                        StagePO::getStageIid,
                        StagePO::getStatusRevision
                );
                requireAligned(after.get(state.key().stageIid()), state.version(), state.key());
            }
            patched |= didPatch;
        }
        return patched;
    }

    public boolean patchJobs(PipelineStub stub, List<JobStateRecord> states) {
        if (states.isEmpty()) {
            return false;
        }
        var stored = Maps.mapping(
                attemptRepo.findByPipelineAndRevisions(
                        stub,
                        Sets.collect(states, JobStateRecord::version)
                ),
                JobAttemptStub::of,
                JobAttemptPO::getStatusRevision
        );
        var patched = false;
        for (var state : states) {
            var db = stored.get(state.attempt());
            if (db != null && db >= state.version()) {
                continue;
            }
            var didPatch = Auths.scope(Auths.SYSTEM,
                    () -> attemptRepo.patch(state.value(), state.version())
            );
            if (!didPatch) {
                var after = Auths.scope(Auths.SYSTEM,
                        () -> attemptRepo.findByAttempt(state.attempt())
                );
                requireAligned(after == null ? null : after.getStatusRevision(), state.version(), state.attempt());
            }
            patched |= didPatch;
        }
        return patched;
    }

    private static void requireAligned(@Nullable Long revision, long target, Object stub) {
        if (revision != null && revision >= target) {
            return;
        }
        throw ReconcileErrors.RECONCILE_DB_STATE_NOT_FOUND.exception(
                "Pipeline state is inconsistent; retry or contact support");
    }
}
