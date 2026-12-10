/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.aware;

public interface JobAware extends ProjectAware, GitRepoAware, PipelineAware, PipelinePlanAware, JobPlanAware, JobAttemptAware {
}
