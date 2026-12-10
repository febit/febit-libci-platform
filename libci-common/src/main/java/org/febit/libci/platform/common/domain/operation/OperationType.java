/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

public interface OperationType {

    ObjectType objectType();

    OperationAction action();

    OperationOutcome outcome();

    OperationSeverity severity();
}
