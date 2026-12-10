/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.console.assembler.GitInstanceAssembler;
import org.febit.libci.platform.console.model.git.GitInstanceUpdateForm;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitInstanceAdminApiTest {

    private static final Long INSTANCE_ID = 9602L;

    @Mock
    private GitInstanceRepo repo;
    @Mock
    private GitInstanceCache gitInstanceCache;
    @Mock
    private GitInstanceAssembler assembler;

    @InjectMocks
    private GitInstanceAdminApi api;

    @Test
    void updateEvictsBaseUrlCacheAfterRepoWrite() {
        var form = new GitInstanceUpdateForm();
        when(repo.require(INSTANCE_ID)).thenReturn(new GitInstancePO());

        api.update(INSTANCE_ID, form);

        var ordered = inOrder(repo, gitInstanceCache);
        ordered.verify(repo).update(INSTANCE_ID, form);
        ordered.verify(gitInstanceCache).evict(INSTANCE_ID);
    }
}
