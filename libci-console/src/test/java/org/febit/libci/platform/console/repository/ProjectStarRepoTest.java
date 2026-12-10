/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.console.repository.dao.ProjectStarDao;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * The star always belongs to the signed-in account, never to an id carried by the request.
 */
@ExtendWith(MockitoExtension.class)
class ProjectStarRepoTest {

    @Mock
    private AppAuth auth;
    @Mock
    private ProjectStarDao dao;

    @InjectMocks
    private ProjectStarRepo repo;

    @BeforeEach
    void signedInAsAccount() {
        lenient().when(auth.kind()).thenReturn(SubjectKind.USER);
    }

    @Test
    void addStarsForTheSignedInAccount() {
        when(auth.sid()).thenReturn(9L);

        repo.add(1L);

        verify(dao).insertIfAbsent(9L, 1L);
        verifyNoMoreInteractions(dao);
    }

    @Test
    void removeUnstarsForTheSignedInAccount() {
        when(auth.sid()).thenReturn(9L);

        repo.remove(1L);

        verify(dao).deleteByAccountAndProject(9L, 1L);
        verifyNoMoreInteractions(dao);
    }

    @Test
    void rejectsMachineSubject() {
        when(auth.kind()).thenReturn(SubjectKind.RUNNER);

        assertThrows(RuntimeException.class, () -> repo.add(1L));
    }
}
