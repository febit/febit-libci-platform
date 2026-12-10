/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.job;

import java.util.UUID;

public interface JobAttemptTrait {

    UUID getId();

    Long getJobId();

    Integer getJobIid();

    Integer getStageIid();

    Long getPipelineId();

    Integer getAttempt();
}
