/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.aware;

import org.febit.libci.platform.console.model.lite.JobPlanLiteVO;

import org.jspecify.annotations.Nullable;

public interface JobPlanAware {

    @Nullable
    Long getJobPlanId();

    void setJobPlan(@Nullable JobPlanLiteVO jobPlan);
}
