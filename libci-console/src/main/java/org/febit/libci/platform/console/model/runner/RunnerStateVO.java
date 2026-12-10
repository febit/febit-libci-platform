/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class RunnerStateVO {

    @Nullable
    private Boolean online;
}
