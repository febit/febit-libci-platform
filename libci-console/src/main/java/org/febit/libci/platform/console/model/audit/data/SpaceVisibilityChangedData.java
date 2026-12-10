/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit.data;

import org.febit.libci.platform.common.audit.SysAuditDataBuilder;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.audit.SysAuditData;
import org.febit.libci.platform.common.domain.audit.SysAuditType;

import lombok.extern.jackson.Jacksonized;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record SpaceVisibilityChangedData(
        @lombok.NonNull String name,
        @lombok.NonNull Visibility from,
        @lombok.NonNull Visibility to
) implements SysAuditData {

    @Override
    public SysAuditType type() {
        return SysAuditType.SPACE_VISIBILITY_CHANGED;
    }

    public static class Builder implements SysAuditDataBuilder {
    }
}
