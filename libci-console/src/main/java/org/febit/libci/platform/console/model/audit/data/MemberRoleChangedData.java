/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit.data;

import org.febit.libci.platform.common.audit.SysAuditDataBuilder;
import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.domain.audit.SysAuditData;
import org.febit.libci.platform.common.domain.audit.SysAuditType;

import lombok.extern.jackson.Jacksonized;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record MemberRoleChangedData(
        long memberId,
        @lombok.NonNull String spaceName,
        @lombok.NonNull ProjectSpaceRole roleFrom,
        @lombok.NonNull ProjectSpaceRole roleTo
) implements SysAuditData {

    @Override
    public SysAuditType type() {
        return SysAuditType.MEMBER_ROLE_CHANGED;
    }

    public static class Builder implements SysAuditDataBuilder {
    }
}
