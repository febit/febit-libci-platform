/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.auth;

import org.febit.boot.validation.EachSize;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

@lombok.Setter
@lombok.Getter
public class PermissionAuthorizeForm {

    @NotNull
    @Size(max = 1000)
    @EachSize(max = 512)
    private Set<String> permissions;
}
