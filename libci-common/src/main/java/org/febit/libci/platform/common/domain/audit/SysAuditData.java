/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.audit;

import com.fasterxml.jackson.annotation.JsonProperty;

import org.febit.libci.platform.common.domain.operation.OperationData;

public interface SysAuditData extends OperationData {

    @Override
    @JsonProperty("type")
    SysAuditType type();
}
