/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.febit.libci.platform.common.validation.EcmaSafeId;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

@lombok.Getter
@lombok.Setter
public class ProjectMembershipsForm {

    @NotEmpty
    @Size(max = 100)
    private List<@EcmaSafeId Long> projectIds;
}
