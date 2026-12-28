/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import org.febit.common.etcd.store.Put;
import org.febit.common.etcd.store.SidePut;
import org.febit.common.etcd.store.codec.KVCodec;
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
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.JobStateCell;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.RelationState;
import org.febit.libci.platform.workflow.contract.state.RelationStateCell;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.state.StageStateCell;
import org.febit.libci.platform.workflow.contract.store.Change;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.contract.store.LifecycleStore;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.model.state.RelationStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.JobPlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.OptionalLong;

import static org.febit.libci.platform.workflow.contract.model.LifecycleResult.failed;
import static org.febit.libci.platform.workflow.contract.model.LifecycleResult.ok;

@Component
public class LifecycleStoreImpl implements LifecycleStore<PipelineState, StageState, JobState> {

    private final EtcdFactory factory;
    private final PipelineRepo pipelineRepo;
    private final JobAttemptRepo attemptRepo;
    private final JobPlanRepo jobPlanRepo;
    private final JobStore jobStore;
    private final PipelineStore pipelineStore;
    private final StageStore stageStore;

    public LifecycleStoreImpl(
            EtcdFactory factory,
            PipelineRepo pipelineRepo,
            JobAttemptRepo attemptRepo,
            JobPlanRepo jobPlanRepo,
            JobStore jobStore,
            PipelineStore pipelineStore,
            StageStore stageStore
    ) {
        this.factory = factory;
        this.pipelineRepo = pipelineRepo;
        this.attemptRepo = attemptRepo;
        this.jobPlanRepo = jobPlanRepo;
        this.jobStore = jobStore;
        this.pipelineStore = pipelineStore;
        this.stageStore = stageStore;
    }

    @Override
    public JobAttrs requireJobAttrs(long jobId) {
        return jobPlanRepo.requireOptionsByJobId(jobId);
    }

    @Override
    @Nullable
    public PipelineStateRecord find(PipelineStub stub) {
        return pipelineStore.find(stub);
    }

    @Override
    @Nullable
    public StageStateRecord find(StageStub stub) {
        return stageStore.find(stub);
    }

    @Override
    @Nullable
    public JobStateRecord find(JobStub stub) {
        return jobStore.find(stub);
    }

    @Override
    @Nullable
    public JobStateRecord find(JobAttemptStub stub) {
        return jobStore.find(stub);
    }

    @Override
    public List<StageStateCell<StageState>> stagesIn(PipelineStub pipe) {
        return Lists.collect(stageStore.listIn(pipe), s -> s);
    }

    @Override
    public List<JobStateCell<JobState>> jobsIn(StageStub stage) {
        return Lists.collect(jobStore.listIn(stage), s -> s);
    }

    @Override
    public List<JobStateCell<JobState>> jobsIn(PipelineStub pipe) {
        return Lists.collect(jobStore.listIn(pipe), s -> s);
    }

    @Override
    public List<RelationStateCell<RelationState>> relationsIn(JobStub job) {
        return Lists.collect(
                factory.<RelationStub, RelationState>accessor(StoreCodecs.RELATION)
                        .listWithPrefix(Keys.Schemas.RELATIONS_IN_JOB.format(job)),
                kv -> new RelationStateRecord(kv.key(), kv.value(), kv.revision())
        );
    }

    @Override
    public void initRetry(List<JobState> states) {
        attemptRepo.createForRetry(states);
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
        var sides = Lists.collect(changes, this::toSidePut);
        var rev = factory.<PipelineStub, PipelineState>accessor(StoreCodecs.PIPELINE)
                .putBatch(List.of(), sides.toArray(SidePut[]::new));
        if (rev.isPresent()) {
            changes.forEach(this::onCommitted);
        }
        return rev;
    }

    private void onCommitted(Change<?, ?> change) {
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

    @Override
    public List<Change<?, ?>> relationChanges(JobStub job, JobState state) {
        List<Change<?, ?>> changes = new ArrayList<>(state.dependents().size());
        for (var rel : state.dependents()) {
            changes.add(buildRelationChange(job, state, rel));
        }
        return changes;
    }

    private <K, V> SidePut<K, V> toSidePut(Change<K, V> change) {
        return switch (change) {
            case Change.Cas<K, V> cas -> SidePut.ofCas(codecOf(cas.key()), cas.key(), cas.value(), cas.expectedVersion());
            case Change.Put<K, V> put -> SidePut.of(codecOf(put.key()), put.key(), put.value());
            case Change.IfAbsent<K, V> ia -> SidePut.ofIfAbsent(codecOf(ia.key()), ia.key(), ia.value());
        };
    }

    @SuppressWarnings("unchecked")
    private <K, V> KVCodec<K, V> codecOf(K key) {
        return switch (key) {
            case PipelineStub ignored -> (KVCodec<K, V>) StoreCodecs.PIPELINE;
            case StageStub ignored -> (KVCodec<K, V>) StoreCodecs.STAGE;
            case JobStub ignored -> (KVCodec<K, V>) StoreCodecs.JOB;
            case RelationStub ignored -> (KVCodec<K, V>) StoreCodecs.RELATION;
            default -> throw new IllegalArgumentException("Unsupported change key: " + key);
        };
    }

    private Change<RelationStub, RelationState> buildRelationChange(JobStub job, JobState state, JobRelation rel) {
        var relationState = state.isTerminal()
                ? RelationState.determined(state)
                : RelationState.undetermined();
        return Change.put(RelationStub.of(job, rel), relationState);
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

        var rev = factory.<PipelineStub, PipelineState>accessor(StoreCodecs.PIPELINE)
                .putIfAbsent(stub, state, stages.toArray(SidePut[]::new));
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
                sides.add(toSidePut(buildRelationChange(tran.key(), depState, rel)));
            }
        }
        return new JobPuts(transitions, sides);
    }

    private LifecycleResult<Void> writeJobPuts(PipelineStub pipe, JobPuts jobs) {
        if (jobs.transitions.isEmpty()) {
            return ok();
        }
        var rev = factory.<JobStub, JobState>accessor(StoreCodecs.JOB)
                .putBatch(jobs.transitions, jobs.sides.toArray(SidePut[]::new));
        if (rev.isEmpty()) {
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(pipe);
        }
        return ok();
    }

    private record JobPuts(
            List<Put<JobStub, JobState>> transitions,
            List<SidePut<?, ?>> sides
    ) {
    }
}
