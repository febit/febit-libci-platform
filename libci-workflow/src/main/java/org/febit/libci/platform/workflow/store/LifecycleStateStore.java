/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.common.etcd.store.KVRecord;
import org.febit.common.etcd.store.Put;
import org.febit.common.etcd.store.SidePut;
import org.febit.lang.util.Lists;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Component;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.RelationState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.model.LifecycleErrors;
import org.febit.libci.platform.workflow.model.LifecycleResult;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.JobPlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.OptionalLong;

import static org.febit.libci.platform.workflow.model.LifecycleResult.failed;
import static org.febit.libci.platform.workflow.model.LifecycleResult.ok;

@Component
public class LifecycleStateStore {

    private final EtcdAccessor<PipelineStub, PipelineState> pipelineAccessor;
    private final EtcdAccessor<JobStub, JobState> jobAccessor;
    private final EtcdAccessor<RelationStub, RelationState> relationAccessor;

    private final PipelineRepo pipelineRepo;
    private final JobAttemptRepo attemptRepo;
    private final JobPlanRepo jobPlanRepo;
    private final JobStore jobStore;
    private final PipelineStore pipelineStore;
    private final StageStore stageStore;

    public LifecycleStateStore(
            EtcdFactory factory,
            PipelineRepo pipelineRepo,
            JobAttemptRepo attemptRepo,
            JobPlanRepo jobPlanRepo,
            JobStore jobStore,
            PipelineStore pipelineStore,
            StageStore stageStore
    ) {
        this.pipelineAccessor = factory.accessor(StoreCodecs.PIPELINE);
        this.jobAccessor = factory.accessor(StoreCodecs.JOB);
        this.relationAccessor = factory.accessor(StoreCodecs.RELATION);
        this.pipelineRepo = pipelineRepo;
        this.attemptRepo = attemptRepo;
        this.jobPlanRepo = jobPlanRepo;
        this.jobStore = jobStore;
        this.pipelineStore = pipelineStore;
        this.stageStore = stageStore;
    }

    public JobAttrs requireJobAttrs(long jobId) {
        return jobPlanRepo.requireOptionsByJobId(jobId);
    }

    @Nullable
    public PipelineStateRecord find(PipelineStub stub) {
        return pipelineStore.find(stub);
    }

    @Nullable
    public StageStateRecord find(StageStub stub) {
        return stageStore.find(stub);
    }

    @Nullable
    public JobStateRecord find(JobStub stub) {
        return jobStore.find(stub);
    }

    @Nullable
    public JobStateRecord find(JobAttemptStub stub) {
        return jobStore.find(stub);
    }

    public List<StageStateRecord> stagesIn(PipelineStub pipe) {
        return stageStore.listIn(pipe);
    }

    public List<JobStateRecord> jobsIn(StageStub stage) {
        return jobStore.listIn(stage);
    }

    public List<JobStateRecord> jobsIn(PipelineStub pipe) {
        return jobStore.listIn(pipe);
    }

    public List<KVRecord<RelationStub, RelationState>> relationsIn(JobStub job) {
        return relationAccessor.listWithPrefix(Keys.Schemas.RELATIONS_IN_JOB.format(job));
    }

    public void initRetry(List<JobState> states) {
        attemptRepo.createForRetry(states);
    }

    public OptionalLong commit(SidePut<?, ?>... changes) {
        return commit(List.of(changes));
    }

    public OptionalLong commit(List<SidePut<?, ?>> changes) {
        if (changes.isEmpty()) {
            return OptionalLong.empty();
        }
        var rev = pipelineAccessor.putBatch(List.of(), changes.toArray(SidePut[]::new));
        if (rev.isPresent()) {
            changes.forEach(this::onCommitted);
        }
        return rev;
    }

    private void onCommitted(SidePut<?, ?> change) {
        if (!(change.key() instanceof JobStub stub)
                || !(change.value() instanceof JobState state)) {
            return;
        }
        var status = state.status();
        if (status == JobAttemptStatus.RUNNING) {
            jobStore.heartbeat().touch(stub);
        } else if (status.isTerminal()) {
            jobStore.heartbeat().tryStop(stub);
        }
    }

    public SidePut<PipelineStub, PipelineState> buildChange(
            PipelineStub stub, PipelineState state, long revision) {
        return SidePut.ofCas(StoreCodecs.PIPELINE, stub, state, revision);
    }

    public SidePut<StageStub, StageState> buildChange(
            StageStub stub, StageState state, long revision) {
        return SidePut.ofCas(StoreCodecs.STAGE, stub, state, revision);
    }

    public SidePut<JobStub, JobState> buildChange(JobStub stub, JobState state, long revision) {
        return SidePut.ofCas(StoreCodecs.JOB, stub, state, revision);
    }

    public List<SidePut<?, ?>> buildRelationsChange(JobStub job, JobState state, List<JobRelation> relations) {
        return Lists.collect(relations, rel -> buildRelationChange(job, state, rel));
    }

    private SidePut<RelationStub, RelationState> buildRelationChange(JobStub job, JobState state, JobRelation rel) {
        var relationState = state.isTerminal()
                ? RelationState.determined(state)
                : RelationState.undetermined();
        return SidePut.of(StoreCodecs.RELATION, RelationStub.of(job, rel), relationState);
    }

    public LifecycleResult<Void> init(PipelineStub stub) {
        var po = pipelineRepo.require(stub);

        // Prepare job writes before touching etcd: a plan inconsistency must not leave a
        // half-initialized pipeline behind, which a later init would reject as ALREADY_INITIALIZED.
        var jobPuts = prepareJobPuts(stub);

        var stageCount = po.getStageCount();
        var stages = new ArrayList<SidePut<StageStub, StageState>>(stageCount);
        for (int stageIid = 1; stageIid <= stageCount; stageIid++) {
            stages.add(SidePut.of(
                    StoreCodecs.STAGE, StageStub.of(stub, stageIid), StageState.ofWaiting()));
        }
        var state = PipelineState.builder()
                .stageIid(1)
                .stageCount(stageCount)
                .status(PipelineStatus.CREATED)
                .initiatedAt(po.getCreatedAt())
                .build();

        var rev = pipelineAccessor.putIfAbsent(stub, state, stages.toArray(SidePut[]::new));
        if (rev.isEmpty()) {
            return failed(LifecycleErrors.LIFECYCLE_PIPELINE_ALREADY_INITIALIZED,
                    "Pipeline state already initialized: {0}", stub);
        }
        return writeJobPuts(stub, jobPuts);
    }

    private JobPuts prepareJobPuts(PipelineStub pipe) {
        var attempts = attemptRepo.list(pipe);
        if (attempts.isEmpty()) {
            return new JobPuts(List.of(), List.of());
        }

        var jobPlanIds = Lists.collect(attempts, JobAttemptPO::getJobPlanId);
        var plans = Maps.mapping(jobPlanRepo.listByIds(jobPlanIds), JobPlanPO::getIid);
        if (plans.size() != attempts.size()) {
            throw LifecycleErrors.LIFECYCLE_JOB_PLAN_INCONSISTENT.exception(
                    "Job plan data is inconsistent: {0}", pipe);
        }

        var states = new HashMap<Integer, JobState>();
        var transitions = new ArrayList<Put<JobStub, JobState>>(attempts.size());
        for (var attempt : attempts) {
            var state = JobState.of(plans.get(attempt.getJobIid()), attempt);
            states.put(state.jobIid(), state);
            transitions.add(Put.of(JobStub.of(attempt), state));
        }

        var sides = new ArrayList<SidePut<?, ?>>();
        for (var tran : transitions) {
            for (var rel : tran.value().dependencies()) {
                var depState = states.get(rel.dependsOn());
                sides.add(buildRelationChange(tran.key(), depState, rel));
            }
        }
        return new JobPuts(transitions, sides);
    }

    private LifecycleResult<Void> writeJobPuts(PipelineStub pipe, JobPuts jobs) {
        if (jobs.transitions.isEmpty()) {
            return ok();
        }
        var rev = jobAccessor.putBatch(jobs.transitions, jobs.sides.toArray(SidePut[]::new));
        if (rev.isEmpty()) {
            return failed(LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED,
                    "Concurrent modification detected: {0}", pipe);
        }
        return ok();
    }

    private record JobPuts(
            List<Put<JobStub, JobState>> transitions,
            List<SidePut<?, ?>> sides
    ) {
    }
}
