/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.aware;

import org.febit.libci.platform.console.model.lite.JobAttemptLiteVO;

import org.jspecify.annotations.Nullable;

public interface JobAttemptAware {

    Long getId();

    void setLatestAttempt(@Nullable JobAttemptLiteVO latestAttempt);
}
