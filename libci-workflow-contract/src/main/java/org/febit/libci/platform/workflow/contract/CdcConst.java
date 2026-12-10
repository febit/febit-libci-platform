/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract;

import lombok.experimental.UtilityClass;

@UtilityClass
public class CdcConst {

    @UtilityClass
    public static class RoutingKeys {
        public static final String PIPELINES = "running.pipelines";
        public static final String STAGES = "running.stages";
        public static final String JOBS = "running.jobs";
        public static final String RELATIONS = "running.relations";
        public static final String RUNNERS = "running.runners";
    }

    @UtilityClass
    public static class Rules {
        public static final String PIPELINES = "running_pipelines";
        public static final String STAGES = "running_stages";
        public static final String JOBS = "running_jobs";
        public static final String RELATIONS = "running_relations";
        public static final String RUNNERS = "running_runners";
    }

    @UtilityClass
    public static class Exchanges {
        public static final String PIPELINE_FANOUT_SUFFIX = ".pipelines";
        public static final String STAGE_FANOUT_SUFFIX = ".stages";
        public static final String JOB_FANOUT_SUFFIX = ".jobs";

        public static String pipelineFanout(String exchange) {
            return exchange + PIPELINE_FANOUT_SUFFIX;
        }

        public static String stageFanout(String exchange) {
            return exchange + STAGE_FANOUT_SUFFIX;
        }

        public static String jobFanout(String exchange) {
            return exchange + JOB_FANOUT_SUFFIX;
        }
    }

    @UtilityClass
    public static class Queues {
        public static String scheduledJobs(String queueBase, String instance) {
            return queueBase + ".scheduled." + instance;
        }

        public static String realtime(String queueBase, String instance) {
            return queueBase + ".realtime." + instance;
        }
    }
}
