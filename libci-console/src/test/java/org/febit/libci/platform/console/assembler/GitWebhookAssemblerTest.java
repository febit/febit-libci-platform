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

import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.model.git.GitWebhookVO;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitWebhookAssemblerTest {

    @Mock
    private SiteProps siteProps;

    @InjectMocks
    private GitWebhookAssembler assembler;

    @Test
    void fillAllSetsTheSameUrlOnEveryVo() {
        when(siteProps.webhookUrl()).thenReturn("https://ci/hooks");
        var first = new GitWebhookVO();
        var second = new GitWebhookVO();

        assembler.fillAll(List.of(first, second));

        assertEquals("https://ci/hooks", first.getUrl());
        assertEquals("https://ci/hooks", second.getUrl());
    }

    @Test
    void voMapsTheRowAndFillsTheUrl() {
        when(siteProps.webhookUrl()).thenReturn("https://ci/hooks");
        var po = new GitWebhookPO();
        po.setId(55L);
        po.setRepoId(3L);
        po.setName("push hook");
        po.setEnabled(true);

        var vo = assembler.vo(po);

        assertEquals(Long.valueOf(55L), vo.getWebhookId());
        assertEquals(Long.valueOf(3L), vo.getRepoId());
        assertEquals("push hook", vo.getName());
        assertEquals(Boolean.TRUE, vo.getEnabled());
        assertEquals("https://ci/hooks", vo.getUrl());
        assertEquals("https://ci/hooks", assembler.vo(List.of(po)).get(0).getUrl());
    }
}
