/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.console.model.activity.data.ProjectAvatarChangedData;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceDao;

import java.util.Map;
import java.util.Objects;

@Component
public class AvatarBindings {

    private final Map<AvatarOwner, AvatarBinding> bindings;

    public AvatarBindings(
            AccountDao accountDao,
            ProjectDao projectDao,
            ProjectSpaceDao projectSpaceDao,
            Activities activities
    ) {
        this.bindings = Map.of(
                AvatarOwner.ACCOUNT, new AvatarBinding(accountDao, id -> {}),
                AvatarOwner.PROJECT, new AvatarBinding(projectDao, id -> activities.publish(
                        ProjectAvatarChangedData.builder()
                                .toEvent(id, ObjectRef.of(id, projectDao.getName(id)))
                )),
                AvatarOwner.PROJECT_SPACE, new AvatarBinding(projectSpaceDao, id -> {})
        );
    }

    public AvatarBinding get(AvatarOwner owner) {
        return Objects.requireNonNull(bindings.get(owner));
    }
}
