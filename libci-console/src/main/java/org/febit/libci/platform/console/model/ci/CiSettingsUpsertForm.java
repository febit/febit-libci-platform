/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import jakarta.validation.constraints.NotNull;

@lombok.Getter
@lombok.Setter
public class CiSettingsUpsertForm {

    @NotNull
    private Object value;
}
