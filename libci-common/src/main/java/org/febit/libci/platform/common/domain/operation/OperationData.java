/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Implementations must never carry secret values: payloads are persisted and exposed to readers.
 */
public interface OperationData {

    @JsonProperty("type")
    OperationType type();
}
