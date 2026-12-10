/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.activity.data;

import org.febit.libci.platform.common.activity.ProjectActivityDataBuilder;
import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.domain.activity.ProjectActivityData;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;

import lombok.extern.jackson.Jacksonized;

import java.util.List;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record MemberRoleChangedData(
        long memberId,
        @lombok.NonNull List<ProjectRole> roleFrom,
        @lombok.NonNull List<ProjectRole> roleTo
) implements ProjectActivityData {

    @Override
    public ProjectActivityType type() {
        return ProjectActivityType.MEMBER_ROLE_CHANGED;
    }

    public static class Builder implements ProjectActivityDataBuilder {
    }
}
