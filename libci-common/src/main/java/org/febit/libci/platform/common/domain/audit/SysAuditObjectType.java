/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.audit;

import org.febit.lang.IEnumNameValued;

import org.febit.libci.platform.common.domain.operation.ObjectType;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum SysAuditObjectType implements ObjectType, IEnumNameValued {

    ACCOUNT,
    SPACE,
    MEMBER,
    PROJECT,
    GIT_INSTANCE,
    SYSTEM_VARIABLE,
    RUNNER,
    PIPELINE,
    JOB,
    ;
}
