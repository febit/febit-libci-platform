/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.console.model.git.GitEventLogFilter;
import org.febit.libci.platform.console.repository.dao.GitEventLogDao;
import org.febit.libci.platform.jmodel.po.GitEventLogPO;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitEventLogRepoTest {

    private static final UUID DELIVERY_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d1");

    @Mock
    private GitEventLogDao dao;

    @InjectMocks
    private GitEventLogRepo repo;

    @Test
    void searchReturnsTheDaoRowsAsAPage() {
        var form = new GitEventLogFilter();
        form.setWebhookId(7L);

        var po = new GitEventLogPO();
        po.setId(DELIVERY_ID);
        po.setResponseHttpStatus(200);
        when(dao.keyset(20, form)).thenReturn(List.of(po));

        var page = repo.search(20, form);

        assertEquals(1, page.rows().size());
        assertEquals(DELIVERY_ID, page.rows().getFirst().getId());
    }
}
