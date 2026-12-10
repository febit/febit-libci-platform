/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.systeminfo;

import org.febit.lang.IEnumNameValued;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum SystemInfoSource implements IEnumNameValued {

    COMPUTED,
    ENV,
    SYSTEM_PROPERTY,
    CLASSPATH,
    ;
}
