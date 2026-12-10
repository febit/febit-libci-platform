/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.AccountPO;
import org.febit.libci.platform.jmodel.po.CiVariablePO;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.ProjectPO;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ObjectRefTest {

    private static final UUID UUID_ID = UUID.fromString("3b2f2a4e-3333-4d4c-9b95-2e1c3a7f9c32");
    private static final Long NUMBER_ID = 9101L;

    @Test
    void keepsNullableIdAndLabel() {
        assertEquals(new ObjectRef("11", "label"), ObjectRef.of("11", "label"));
        assertEquals(new ObjectRef(null, null), ObjectRef.of((String) null, null));
    }

    @Test
    void nullNumberIdStaysNull() {
        assertNull(ObjectRef.of((Number) null, "label").id());
    }

    @Test
    void nullUuidIdStaysNull() {
        assertNull(ObjectRef.of((UUID) null, "label").id());
    }

    @Test
    void stringifiesNumberId() {
        assertEquals(new ObjectRef("42", "label"), ObjectRef.of(42, "label"));
    }

    @Test
    void stringifiesUuidId() {
        assertEquals(new ObjectRef(UUID_ID.toString(), "label"), ObjectRef.of(UUID_ID, "label"));
    }

    @Test
    void fromPipelinePoLabelsIid() {
        var po = new PipelinePO();
        po.setId(11L);
        po.setIid(3);

        assertEquals(new ObjectRef("11", "#3"), ObjectRef.of(po));
    }

    @Test
    void fromProjectPoLabelsName() {
        var po = new ProjectPO();
        po.setId(7L);
        po.setName("proj");

        assertEquals(new ObjectRef("7", "proj"), ObjectRef.of(po));
    }

    @Test
    void fromCiVariablePoLabelsKey() {
        var po = new CiVariablePO();
        po.setId(21L);
        po.setKey("TOKEN");

        assertEquals(new ObjectRef("21", "TOKEN"), ObjectRef.of(po));
    }

    @Test
    void fromGitRepoPoLabelsName() {
        var po = new GitRepoPO();
        po.setId(NUMBER_ID);
        po.setName("group/repo");

        assertEquals(new ObjectRef(NUMBER_ID.toString(), "group/repo"), ObjectRef.of(po));
    }

    @Test
    void fromRunnerPoLabelsName() {
        var po = new RunnerPO();
        po.setId(31L);
        po.setName("runner-1");

        assertEquals(new ObjectRef("31", "runner-1"), ObjectRef.of(po));
    }

    @Test
    void fromAccountPoLabelsUsername() {
        var po = new AccountPO();
        po.setId(41L);
        po.setUsername("alice");

        assertEquals(new ObjectRef("41", "alice"), ObjectRef.of(po));
    }

    @Test
    void fromGitInstancePoLabelsName() {
        var po = new GitInstancePO();
        po.setId(NUMBER_ID);
        po.setName("gitea");

        assertEquals(new ObjectRef(NUMBER_ID.toString(), "gitea"), ObjectRef.of(po));
    }

    @Test
    void fromProjectSpacePoLabelsName() {
        var po = new ProjectSpacePO();
        po.setId(51L);
        po.setName("space");

        assertEquals(new ObjectRef("51", "space"), ObjectRef.of(po));
    }
}
