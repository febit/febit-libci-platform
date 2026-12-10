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
import org.febit.libci.platform.console.repository.dao.GitRepoStarDao;

import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * The star always belongs to the signed-in account, never to an id carried by the request.
 */
@ExtendWith(MockitoExtension.class)
class GitRepoStarRepoTest {

    private static final Long REPO_ID = 9101L;

    @Mock
    private AppAuth auth;
    @Mock
    private GitRepoStarDao dao;

    @InjectMocks
    private GitRepoStarRepo repo;

    @BeforeEach
    void signedInAsAccount() {
        lenient().when(auth.kind()).thenReturn(SubjectKind.USER);
    }

    @Test
    void addStarsForTheSignedInAccount() {
        when(auth.sid()).thenReturn(9L);

        repo.add(REPO_ID);

        verify(dao).insertIfAbsent(9L, REPO_ID);
        verifyNoMoreInteractions(dao);
    }

    @Test
    void removeUnstarsForTheSignedInAccount() {
        when(auth.sid()).thenReturn(9L);

        repo.remove(REPO_ID);

        verify(dao).deleteByAccountAndRepo(9L, REPO_ID);
        verifyNoMoreInteractions(dao);
    }
}
