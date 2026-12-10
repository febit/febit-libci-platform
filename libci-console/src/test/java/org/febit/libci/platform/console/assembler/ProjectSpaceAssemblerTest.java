/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.console.model.aware.ProjectSpaceAware;
import org.febit.libci.platform.console.model.lite.ProjectSpaceLiteVO;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceDao;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectSpaceAssemblerTest {

    @Mock
    private ProjectSpaceDao dao;

    @InjectMocks
    private ProjectSpaceAssembler assembler;

    private static ProjectSpacePO space(long id, String name) {
        var po = new ProjectSpacePO();
        po.setId(id);
        po.setName(name);
        po.setAvatarRevision(0);
        return po;
    }

    @Test
    void fillAllIgnoresNullOrEmptyList() {
        assembler.fillAll(null);
        assembler.fillAll(List.of());

        verifyNoInteractions(dao);
    }

    @Test
    void fillAllSkipsLookupWhenNoSpaceId() {
        assembler.fillAll(List.of(new TestAware(null), new TestAware(null)));

        verifyNoInteractions(dao);
    }

    @Test
    void fillAllResolvesSpaces() {
        when(dao.listByIds(Set.of(11L, 12L))).thenReturn(List.of(space(11L, "alpha")));
        var hit = new TestAware(11L);
        var miss = new TestAware(12L);

        assembler.fillAll(List.of(hit, miss));

        assertNotNull(hit.space);
        assertEquals(11L, hit.space.getId());
        assertEquals("alpha", hit.space.getName());
        assertNull(miss.space);
    }

    @Test
    void fillAllFillsDuplicateAwarenesses() {
        when(dao.listByIds(Set.of(11L))).thenReturn(List.of(space(11L, "alpha")));
        var first = new TestAware(11L);
        var second = new TestAware(11L);

        assembler.fillAll(List.of(first, second));

        assertEquals("alpha", first.space.getName());
        assertEquals("alpha", second.space.getName());
    }

    static class TestAware implements ProjectSpaceAware {

        private final Long spaceId;

        private ProjectSpaceLiteVO space;

        TestAware(Long spaceId) {
            this.spaceId = spaceId;
        }

        @Override
        public Long getSpaceId() {
            return spaceId;
        }

        @Override
        public void setSpace(ProjectSpaceLiteVO space) {
            this.space = space;
        }
    }
}
