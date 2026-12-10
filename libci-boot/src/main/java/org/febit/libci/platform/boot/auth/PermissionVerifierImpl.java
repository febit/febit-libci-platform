/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.febit.boot.permission.PermissionItem;
import org.febit.boot.permission.PermissionVerifier;
import org.febit.lang.util.Sets;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.auth.AccountAuthCache;
import org.febit.libci.platform.common.auth.AccountAuthContext;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.auth.PermissionCodes;
import org.febit.libci.platform.common.domain.auth.AppAuth;

import org.jspecify.annotations.Nullable;

import java.util.Collection;

@Component
@lombok.RequiredArgsConstructor
public class PermissionVerifierImpl implements PermissionVerifier<AppAuth>, PermissionAuthService {

    private final AccountAuthCache authCache;

    @Override
    public boolean check(AppAuth auth, Collection<String> permissions) {
        if (permissions.isEmpty() || !auth.kind().isAccount()) {
            return false;
        }
        var context = authContext(auth);
        if (context == null || !context.canAuthenticate()) {
            return false;
        }
        return permissions.stream().anyMatch(context.permissions()::contains);
    }

    @Override
    public boolean isAllow(AppAuth auth, Collection<PermissionItem> allows) {
        if (Auths.isAnonymous(auth) || allows.isEmpty()) {
            return false;
        }

        var codes = Sets.collect(allows, PermissionItem::code);
        var scoped = PermissionCodes.implicitOf(auth.kind());
        if (scoped != null) {
            // Machine subjects hold their code implicitly and their sid lives in its own id space: consulting the
            // account tables here would let runner / webhook id N inherit account N's grants.
            return codes.contains(scoped);
        }

        if (!auth.kind().isAccount()
                || codes.stream().anyMatch(PermissionCodes.WORKLOAD_CODES::contains)) {
            return false;
        }
        var context = authContext(auth);
        if (context == null || !context.canAuthenticate()) {
            return false;
        }
        if (codes.contains(PermissionCodes.BASIC_USER)) {
            return true;
        }
        return context.permissions().contains(PermissionCodes.ADMIN)
                || codes.stream().anyMatch(context.permissions()::contains);
    }

    private @Nullable AccountAuthContext authContext(AppAuth auth) {
        var sid = auth.sid();
        return sid == null ? null : authCache.load(sid);
    }
}
