/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.account;

import org.febit.lang.IEnumNameValued;
import org.febit.lang.util.Maps;

import org.febit.libci.platform.common.domain.auth.SubjectKind;

import lombok.experimental.Accessors;

import java.util.Map;

@lombok.Getter
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public enum AccountKind implements IEnumNameValued {
    USER(SubjectKind.USER),
    BOT(SubjectKind.BOT),
    ;

    private static final Map<String, AccountKind> MAPPING = Maps.mappingMultiKeys(
            values(),
            Enum::name,
            item -> item.name().toLowerCase()
    );

    private final SubjectKind subjectKind;

    public static AccountKind of(String value) {
        var result = MAPPING.get(value);
        if (result == null) {
            throw new IllegalArgumentException("Unknown account kind: " + value);
        }
        return result;
    }
}
