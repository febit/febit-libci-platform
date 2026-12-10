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
public record MemberAddedData(
        long memberId,
        @lombok.NonNull List<ProjectRole> role
) implements ProjectActivityData {

    @Override
    public ProjectActivityType type() {
        return ProjectActivityType.MEMBER_ADDED;
    }

    public static class Builder implements ProjectActivityDataBuilder {
    }
}
