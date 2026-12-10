/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.console.AppTestBase;
import org.febit.libci.platform.jmodel.po.ProjectPO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Tag("integration")
class ProjectDaoIntegrationTest extends AppTestBase {

    @Autowired
    ProjectDao projectDao;

    @Test
    void realPostgresRoundTripThroughSpringContext() {
        var po = new ProjectPO();
        po.setSpaceId(10L);
        po.setRootSpaceId(10L);
        po.setName("it");
        po.setPath("it");
        po.setFullPath("g/it");
        po.setCreatedBy("it");
        po.setUpdatedBy("it");

        projectDao.insert(po);

        var saved = projectDao.findByFullPath("g/it");
        assertNotNull(saved);
        assertEquals("it", saved.getName());
        assertEquals(Visibility.PRIVATE, saved.getVisibility());
        assertNotNull(saved.getId());
    }
}
