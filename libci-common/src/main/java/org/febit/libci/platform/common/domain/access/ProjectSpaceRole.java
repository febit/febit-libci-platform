/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import com.fasterxml.jackson.annotation.JsonCreator;
import org.febit.lang.IEnumNameValued;
import org.febit.lang.util.Maps;

import java.util.Map;
import java.util.Set;

@lombok.Getter
public enum ProjectSpaceRole implements IEnumNameValued {

    OWNER(
            3,
            SpaceAccess.VIEW,
            SpaceAccess.MANAGE_SETTINGS,
            SpaceAccess.MOVE,
            SpaceAccess.CREATE_CHILD,
            SpaceAccess.CREATE_PROJECT
    ),
    MAINTAINER(
            2,
            SpaceAccess.VIEW,
            SpaceAccess.MANAGE_SETTINGS,
            SpaceAccess.CREATE_PROJECT
    ),
    USER(
            0,
            SpaceAccess.VIEW
    ),
    ;

    public static final Set<ProjectSpaceRole> ADMIN_ROLES = Set.of(OWNER, MAINTAINER);
    private static final Map<String, ProjectSpaceRole> MAPPING =
            Maps.mappingMultiKeys(values(), ProjectSpaceRole::name);
    private final int level;
    private final Set<Access> accesses;

    ProjectSpaceRole(int level, Access... accesses) {
        this.level = level;
        this.accesses = Set.of(accesses);
    }

    public static ProjectSpaceRole higher(ProjectSpaceRole a, ProjectSpaceRole b) {
        return a.level >= b.level ? a : b;
    }

    @JsonCreator
    public static ProjectSpaceRole of(String value) {
        return MAPPING.get(value);
    }

    public boolean has(Access access) {
        return accesses.contains(access);
    }
}
