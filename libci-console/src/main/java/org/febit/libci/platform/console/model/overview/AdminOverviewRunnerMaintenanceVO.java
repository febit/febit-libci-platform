/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.overview;

@lombok.Getter
@lombok.Setter
@lombok.Builder(
        builderClassName = "Builder"
)
public class AdminOverviewRunnerMaintenanceVO {

    private Long enabled;
    private Long paused;
    private Long locked;
    private Long deregistered;
}
