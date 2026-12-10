/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit.data;

import org.febit.libci.platform.common.audit.SysAuditDataBuilder;
import org.febit.libci.platform.common.domain.audit.SysAuditData;
import org.febit.libci.platform.common.domain.audit.SysAuditType;

import lombok.extern.jackson.Jacksonized;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record ProjectAvatarChangedData(
        @lombok.NonNull String name
) implements SysAuditData {

    @Override
    public SysAuditType type() {
        return SysAuditType.PROJECT_AVATAR_CHANGED;
    }

    public static class Builder implements SysAuditDataBuilder {
    }
}
