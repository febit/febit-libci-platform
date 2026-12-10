/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit.data;

import org.febit.libci.platform.common.audit.SysAuditDataBuilder;
import org.febit.libci.platform.common.domain.audit.SysAuditData;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record SystemRunnerStatusChangedData(
        @Nullable String runnerName,
        @lombok.NonNull Long runnerId,
        @Nullable RunnerAccessLevel accessLevel
) implements SysAuditData {

    @Override
    public SysAuditType type() {
        return SysAuditType.SYSTEM_RUNNER_STATUS_CHANGED;
    }

    public static class Builder implements SysAuditDataBuilder {
    }
}
