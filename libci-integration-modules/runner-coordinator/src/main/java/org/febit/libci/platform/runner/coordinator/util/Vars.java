/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util;

import org.febit.libci.engine.predefined.JobPredefined;
import org.febit.libci.engine.var.VarOrigin;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;

import lombok.experimental.UtilityClass;

import static org.febit.libci.engine.predefined.LibciPredefined.LIBCI_JOB_IID;
import static org.febit.libci.engine.predefined.LibciPredefined.LIBCI_JOB_MATRIX_IID;
import static org.febit.libci.engine.predefined.LibciPredefined.LIBCI_JOB_MATRIX_TOTAL;
import static org.febit.libci.engine.predefined.LibciPredefined.LIBCI_JOB_SLUG;
import static org.febit.libci.engine.predefined.LibciPredefined.LIBCI_STAGE_IID;
import static org.febit.libci.engine.predefined.LibciPredefined.LIBCI_STAGE_SLUG;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_GROUP_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_ID;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_IMAGE;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_NAME_SLUG;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_STAGE;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_TIMEOUT;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_URL;
import static org.febit.libci.engine.predefined.Predefined.CI_NODE_INDEX;
import static org.febit.libci.engine.predefined.Predefined.CI_NODE_TOTAL;
import static org.febit.libci.engine.predefined.Predefined.CI_PIPELINE_CREATED_AT;
import static org.febit.libci.engine.predefined.Predefined.CI_PIPELINE_ID;
import static org.febit.libci.engine.predefined.Predefined.CI_PIPELINE_IID;
import static org.febit.libci.engine.predefined.Predefined.CI_PIPELINE_URL;

@UtilityClass
public class Vars {

    public static void into(VarsHeap<?> vars, PipelinePO pipeline) {
        CI_PIPELINE_ID.set(vars, pipeline.getId());
        CI_PIPELINE_IID.set(vars, pipeline.getIid());
        CI_PIPELINE_CREATED_AT.set(vars, pipeline.getCreatedAt());
        CI_PIPELINE_URL.set(vars, "");
    }

    public static void into(VarsHeap<?> vars, JobPlanPO job, long jobId) {
        CI_JOB_ID.set(vars, jobId);

        CI_JOB_NAME.set(vars, displayName(job));
        CI_JOB_GROUP_NAME.set(vars, job.getName());
        CI_JOB_NAME_SLUG.set(vars, job.getSlug());
        CI_NODE_INDEX.set(vars, job.getMatrixIid());
        CI_NODE_TOTAL.set(vars, job.getMatrixTotal());
        CI_JOB_URL.set(vars, "");

        LIBCI_JOB_IID.set(vars, job.getIid());
        LIBCI_JOB_SLUG.set(vars, job.getSlug());
        LIBCI_JOB_MATRIX_IID.set(vars, job.getMatrixIid());
        LIBCI_JOB_MATRIX_TOTAL.set(vars, job.getMatrixTotal());
        LIBCI_STAGE_IID.set(vars, job.getStageIid());

        var spec = job.getSpec();
        CI_JOB_STAGE.set(vars, spec.stage());
        LIBCI_STAGE_SLUG.setSlug(vars, spec.stage());
        CI_JOB_IMAGE.set(vars, spec.image().name());
        CI_JOB_TIMEOUT.set(vars, spec.timeout().getRaw());
        JobPredefined.deployment(vars, spec);
        vars.setAsDirect(VarOrigin.DEFINED_JOB, spec.variables());
    }

    private static String displayName(JobPlanPO job) {
        if (job.getMatrixVars().isEmpty()) {
            return job.getName();
        }
        var buf = new StringBuilder();
        buf.append(job.getName())
                .append(": [");
        var first = true;
        for (var v : job.getMatrixVars()) {
            if (!first) {
                buf.append(", ");
            }
            String value = switch (v) {
                case JobVar.Plain plain -> plain.value();
                case JobVar.Encrypted ignored -> "***";
            };
            buf.append(value);
            first = false;
        }
        return buf.append("]")
                .toString();
    }
}
