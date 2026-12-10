/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.domain.access.SpaceAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.util.ConsoleErrors;

import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;

@Service
@lombok.RequiredArgsConstructor
@Accessors(fluent = true)
public class ProjectSpaceAuthing {

    @lombok.Getter
    public final SpaceDomain space = new SpaceDomain();

    private final AppAuth auth;
    private final AuthingCache cache;
    private final PermissionAuthService permissionAuthService;

    public boolean isAdmin() {
        return permissionAuthService.isAdmin(auth);
    }

    public long accountId() {
        var accountId = Auths.accountIdOf(auth);
        if (accountId == null) {
            throw ConsoleErrors.CONSOLE_ACCESS_DENIED.exception("No account behind subject: {0}", auth.identifier());
        }
        return accountId;
    }

    public void requireAdmin() {
        ConsoleErrors.CONSOLE_ACCESS_DENIED.whenFalse(isAdmin(), "Admin required");
    }

    @Nullable
    public ProjectSpaceRole myRole(long spaceId) {
        var accountId = Auths.accountIdOf(auth);
        return accountId == null ? null : cache.spaceRoleOf(spaceId, accountId);
    }

    public final class SpaceDomain {

        public void ensure(SpaceAccess access, long spaceId) {
            ConsoleErrors.CONSOLE_ACCESS_DENIED.whenFalse(
                    has(access, spaceId),
                    "No access {0} on space {1}",
                    access.getValue(), spaceId
            );
        }

        public boolean has(SpaceAccess access, long spaceId) {
            if (isAdmin()) {
                return true;
            }
            var accountId = Auths.accountIdOf(auth);
            if (accountId == null) {
                return false;
            }
            var role = cache.spaceRoleOf(spaceId, accountId);
            return role != null && role.has(access);
        }
    }
}
