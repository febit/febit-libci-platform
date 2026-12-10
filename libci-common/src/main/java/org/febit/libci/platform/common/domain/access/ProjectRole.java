/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import org.febit.lang.IEnumNameValued;

import java.util.HashSet;
import java.util.Set;

@lombok.Getter
public enum ProjectRole implements IEnumNameValued {

    MAINTAINER(maintainerAccesses()),

    OWNER(plus(maintainerAccesses(), ProjectAccess.DELETE)),

    DEVELOPER(
            ProjectAccess.VIEW,
            GitRepoAccess.VIEW,
            RunnerAccess.VIEW,
            RunnerAccess.MANAGE,
            GitRepoAccess.EDIT_CI_SETTINGS,
            GitRepoAccess.MANAGE_VARS,
            GitRepoAccess.TRIGGER_PIPELINE,
            PipelineAccess.VIEW,
            PipelineAccess.TRIGGER,
            PipelinePlanAccess.VIEW,
            JobAccess.VIEW,
            JobAccess.CONTROL
    ),
    VIEWER(
            ProjectAccess.VIEW,
            RunnerAccess.VIEW,
            GitRepoAccess.VIEW,
            PipelineAccess.VIEW,
            PipelinePlanAccess.VIEW,
            JobAccess.VIEW
    ),
    ;

    private final Set<Access> accesses;

    ProjectRole(Access... accesses) {
        this.accesses = Set.of(accesses);
    }

    ProjectRole(Set<Access> accesses) {
        this.accesses = Set.copyOf(accesses);
    }

    private static Set<Access> maintainerAccesses() {
        return Set.of(
                ProjectAccess.VIEW,
                GitRepoAccess.VIEW,
                RunnerAccess.VIEW,
                RunnerAccess.MANAGE,
                GitRepoAccess.EDIT_CI_SETTINGS,
                GitRepoAccess.MANAGE_VARS,
                GitRepoAccess.TRIGGER_PIPELINE,
                GitRepoAccess.MANAGE_INTEGRATION,
                PipelineAccess.TRIGGER,
                PipelineAccess.MANAGE,
                PipelineAccess.VIEW,
                PipelinePlanAccess.VIEW,
                JobAccess.VIEW,
                JobAccess.CONTROL,
                ProjectAccess.MANAGE_MEMBERS,
                ProjectAccess.MANAGE_SETTINGS,
                ProjectAccess.MANAGE_VARIABLES
        );
    }

    private static Set<Access> plus(Set<Access> base, Access extra) {
        var result = new HashSet<>(base);
        result.add(extra);
        return Set.copyOf(result);
    }

    public boolean has(Access access) {
        return accesses.contains(access);
    }
}
