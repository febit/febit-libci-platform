/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.common.jooq.SearchForm;
import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.model.activity.data.SettingChangedData;
import org.febit.libci.platform.console.model.ci.CiSettingsFilter;
import org.febit.libci.platform.console.repository.dao.CiSettingsDao;
import org.febit.libci.platform.console.repository.dao.GitRepoDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.jmodel.po.CiSettingsPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CiSettingsRepoTest {

    private static final String REPO_NAME = "demo";

    @Mock
    private CiSettingsDao dao;
    @Mock
    private GitRepoDao gitRepoDao;
    @Mock
    private AuthingCache cache;
    @Mock
    private AppAuth auth;
    @Mock
    private Activities activities;
    @Mock
    private ArchivedGuard guard;

    @InjectMocks
    private CiSettingsRepo repo;

    @Captor
    private ArgumentCaptor<ProjectActivityEvent.Builder> eventCaptor;

    private CiSettingsPO poWith(@SuppressWarnings("SameParameterValue") String value) {
        var po = new CiSettingsPO();
        po.setValue(value);
        return po;
    }

    @Test
    void deletePublishesNullFromWhenValueIsNull() {
        var repoId = 9999L;
        var key = CiOption.REPO_DEFAULT_BRANCH;
        var po = poWith(null);
        when(dao.findByRepoKey(repoId, key)).thenReturn(po);
        when(cache.resolveProjectId(ResourceType.GIT_REPO, repoId)).thenReturn(123L);

        repo.delete(repoId, key);

        verify(activities).publish(eventCaptor.capture());
        var data = (SettingChangedData) eventCaptor.getValue().build().data();
        assertNull(data.from());
        assertNull(data.to());
        assertEquals(key.name(), data.setting());
    }

    @Test
    void deletePublishesStringFromWhenValuePresent() {
        var repoId = 9999L;
        var key = CiOption.REPO_DEFAULT_BRANCH;
        var po = poWith("main");
        when(dao.findByRepoKey(repoId, key)).thenReturn(po);
        when(cache.resolveProjectId(ResourceType.GIT_REPO, repoId)).thenReturn(123L);

        repo.delete(repoId, key);

        verify(activities).publish(eventCaptor.capture());
        var data = (SettingChangedData) eventCaptor.getValue().build().data();
        assertEquals("main", data.from());
    }

    @Test
    void deleteSkipsPublishWhenProjectIdMissing() {
        var repoId = 9999L;
        var key = CiOption.REPO_DEFAULT_BRANCH;
        when(dao.findByRepoKey(repoId, key)).thenReturn(poWith("main"));
        when(cache.resolveProjectId(ResourceType.GIT_REPO, repoId)).thenReturn(null);

        repo.delete(repoId, key);

        verify(activities, never()).publish(any());
    }

    @Test
    void upsertPublishesNullFromWhenNoExistingValue() {
        var repoId = 9999L;
        var key = CiOption.REPO_DEFAULT_BRANCH;
        when(dao.findByRepoKey(repoId, key)).thenReturn(null);
        when(cache.resolveProjectId(ResourceType.GIT_REPO, repoId)).thenReturn(123L);
        when(gitRepoDao.findNameById(repoId)).thenReturn(REPO_NAME);

        repo.upsert(repoId, key, "main", auth);

        verify(activities).publish(eventCaptor.capture());
        var event = eventCaptor.getValue().build();
        var data = (SettingChangedData) event.data();
        assertNull(data.from());
        assertEquals("main", data.to());
        assertEquals(REPO_NAME, event.objectLabel());
    }

    @Test
    void upsertProtectedRefsRenderedAsPatternList() {
        var repoId = 9999L;
        var key = CiOption.REPO_PROTECTED_REFS;
        var ref1 = new ProtectedRef();
        ref1.setPattern("main");
        ref1.setMatchType(ProtectedRef.MatchType.EXACT);
        var ref2 = new ProtectedRef();
        ref2.setPattern("dev/");
        ref2.setMatchType(ProtectedRef.MatchType.PREFIX);
        when(dao.findByRepoKey(repoId, key)).thenReturn(null);
        when(cache.resolveProjectId(ResourceType.GIT_REPO, repoId)).thenReturn(123L);

        repo.upsert(repoId, key, List.of(ref1, ref2), auth);

        verify(activities).publish(eventCaptor.capture());
        var data = (SettingChangedData) eventCaptor.getValue().build().data();
        assertEquals("[main, dev/]", data.to());
    }

    @Test
    void deleteRemovesTheRowAndPublishesTheOldValue() {
        var repoId = 9999L;
        var key = CiOption.REPO_DEFAULT_BRANCH;
        var existing = poWith("main");
        existing.setKey(key);
        when(dao.findByRepoKey(repoId, key)).thenReturn(existing);
        when(cache.resolveProjectId(ResourceType.GIT_REPO, repoId)).thenReturn(123L);
        when(gitRepoDao.findNameById(repoId)).thenReturn(REPO_NAME);

        repo.delete(repoId, key);

        verify(dao).deleteByRepoKey(repoId, key);
        verify(activities).publish(eventCaptor.capture());
        var event = eventCaptor.getValue().build();
        var data = (SettingChangedData) event.data();
        assertEquals("main", data.from());
        assertNull(data.to());
        assertEquals(REPO_NAME, event.objectLabel());
    }

    @Test
    void requireThrowsWhenTheSettingIsMissing() {
        var repoId = 9999L;
        when(dao.findByRepoKey(repoId, CiOption.REPO_DEFAULT_BRANCH)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(repoId, CiOption.REPO_DEFAULT_BRANCH))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void listAndSearchReturnTheDaoRows() {
        var po = poWith("main");
        when(dao.listBy(any(CiSettingsFilter.class))).thenReturn(List.of(po));
        when(dao.page(any(Pagination.class), any(SearchForm.class)))
                .thenReturn(Page.of(1, 20, 1, List.of(po)));

        assertThat(repo.list(new CiSettingsFilter())).containsExactly(po);
        assertThat(repo.search(Pagination.of(1, 20), new CiSettingsFilter()).getRows()).containsExactly(po);
    }

    @Test
    void upsertRejectsARepoWithoutAnOwningProject() {
        var repoId = 9999L;
        when(cache.resolveProjectId(ResourceType.GIT_REPO, repoId)).thenReturn(null);

        assertThatThrownBy(() -> repo.upsert(repoId, CiOption.REPO_DEFAULT_BRANCH, "main", auth))
                .isInstanceOf(BusinessException.class);

        verify(dao, never()).upsert(any(), any());
    }

    @Test
    void upsertSkipsTheActivityWhenTheValueIsUnchanged() {
        var repoId = 9999L;
        var key = CiOption.REPO_DEFAULT_BRANCH;
        var existing = poWith("main");
        when(cache.resolveProjectId(ResourceType.GIT_REPO, repoId)).thenReturn(123L);
        when(dao.findByRepoKey(repoId, key)).thenReturn(existing);

        repo.upsert(repoId, key, "main", auth);

        verify(dao).upsert(any(CiSettingsPO.class), any());
        verifyNoInteractions(activities);
    }
}
