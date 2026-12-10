/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import org.febit.libci.platform.common.validation.FieldLimits;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@Schema(description = "Only the supplied maintenance bits change; an omitted bit keeps its current value")
@lombok.Getter
@lombok.Setter
public class RunnerMaintenanceForm {

    @Nullable
    private Boolean enabled;

    @Nullable
    private Boolean locked;

    @NotBlank
    @Size(max = FieldLimits.MAX_RUNNER_DESC_LENGTH)
    private String maintenanceNote;
}
