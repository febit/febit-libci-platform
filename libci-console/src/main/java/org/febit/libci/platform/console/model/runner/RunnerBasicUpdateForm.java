/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;
import org.febit.libci.platform.common.validation.FieldLimits;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
public class RunnerBasicUpdateForm {

    @Nullable
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;

    @Nullable
    private RunnerAccessLevel accessLevel;

    @Nullable
    private Boolean runUntagged;

    @Nullable
    private Integer timeoutMaxSec;

    @Nullable
    @Size(max = FieldLimits.MAX_RUNNER_DESC_LENGTH)
    private String description;

    @Nullable
    @Size(max = FieldLimits.MAX_RUNNER_TAG_COUNT)
    private List<String> tags;
}
