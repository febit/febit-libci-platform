/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.store;

import org.febit.lang.util.PatternFormatter;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.stub.StageStub;

import lombok.experimental.UtilityClass;

@UtilityClass
public class Keys {

    public static final String SEPARATOR = "/";
    public static final String DIGITS = "\\d+";

    @UtilityClass
    public static class PathParts {
        public static final String RUNNING_JOBS = "/running/jobs/";
        public static final String RUNNING_RELATIONS = "/running/relations/";
        public static final String RUNNING_PIPELINES = "/running/pipelines/";
        public static final String RUNNING_STAGES = "/running/stages/";
        public static final String RUNNING_RUNNERS = "/running/runners/";

        public static final String HOLDOUTS = "/holdouts/";
        public static final String HOLDOUT_PIPELINES = "/holdouts/pipelines/";
        public static final String HOLDOUT_JOBS = "/holdouts/jobs/";
        public static final String HOLDOUT_STAGES = "/holdouts/stages/";
        public static final String HOLDOUT_RELATIONS = "/holdouts/relations/";

        public static final String STAGE_PART = "/stage/";
        public static final String JOB_PART = "/job/";
        public static final String CLEANUP = "/cleanup";
        public static final String HEARTBEAT = "/heartbeat";
    }

    @UtilityClass
    public static class Schemas {

        public static final PatternFormatter<PipelineStub> PIPELINE;
        public static final PatternFormatter<PipelineStub> PIPELINE_CLEANUP;

        public static final PatternFormatter<PipelineStub> STAGES_IN_PIPELINE;
        public static final PatternFormatter<StageStub> STAGE;

        public static final PatternFormatter<PipelineStub> JOBS_IN_PIPELINE;
        public static final PatternFormatter<StageStub> JOBS_IN_STAGE;
        public static final PatternFormatter<JobStub> JOB;
        public static final PatternFormatter<JobStub> JOB_HEARTBEAT;

        public static final PatternFormatter<RunnerStub> RUNNER_HEARTBEAT;

        public static final PatternFormatter<PipelineStub> RELATIONS_IN_PIPELINE;
        public static final PatternFormatter<JobStub> RELATIONS_IN_JOB;
        public static final PatternFormatter<RelationStub> RELATION;

        public static final PatternFormatter<PipelineStub> HOLDOUT_PIPELINE;
        public static final PatternFormatter<PipelineStub> HOLDOUT_JOBS_IN_PIPELINE;
        public static final PatternFormatter<PipelineStub> HOLDOUT_STAGES_IN_PIPELINE;
        public static final PatternFormatter<PipelineStub> HOLDOUT_RELATIONS_IN_PIPELINE;
        public static final PatternFormatter<JobStub> HOLDOUT_JOB;
        public static final PatternFormatter<StageStub> HOLDOUT_STAGE;

        static {
            PIPELINE = PatternFormatter.builder()
                    .text(PathParts.RUNNING_PIPELINES)
                    .regex("pipelineId", DIGITS)
                    .build(PipelineStub.class);

            PIPELINE_CLEANUP = PatternFormatter.builder()
                    .text(PathParts.RUNNING_PIPELINES)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.CLEANUP)
                    .build(PipelineStub.class);
        }

        static {
            STAGES_IN_PIPELINE = PatternFormatter.builder()
                    .text(PathParts.RUNNING_STAGES)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.STAGE_PART)
                    .build(PipelineStub.class);

            STAGE = PatternFormatter.builder()
                    .text(PathParts.RUNNING_STAGES)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.STAGE_PART)
                    .regex("stageIid", DIGITS)
                    .build(StageStub.class);
        }

        static {
            JOBS_IN_PIPELINE = PatternFormatter.builder()
                    .text(PathParts.RUNNING_JOBS)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.STAGE_PART)
                    .build(PipelineStub.class);

            JOBS_IN_STAGE = PatternFormatter.builder()
                    .text(PathParts.RUNNING_JOBS)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.STAGE_PART)
                    .regex("stageIid", DIGITS)
                    .text(PathParts.JOB_PART)
                    .build(StageStub.class);

            JOB = PatternFormatter.builder()
                    .text(PathParts.RUNNING_JOBS)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.STAGE_PART)
                    .regex("stageIid", DIGITS)
                    .text(PathParts.JOB_PART)
                    .regex("jobIid", DIGITS)
                    .build(JobStub.class);

            JOB_HEARTBEAT = PatternFormatter.builder()
                    .text(PathParts.RUNNING_JOBS)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.STAGE_PART)
                    .regex("stageIid", DIGITS)
                    .text(PathParts.JOB_PART)
                    .regex("jobIid", DIGITS)
                    .text(PathParts.HEARTBEAT)
                    .build(JobStub.class);
        }

        static {
            RUNNER_HEARTBEAT = PatternFormatter.builder()
                    .text(PathParts.RUNNING_RUNNERS)
                    .regex("id", DIGITS)
                    .text(PathParts.HEARTBEAT)
                    .build(RunnerStub.class);
        }

        static {
            RELATIONS_IN_PIPELINE = PatternFormatter.builder()
                    .text(PathParts.RUNNING_RELATIONS)
                    .regex("pipelineId", DIGITS)
                    .text(SEPARATOR)
                    .build(PipelineStub.class);

            RELATIONS_IN_JOB = PatternFormatter.builder()
                    .text(PathParts.RUNNING_RELATIONS)
                    .regex("pipelineId", DIGITS)
                    .text(SEPARATOR)
                    .regex("jobIid", DIGITS)
                    .text(SEPARATOR)
                    .build(JobStub.class);

            RELATION = PatternFormatter.builder()
                    .text(PathParts.RUNNING_RELATIONS)
                    .regex("pipelineId", DIGITS)
                    .text(SEPARATOR)
                    .regex("jobIid", DIGITS)
                    .text(SEPARATOR)
                    .regex("depJobIid", DIGITS)
                    .build(RelationStub.class);
        }

        static {
            HOLDOUT_PIPELINE = PatternFormatter.builder()
                    .text(PathParts.HOLDOUT_PIPELINES)
                    .regex("pipelineId", DIGITS)
                    .build(PipelineStub.class);

            HOLDOUT_JOBS_IN_PIPELINE = PatternFormatter.builder()
                    .text(PathParts.HOLDOUT_JOBS)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.STAGE_PART)
                    .build(PipelineStub.class);

            HOLDOUT_STAGES_IN_PIPELINE = PatternFormatter.builder()
                    .text(PathParts.HOLDOUT_STAGES)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.STAGE_PART)
                    .build(PipelineStub.class);

            HOLDOUT_RELATIONS_IN_PIPELINE = PatternFormatter.builder()
                    .text(PathParts.HOLDOUT_RELATIONS)
                    .regex("pipelineId", DIGITS)
                    .text(SEPARATOR)
                    .build(PipelineStub.class);

            HOLDOUT_JOB = PatternFormatter.builder()
                    .text(PathParts.HOLDOUT_JOBS)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.STAGE_PART)
                    .regex("stageIid", DIGITS)
                    .text(PathParts.JOB_PART)
                    .regex("jobIid", DIGITS)
                    .build(JobStub.class);

            HOLDOUT_STAGE = PatternFormatter.builder()
                    .text(PathParts.HOLDOUT_STAGES)
                    .regex("pipelineId", DIGITS)
                    .text(PathParts.STAGE_PART)
                    .regex("stageIid", DIGITS)
                    .build(StageStub.class);
        }
    }
}
