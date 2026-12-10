/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;
import org.febit.libci.platform.console.model.git.GitWebhookConfigVO;
import org.febit.libci.platform.console.model.project.ProjectBasicVO;
import org.febit.libci.platform.console.model.project.ProjectPathVO;
import org.febit.libci.platform.console.model.project.ProjectVisibilityVO;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceBasicVO;
import org.febit.libci.platform.console.model.runner.RunnerBasicVO;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceVO;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.jmodel.po.ProjectPO;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConsolePartVOTest {

    @Test
    void projectBasicVOOfMapsOnlyBasicFields() {
        var po = new ProjectPO();
        po.setName("project");
        po.setDescription("desc");

        var vo = ProjectBasicVO.of(po);

        assertEquals("project", vo.getName());
        assertEquals("desc", vo.getDescription());
    }

    @Test
    void projectVisibilityVOOfMapsOnlyVisibility() {
        var po = new ProjectPO();
        po.setVisibility(Visibility.PUBLIC);

        assertEquals(Visibility.PUBLIC, ProjectVisibilityVO.of(po).getVisibility());
    }

    @Test
    void projectPathVOOfMapsOnlyPath() {
        var po = new ProjectPO();
        po.setPath("space/project");

        assertEquals("space/project", ProjectPathVO.of(po).getPath());
    }

    @Test
    void projectSpaceBasicVOOfMapsOnlyBasicFields() {
        var po = new ProjectSpacePO();
        po.setId(12L);
        po.setName("space");
        po.setDescription("desc");

        var vo = ProjectSpaceBasicVO.of(po);

        assertEquals(12L, vo.getId());
        assertEquals("space", vo.getName());
        assertEquals("desc", vo.getDescription());
    }

    @Test
    void runnerBasicVOOfMapsOnlyBasicFields() {
        var po = new RunnerPO();
        po.setId(34L);
        po.setName("runner");
        po.setAccessLevel(RunnerAccessLevel.REF_PROTECTED);
        po.setRunUntagged(true);
        po.setTimeoutMaxSec(90);
        po.setTags(List.of("docker"));
        po.setDescription("desc");

        var vo = RunnerBasicVO.of(po);

        assertEquals(34L, vo.getId());
        assertEquals("runner", vo.getName());
        assertEquals(RunnerAccessLevel.REF_PROTECTED, vo.getAccessLevel());
        assertEquals(true, vo.getRunUntagged());
        assertEquals(90, vo.getTimeoutMaxSec());
        assertEquals(List.of("docker"), vo.getTags());
        assertEquals("desc", vo.getDescription());
    }

    @Test
    void runnerMaintenanceVOOfMapsOnlyMaintenanceFields() {
        var po = new RunnerPO();
        po.setId(34L);
        po.setEnabled(true);
        po.setLocked(false);
        po.setMaintenanceNote("note");

        var vo = RunnerMaintenanceVO.of(po);

        assertEquals(34L, vo.getId());
        assertEquals(true, vo.getEnabled());
        assertEquals(false, vo.getLocked());
        assertEquals("note", vo.getMaintenanceNote());
    }

    @Test
    void webhookConfigVOOfMapsOnlyConfigFields() {
        var po = new GitWebhookPO();
        po.setId(56L);
        po.setName("hook");

        var vo = GitWebhookConfigVO.of(po);

        assertEquals(56L, vo.getWebhookId());
        assertEquals("hook", vo.getName());
    }
}
