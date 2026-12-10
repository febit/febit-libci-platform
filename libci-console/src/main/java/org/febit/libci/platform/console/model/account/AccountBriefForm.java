/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.febit.libci.platform.common.validation.EcmaSafeId;

import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
public class AccountBriefForm {

    @Nullable
    private List<@EcmaSafeId Long> ids;
}
