/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.activity;

import org.febit.lang.IEnumNameValued;

import org.febit.libci.platform.common.domain.operation.ObjectType;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum ProjectActivityObjectType implements ObjectType, IEnumNameValued {

    PROJECT,
    PIPELINE,
    JOB,
    MEMBER,
    VARIABLE,
    GIT_REPO,
    RUNNER,
    WEBHOOK,
    ;
}
