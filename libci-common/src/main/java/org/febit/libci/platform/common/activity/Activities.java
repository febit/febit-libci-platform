/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.activity;

import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;

public interface Activities {

    void publish(ProjectActivityEvent.Builder builder);

    void publishAfterCommit(ProjectActivityEvent.Builder builder);
}
