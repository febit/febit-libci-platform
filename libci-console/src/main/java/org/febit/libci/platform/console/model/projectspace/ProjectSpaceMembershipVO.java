/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.libci.platform.common.domain.access.Access;
import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.domain.access.SpaceAccess;
import org.febit.libci.platform.console.model.auth.AccessVO;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

@Schema(description = "A super-admin bypass sets admin while role stays null; otherwise role is non-null")
@lombok.Getter
@lombok.Setter
public class ProjectSpaceMembershipVO {

    private Long spaceId;
    private boolean admin;
    @Nullable
    private ProjectSpaceRole role;
    private List<AccessVO> accesses;

    public static ProjectSpaceMembershipVO of(long spaceId, boolean admin, @Nullable ProjectSpaceRole role) {
        var vo = new ProjectSpaceMembershipVO();
        vo.setSpaceId(spaceId);
        vo.setAdmin(admin);
        vo.setRole(role);
        vo.setAccesses(resolveAccesses(admin, role).stream().map(AccessVO::of).toList());
        return vo;
    }

    private static List<? extends Access> resolveAccesses(boolean admin, @Nullable ProjectSpaceRole role) {
        if (admin) {
            return Arrays.asList(SpaceAccess.values());
        }
        return role == null ? List.of() : List.copyOf(role.getAccesses());
    }
}
