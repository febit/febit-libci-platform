/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit.data;

import org.febit.lang.IEnumNameValued;

import org.febit.libci.platform.common.audit.SysAuditDataBuilder;
import org.febit.libci.platform.common.domain.audit.SysAuditData;
import org.febit.libci.platform.common.domain.audit.SysAuditType;

import lombok.extern.jackson.Jacksonized;

/*
 * Retained only to read audit rows written by earlier versions. Do not publish it.
 */
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record LoginFailedData(
        @lombok.NonNull String username,
        @lombok.NonNull Reason reason
) implements SysAuditData {

    public enum Reason implements IEnumNameValued {

        NOT_FOUND,
        PASSWORD_NOT_SET,
        BAD_PASSWORD,
        BOT_LOGIN_FORBIDDEN,
        MFA_INVALID,
        ;
    }

    @Override
    public SysAuditType type() {
        return SysAuditType.AUTH_LOGIN_FAILED;
    }

    public static class Builder implements SysAuditDataBuilder {
    }
}
