/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import org.febit.libci.platform.common.domain.auth.ResourceType;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum SpaceAccess implements Access {

    VIEW,
    MANAGE_SETTINGS,
    MOVE,
    CREATE_CHILD,
    CREATE_PROJECT,
    ;

    @Override
    public ResourceType resource() {
        return ResourceType.SPACE;
    }
}
