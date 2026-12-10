/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceDao;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AvatarBindingsTest {

    private static final long ID = 7L;

    private final AccountDao accountDao = mock(AccountDao.class);
    private final ProjectDao projectDao = mock(ProjectDao.class);
    private final ProjectSpaceDao spaceDao = mock(ProjectSpaceDao.class);
    private final Activities activities = mock(Activities.class);
    private final AvatarBindings bindings = new AvatarBindings(accountDao, projectDao, spaceDao, activities);

    @Test
    void bindsEachOwnerToItsDao() {
        assertSame(accountDao, bindings.get(AvatarOwner.ACCOUNT).dao());
        assertSame(projectDao, bindings.get(AvatarOwner.PROJECT).dao());
        assertSame(spaceDao, bindings.get(AvatarOwner.PROJECT_SPACE).dao());
    }

    @Test
    void everyOwnerHasBinding() {
        var owners = AvatarOwner.values();
        assertTrue(owners.length >= 3, "owner 清单不能为空，护栏不能空转");

        for (var owner : owners) {
            assertNotNull(bindings.get(owner), "缺少 owner 绑定: " + owner);
        }
    }

    @Test
    void publishesProjectActivityOnApply() {
        when(projectDao.getName(ID)).thenReturn("libci");

        bindings.get(AvatarOwner.PROJECT).afterApply(ID);

        verify(projectDao).getName(ID);
        verify(activities).publish(any(ProjectActivityEvent.Builder.class));
    }

    @Test
    void otherOwnersDoNotPublishActivity() {
        bindings.get(AvatarOwner.ACCOUNT).afterApply(ID);
        bindings.get(AvatarOwner.PROJECT_SPACE).afterApply(ID);

        verifyNoInteractions(activities);
    }
}
