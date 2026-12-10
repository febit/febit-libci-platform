/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import java.util.List;

/**
 * @param nextAfter {@code null} on the last page
 */
public record PipelinePage(List<PipelineStateVO> rows, String nextAfter) {
}
