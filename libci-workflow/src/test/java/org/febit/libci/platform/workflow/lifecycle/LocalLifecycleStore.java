/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.lang.util.Lists;
import org.febit.lang.util.Maps;

import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.JobStateCell;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.PipelineStateCell;
import org.febit.libci.platform.workflow.contract.state.RelationState;
import org.febit.libci.platform.workflow.contract.state.RelationStateCell;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.state.StageStateCell;
import org.febit.libci.platform.workflow.contract.store.Change;
import org.febit.libci.platform.workflow.contract.store.LifecycleStore;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.model.state.RelationStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

import static org.febit.libci.platform.workflow.contract.model.LifecycleResult.failed;
import static org.febit.libci.platform.workflow.contract.model.LifecycleResult.ok;

final class LocalLifecycleStore implements LifecycleStore<PipelineState, StageState, JobState> {

    private final Map<Object, Versioned> cells = new LinkedHashMap<>();
    private final Map<Long, PipelinePO> pipelines = new LinkedHashMap<>();
    private final Map<Integer, JobPlanPO> plans = new LinkedHashMap<>();
    private final Map<Long, List<JobAttemptPO>> attempts = new LinkedHashMap<>();
    private final Map<Long, JobAttrs> attrsByJobId = new LinkedHashMap<>();
    private final Map<Long, JobAttrs> attrsOverrides = new LinkedHashMap<>();
    private long revision;

    void register(PipelineStub pipe, PipelinePO pipeline, List<JobPlanPO> plans, List<JobAttemptPO> attempts) {
        attrsOverrides.clear();
        pipelines.put(pipe.pipelineId(), pipeline);
        for (var plan : plans) {
            this.plans.put(plan.getIid(), plan);
        }
        this.attempts.put(pipe.pipelineId(), new ArrayList<>(attempts));
        for (var attempt : attempts) {
            var plan = this.plans.get(attempt.getJobPlanId().intValue());
            if (plan != null) {
                attrsByJobId.put(attempt.getJobId(), plan.getAttrs());
            }
        }
    }

    void registerAttrs(long jobId, JobAttrs attrs) {
        attrsOverrides.put(jobId, attrs);
    }

    @Override
    public @Nullable PipelineStateCell<PipelineState> find(PipelineStub stub) {
        var cell = cells.get(stub);
        return cell == null ? null : new PipelineStateRecord(stub, (PipelineState) cell.value(), cell.version());
    }

    @Override
    public @Nullable StageStateCell<StageState> find(StageStub stub) {
        var cell = cells.get(stub);
        return cell == null ? null : new StageStateRecord(stub, (StageState) cell.value(), cell.version());
    }

    @Override
    public @Nullable JobStateCell<JobState> find(JobStub stub) {
        var cell = cells.get(stub);
        return cell == null ? null : new JobStateRecord(stub, (JobState) cell.value(), cell.version());
    }

    @Override
    public @Nullable JobStateCell<JobState> find(JobAttemptStub stub) {
        return find(JobStub.of(stub));
    }

    @Override
    public List<StageStateCell<StageState>> stagesIn(PipelineStub pipe) {
        var result = new ArrayList<StageStateCell<StageState>>();
        for (var entry : cells.entrySet()) {
            if (entry.getKey() instanceof StageStub stub && stub.pipelineId() == pipe.pipelineId()) {
                var cell = entry.getValue();
                result.add(new StageStateRecord(stub, (StageState) cell.value(), cell.version()));
            }
        }
        result.sort(Comparator.comparingInt(c -> c.key().stageIid()));
        return result;
    }

    @Override
    public List<JobStateCell<JobState>> jobsIn(StageStub stage) {
        var result = new ArrayList<JobStateCell<JobState>>();
        for (var entry : cells.entrySet()) {
            if (entry.getKey() instanceof JobStub stub
                    && stub.pipelineId() == stage.pipelineId()
                    && stub.stageIid() == stage.stageIid()) {
                var cell = entry.getValue();
                result.add(new JobStateRecord(stub, (JobState) cell.value(), cell.version()));
            }
        }
        return result;
    }

    @Override
    public List<JobStateCell<JobState>> jobsIn(PipelineStub pipe) {
        var result = new ArrayList<JobStateCell<JobState>>();
        for (var entry : cells.entrySet()) {
            if (entry.getKey() instanceof JobStub stub && stub.pipelineId() == pipe.pipelineId()) {
                var cell = entry.getValue();
                result.add(new JobStateRecord(stub, (JobState) cell.value(), cell.version()));
            }
        }
        return result;
    }

    @Override
    public List<RelationStateCell<RelationState>> relationsIn(JobStub job) {
        var result = new ArrayList<RelationStateCell<RelationState>>();
        for (var entry : cells.entrySet()) {
            if (entry.getKey() instanceof RelationStub stub
                    && stub.pipelineId() == job.pipelineId()
                    && stub.jobIid() == job.jobIid()) {
                var cell = entry.getValue();
                result.add(new RelationStateRecord(stub, (RelationState) cell.value(), cell.version()));
            }
        }
        return result;
    }

    @Override
    public OptionalLong commit(Change<?, ?>... changes) {
        return commit(List.of(changes));
    }

    @Override
    public OptionalLong commit(List<Change<?, ?>> changes) {
        if (changes.isEmpty()) {
            return OptionalLong.empty();
        }
        var pending = new LinkedHashMap<Object, Object>();
        for (var change : changes) {
            switch (change) {
                case Change.Cas<?, ?> cas -> {
                    var current = cells.get(cas.key());
                    var currentVersion = current == null ? 0L : current.version();
                    if (currentVersion != cas.expectedVersion()) {
                        return OptionalLong.empty();
                    }
                    pending.put(cas.key(), cas.value());
                }
                case Change.Put<?, ?> put -> pending.put(put.key(), put.value());
                case Change.IfAbsent<?, ?> ia -> {
                    if (cells.containsKey(ia.key()) || pending.containsKey(ia.key())) {
                        return OptionalLong.empty();
                    }
                    pending.put(ia.key(), ia.value());
                }
            }
        }
        var next = ++revision;
        for (var entry : pending.entrySet()) {
            cells.put(entry.getKey(), new Versioned(entry.getValue(), next));
        }
        return OptionalLong.of(next);
    }

    @Override
    public LifecycleResult<Void> init(PipelineStub stub) {
        var po = requirePipeline(stub);
        var stageCount = po.getStageCount();
        var initial = new ArrayList<Change<?, ?>>(stageCount + 1);
        initial.add(Change.ifAbsent(stub, PipelineState.builder()
                .stageIid(1)
                .stageCount(stageCount)
                .status(PipelineStatus.CREATED)
                .initiatedAt(po.getCreatedAt())
                .build()));
        for (int stageIid = 1; stageIid <= stageCount; stageIid++) {
            initial.add(Change.ifAbsent(StageStub.of(stub, stageIid), StageState.ofWaiting()));
        }
        if (commit(initial).isEmpty()) {
            return failed(LifecycleErrors.LIFECYCLE_PIPELINE_ALREADY_INITIALIZED,
                    "Pipeline state already initialized: {0}", stub);
        }
        return writeJobs(stub);
    }

    private PipelinePO requirePipeline(PipelineStub stub) {
        var po = pipelines.get(stub.pipelineId());
        if (po == null) {
            throw LifecycleErrors.LIFECYCLE_PIPELINE_NOT_FOUND.exception("Pipeline not found: {0}", stub);
        }
        return po;
    }

    private LifecycleResult<Void> writeJobs(PipelineStub pipe) {
        var jobAttempts = listAttempts(pipe);
        if (jobAttempts.isEmpty()) {
            return ok();
        }
        var planIds = Lists.collect(jobAttempts, JobAttemptPO::getJobPlanId);
        var jobPlans = Maps.mapping(listJobPlans(planIds), JobPlanPO::getIid);
        if (jobPlans.size() != jobAttempts.size()) {
            throw LifecycleErrors.LIFECYCLE_JOB_PLAN_INCONSISTENT.exception(
                    "Job plan data is inconsistent: {0}", pipe);
        }
        var states = new HashMap<Integer, JobState>();
        var changes = new ArrayList<Change<?, ?>>();
        for (var attempt : jobAttempts) {
            var state = JobState.of(jobPlans.get(attempt.getJobIid()), attempt);
            states.put(state.jobIid(), state);
            changes.add(Change.put(JobStub.of(attempt), state));
        }
        for (var attempt : jobAttempts) {
            var jobStub = JobStub.of(attempt);
            var state = states.get(attempt.getJobIid());
            for (var rel : state.dependencies()) {
                var depState = states.get(rel.dependsOn());
                changes.add(Change.put(RelationStub.of(jobStub, rel),
                        depState.isTerminal() ? RelationState.determined(depState) : RelationState.undetermined()));
            }
        }
        return commit(changes).isEmpty() ? LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(pipe) : ok();
    }

    private List<JobPlanPO> listJobPlans(List<Long> ids) {
        var result = new ArrayList<JobPlanPO>(ids.size());
        for (var id : ids) {
            var plan = plans.get(id.intValue());
            if (plan != null) {
                result.add(plan);
            }
        }
        return result;
    }

    private List<JobAttemptPO> listAttempts(PipelineStub pipe) {
        return attempts.getOrDefault(pipe.pipelineId(), List.of());
    }

    @Override
    public void initRetry(List<JobState> states) {
    }

    @Override
    public JobAttrs requireJobAttrs(long jobId) {
        var override = attrsOverrides.get(jobId);
        return override != null ? override : attrsByJobId.get(jobId);
    }

    @Override
    public List<Change<?, ?>> relationChanges(JobStub job, JobState state) {
        var relationState = state.isTerminal()
                ? RelationState.determined(state)
                : RelationState.undetermined();
        return Lists.collect(state.dependents(), rel -> Change.put(RelationStub.of(job, rel), relationState));
    }

    private record Versioned(Object value, long version) {
    }
}
