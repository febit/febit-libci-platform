/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.git.GitRepoSourceAttrs;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GitRepoPartVOTest {

    @Test
    void basicVOOfMapsOnlyBasicFields() {
        var po = new GitRepoPO();
        po.setName("repo");
        po.setPath("group/repo");
        po.setDescription("desc");
        po.setCmdbUid("cmdb-1");

        var vo = GitRepoBasicVO.of(po);

        assertEquals("repo", vo.getName());
        assertEquals("group/repo", vo.getPath());
        assertEquals("desc", vo.getDescription());
        assertEquals("cmdb-1", vo.getCmdbUid());
    }

    @Test
    void urlsVOOfMapsOnlyUrls() {
        var po = new GitRepoPO();
        po.setUrlSsh("git@ssh:group/repo.git");
        po.setUrlHttp("http://host/group/repo.git");
        po.setUrlHttps("https://host/group/repo.git");

        var vo = GitRepoUrlsVO.of(po);

        assertEquals("git@ssh:group/repo.git", vo.getSsh());
        assertEquals("http://host/group/repo.git", vo.getHttp());
        assertEquals("https://host/group/repo.git", vo.getHttps());
    }

    @Test
    void sourceAttrsVOOfMapsOnlySourceAttrs() {
        var attrs = new GitRepoSourceAttrs();
        attrs.setRepoId(77L);
        attrs.setNamespaceId(3L);
        attrs.setNamespacePath("group");
        attrs.setRootNamespaceId(1L);
        attrs.setRootNamespacePath("root");
        attrs.setOrgId(2L);
        attrs.setOrgPath("org");
        attrs.setHomeUrl("https://host/group");
        var po = new GitRepoPO();
        po.setSourceAttrs(attrs);

        var vo = GitRepoSourceAttrsVO.of(po);

        assertEquals(77L, vo.getRepoId());
        assertEquals(3L, vo.getNamespaceId());
        assertEquals("group", vo.getNamespacePath());
        assertEquals(1L, vo.getRootNamespaceId());
        assertEquals("root", vo.getRootNamespacePath());
        assertEquals(2L, vo.getOrgId());
        assertEquals("org", vo.getOrgPath());
        assertEquals("https://host/group", vo.getHomeUrl());
    }

    @Test
    void sourceAttrsVOOfLeavesFieldsNullWhenAbsent() {
        var vo = GitRepoSourceAttrsVO.of(new GitRepoPO());

        assertNull(vo.getRepoId());
        assertNull(vo.getNamespaceId());
        assertNull(vo.getHomeUrl());
    }
}
