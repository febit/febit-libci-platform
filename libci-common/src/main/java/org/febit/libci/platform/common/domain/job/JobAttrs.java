/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.job;

import org.febit.libci.engine.model.spec.JobSpec;

import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
public class JobAttrs {

    @Nullable
    private Boolean allowFailure;
    @Nullable
    private Boolean refProtected;
    @Nullable
    private Boolean sharedEnabled;
    @Nullable
    private List<Integer> allowExitCodes;
    @Nullable
    private Integer retryMax;
    @Nullable
    private List<JobSpec.RetryWhen> retryWhen;
    @Nullable
    private List<Integer> retryExitCodes;
}
