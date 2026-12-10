/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.febit.lang.IEnumNameValued;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum OperationOutcome implements IEnumNameValued {

    SUCCESS,
    FAILURE,
    ;
}
