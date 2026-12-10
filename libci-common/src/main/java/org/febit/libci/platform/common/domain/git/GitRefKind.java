/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import org.febit.lang.IEnumNameValued;

public enum GitRefKind implements IEnumNameValued {
    BRANCH,
    TAG,
    ;
}
