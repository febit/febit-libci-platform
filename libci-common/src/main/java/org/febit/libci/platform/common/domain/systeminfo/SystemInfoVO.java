/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.systeminfo;

import java.util.List;

public record SystemInfoVO(
        @lombok.NonNull List<SystemInfoCategoryVO> categories
) {
}
