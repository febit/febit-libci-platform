/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.activity;

import com.fasterxml.jackson.annotation.JsonProperty;

import org.febit.libci.platform.common.domain.operation.OperationData;

public interface ProjectActivityData extends OperationData {

    @Override
    @JsonProperty("type")
    ProjectActivityType type();
}
