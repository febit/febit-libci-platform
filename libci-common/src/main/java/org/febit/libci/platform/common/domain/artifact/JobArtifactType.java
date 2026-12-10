/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.artifact;

import com.fasterxml.jackson.annotation.JsonCreator;
import org.febit.lang.IEnumNameValued;

import org.jspecify.annotations.Nullable;

public enum JobArtifactType implements IEnumNameValued {

    ARCHIVE,
    UNKNOWN,
    ;

    @JsonCreator
    public static JobArtifactType of(@Nullable String value) {
        return "archive".equalsIgnoreCase(value) ? ARCHIVE : UNKNOWN;
    }
}
