/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.account;

import org.febit.lang.IEnumNameValued;
import org.febit.lang.util.Maps;

import java.util.Map;

/**
 * Lifecycle state of an account.
 * <ul>
 *   <li>{@code ACTIVE} — may authenticate.</li>
 *   <li>{@code BLOCKED} — temporarily suspended (reversible); may not authenticate.</li>
 *   <li>{@code DEACTIVATED} — voluntarily deactivated (reversible); may not authenticate,
 *       keeps its data and still reserves the username until the account is hard-deleted.</li>
 * </ul>
 */
public enum AccountStatus implements IEnumNameValued {
    ACTIVE,
    BLOCKED,
    DEACTIVATED,
    ;

    private static final Map<String, AccountStatus> MAPPING = Maps.mappingMultiKeys(
            values(),
            Enum::name,
            item -> item.name().toLowerCase()
    );

    public boolean canAuthenticate() {
        return this == ACTIVE;
    }

    public static AccountStatus of(String value) {
        var result = MAPPING.get(value);
        if (result == null) {
            throw new IllegalArgumentException("Unknown account status: " + value);
        }
        return result;
    }
}
