/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import org.febit.libci.platform.common.domain.auth.ResourceType;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum PipelineAccess implements Access {

    VIEW,
    TRIGGER,
    MANAGE,
    ;

    @Override
    public ResourceType resource() {
        return ResourceType.PIPELINE;
    }
}
