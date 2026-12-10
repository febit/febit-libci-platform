/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.git.GitDataSource;
import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.console.assembler.GitRefAssembler;
import org.febit.libci.platform.console.model.ref.GitRefFilter;
import org.febit.libci.platform.console.model.ref.GitRefQueryForm;
import org.febit.libci.platform.console.model.ref.GitRefVO;
import org.febit.libci.platform.console.repository.GitRefRepo;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.jmodel.po.GitRefPO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import java.util.List;
import java.util.stream.IntStream;

import static org.febit.libci.platform.test.support.BusinessExceptionAssertions.assertBusinessFailure;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitRepoRefServiceTest {

    private static final Long REPO_ID = 9101L;

    @Mock
    private GitRepoRepo gitRepoRepo;
    @Mock
    private GitRefRepo refRepo;
    @Mock
    private RemoteRepoReadService remoteReadService;
    @Mock
    private GitRefAssembler refAssembler;

    @InjectMocks
    private GitRepoRefService service;

    private static GitRepoPO repo() {
        var po = new GitRepoPO();
        po.setId(REPO_ID);
        return po;
    }

    private static GitRefPO refPo(String name) {
        var po = new GitRefPO();
        po.setName(name);
        return po;
    }

    private static GitRefVO ref(String name) {
        var vo = new GitRefVO();
        vo.setName(name);
        return vo;
    }

    @Test
    void omittedSourceFallsBackToLocalWithNormalizedQueryAndDefaultLimit() {
        when(gitRepoRepo.require(REPO_ID)).thenReturn(repo());
        when(remoteReadService.tryResolveTarget(any())).thenReturn(null);
        var stored = List.<GitRefPO>of();
        when(refRepo.list(any(), eq(100))).thenReturn(stored);
        when(refAssembler.vo(stored)).thenReturn(List.of());
        var form = new GitRefQueryForm();
        form.setQ("   ");
        form.setKind(GitRefKind.BRANCH);

        var result = service.list(REPO_ID, form, null);

        assertEquals(GitDataSource.LOCAL, result.getSource());
        var filter = ArgumentCaptor.forClass(GitRefFilter.class);
        verify(refRepo).list(filter.capture(), eq(100));
        assertEquals(REPO_ID, filter.getValue().getRepoId());
        assertEquals(GitRefKind.BRANCH, filter.getValue().getKind());
        assertNull(filter.getValue().getQ());
    }

    @Test
    void explicitRemoteRejectsUnavailableSource() {
        when(gitRepoRepo.require(REPO_ID)).thenReturn(repo());
        when(remoteReadService.tryResolveTarget(any())).thenReturn(null);
        var form = new GitRefQueryForm();
        form.setSource(GitDataSource.REMOTE);

        assertBusinessFailure("CONSOLE_REMOTE_SOURCE_UNAVAILABLE", () -> service.list(REPO_ID, form, null));
        verifyNoInteractions(refRepo);
    }

    @Test
    void explicitRemoteHonorsLimit() {
        var po = repo();
        var subject = Mockito.mock(RemoteRepoTarget.class);
        when(gitRepoRepo.require(REPO_ID)).thenReturn(po);
        when(remoteReadService.tryResolveTarget(po)).thenReturn(subject);
        var stored = IntStream.range(0, 5).mapToObj(i -> refPo("ref-" + i)).toList();
        var rows = IntStream.range(0, 5).mapToObj(i -> ref("ref-" + i)).toList();
        when(remoteReadService.listRefs(po, subject, null, null)).thenReturn(stored);
        when(refAssembler.vo(stored)).thenReturn(rows);
        var form = new GitRefQueryForm();
        form.setSource(GitDataSource.REMOTE);

        var result = service.list(REPO_ID, form, 3);

        assertEquals(GitDataSource.REMOTE, result.getSource());
        assertEquals(List.of("ref-0", "ref-1", "ref-2"), result.getRows().stream().map(GitRefVO::getName).toList());
        verify(remoteReadService).listRefs(po, subject, null, null);
        verifyNoInteractions(refRepo);
    }
}
