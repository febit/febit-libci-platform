/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.pipeline;

import org.febit.libci.core.spec.WorkflowSpec;

@lombok.Getter
@lombok.Setter
public class PipelinePlanOptions {

    private WorkflowSpec.AutoCancel autoCancel;
}
