/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.febit.libci.platform.common.domain.auth.AppAuth;

import java.util.Collection;
import java.util.List;

public interface PermissionAuthService {

    boolean check(AppAuth auth, Collection<String> permissions);

    default boolean isAdmin(AppAuth auth) {
        return check(auth,
                List.of(PermissionCodes.ADMIN)
        );
    }
}
