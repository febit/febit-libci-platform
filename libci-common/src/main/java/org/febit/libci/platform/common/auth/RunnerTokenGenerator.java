/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.domain.job.JobAttemptTrait;

public interface RunnerTokenGenerator {

    RunnerTokenVO forRunner(Long runnerId, Long credentialId);

    /**
     * Job-scoped token for one attempt: {@code ttlSeconds} is the lifetime the attempt needs, clamped between the
     * configured job-token floor and ceiling.
     */
    RunnerTokenVO forJobAttempt(Long runnerId, JobAttemptTrait trait, int ttlSeconds);
}
