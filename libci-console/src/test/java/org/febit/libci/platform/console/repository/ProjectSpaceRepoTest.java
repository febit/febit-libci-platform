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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceCreateForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceFilter;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMoveForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceUpdateForm;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceDao;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectSpaceRepoTest {

    private static final long PARENT_ID = 5L;

    @Mock
    private AppAuth auth;
    @Mock
    private ProjectSpaceDao dao;
    @Mock
    private ProjectDao projectDao;
    @Mock
    private Audits audits;

    @InjectMocks
    private ProjectSpaceRepo repo;

    private static ProjectSpacePO space(long id, Long parentId, String path, String fullPath) {
        var po = new ProjectSpacePO();
        po.setId(id);
        po.setName("space-" + id);
        po.setParentId(parentId);
        po.setPath(path);
        po.setFullPath(fullPath);
        po.setParentIds(parentId == ProjectSpaceRepo.ROOT_SPACE_ID
                ? new Long[]{id}
                : new Long[]{parentId, id});
        return po;
    }

    private static ProjectSpaceCreateForm form(String path) {
        var form = new ProjectSpaceCreateForm();
        form.setName(path);
        form.setPath(path);
        form.setParentId(PARENT_ID);
        return form;
    }

    private static ProjectSpacePO space(long id, Long parentId, String fullPath, Long... parentIds) {
        var po = new ProjectSpacePO();
        po.setId(id);
        po.setName("s" + id);
        po.setParentId(parentId);
        po.setFullPath(fullPath);
        po.setParentIds(parentIds);
        po.setAvatarRevision(0);
        return po;
    }

    @Test
    void requireThrowsWhenTheSpaceIsMissing() {
        when(dao.findById(9L)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(9L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void findByFullPathPassesTheNullableResultThrough() {
        when(dao.findByFullPath("g/p")).thenReturn(null);

        assertThat(repo.findByFullPath("g/p")).isNull();
    }

    @Test
    void searchReturnsProjectSpacePos() {
        when(dao.page(any(Pagination.class), any(SearchForm.class)))
                .thenReturn(Page.of(1, 20, 1, List.of(space(1L, 0L, "p"))));

        var rows = repo.search(Pagination.of(1, 20), new ProjectSpaceFilter()).getRows();

        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst()).isInstanceOf(ProjectSpacePO.class);
    }

    @Test
    void listReturnsProjectSpacePos() {
        when(dao.listBy(any(SearchForm.class))).thenReturn(List.of(space(1L, 0L, "p")));

        assertThat(repo.list(new ProjectSpaceFilter())).hasSize(1)
                .allSatisfy(po -> assertThat(po).isInstanceOf(ProjectSpacePO.class));
    }

    @Test
    void countByPassesThrough() {
        when(dao.countBy(any(ProjectSpaceFilter.class))).thenReturn(2L);

        assertThat(repo.countBy(new ProjectSpaceFilter())).isEqualTo(2L);
    }

    @Test
    void createWithoutAParentPutsTheSpaceAtTheRoot() {
        when(dao.existsByParentIdAndPath(ProjectSpaceRepo.ROOT_SPACE_ID, "g", null)).thenReturn(false);
        doAnswer(inv -> {
            inv.<ProjectSpacePO>getArgument(0).setId(1L);
            return 1;
        }).when(dao).insert(any(ProjectSpacePO.class));
        var form = new ProjectSpaceCreateForm();
        form.setName("g");
        form.setPath("g");

        var po = repo.create(form);

        assertThat(po.getFullPath()).isEqualTo("g");
        assertThat(po.getParentId()).isEqualTo(ProjectSpaceRepo.ROOT_SPACE_ID);
        assertThat(po.getParentIds()).containsExactly(1L);
        assertThat(po.getVisibility()).isEqualTo(Visibility.PRIVATE);
        verify(dao).updateParentIds(eq(1L), any(), any());
        verify(audits).publish(any());
    }

    @Test
    void createUnderAParentExtendsItsParentChain() {
        when(dao.findById(3L)).thenReturn(space(3L, 0L, "g", 9L, 3L));
        when(dao.existsByParentIdAndPath(3L, "child", null)).thenReturn(false);
        doAnswer(inv -> {
            inv.<ProjectSpacePO>getArgument(0).setId(4L);
            return 1;
        }).when(dao).insert(any(ProjectSpacePO.class));
        var form = new ProjectSpaceCreateForm();
        form.setName("child");
        form.setPath("child");
        form.setParentId(3L);

        var po = repo.create(form);

        assertThat(po.getFullPath()).isEqualTo("g/child");
        assertThat(po.getParentIds()).containsExactly(9L, 3L, 4L);
    }

    @Test
    void updateWritesTheBaseFieldsAndPublishes() {
        var before = space(3L, 0L, "g");
        when(dao.findById(3L)).thenReturn(before);
        var form = new ProjectSpaceUpdateForm();
        form.setName("Renamed");

        repo.update(3L, form);

        verify(dao).updateBase(eq(3L), eq("Renamed"), eq(null), any());
        verify(audits).publish(any());
    }

    @Test
    void patchVisibilityRecordsTheTransition() {
        var before = space(3L, 0L, "g");
        before.setVisibility(Visibility.PRIVATE);
        when(dao.findById(3L)).thenReturn(before);

        repo.patchVisibility(3L, Visibility.PUBLIC);

        verify(dao).updateVisibility(eq(3L), eq(Visibility.PUBLIC), any());
    }

    @Test
    void moveRewritesTheParentAndPublishesTheNewPath() {
        var before = space(3L, 0L, "g", "g");
        when(dao.findById(3L)).thenReturn(before);
        when(dao.findById(5L)).thenReturn(space(5L, 0L, "other"));
        when(dao.listSubtreeIds("g")).thenReturn(List.of(3L));
        when(dao.listByParentIds(anyCollection())).thenReturn(List.of());
        var form = new ProjectSpaceMoveForm();
        form.setParentId(5L);

        repo.move(3L, form);

        verify(dao).updateParentId(eq(3L), eq(5L), any());
        verify(audits).publish(any());
    }

    @Test
    void moveRecomputesTheSubtreeForTheServiceToSync() {
        var before = space(3L, 0L, "g", 3L);
        var moved = space(3L, 5L, "g", 3L);
        var parent = space(5L, 0L, "other", 5L);
        var child = space(7L, 3L, "g/child", 3L, 7L);

        when(dao.findById(3L)).thenReturn(before, moved, moved, moved);
        when(dao.findById(5L)).thenReturn(parent);
        when(dao.listSubtreeIds("g")).thenReturn(List.of(3L, 7L));
        when(dao.listByParentIds(anyCollection())).thenReturn(List.of(child), List.of(), List.of(child), List.of());

        var form = new ProjectSpaceMoveForm();
        form.setParentId(5L);

        repo.move(3L, form);
        var affected = repo.listSubtree(3L);

        assertThat(affected).containsExactly(moved, child);
        assertThat(moved.getParentIds()).containsExactly(5L, 3L);
        assertThat(child.getParentIds()).containsExactly(5L, 3L, 7L);
        verify(projectDao, never()).updateRootSpaceIdBySpaceIds(any(), any(), any());
    }

    @Test
    void moveReturnsAnEmptySubtreeWhenTheParentIsGone() {
        var before = space(3L, 0L, "g", "g");
        when(dao.findById(3L)).thenReturn(before, space(3L, 5L, "g", "g"));
        when(dao.findById(5L)).thenReturn(space(5L, 0L, "other", 5L), null, null);
        when(dao.listSubtreeIds("g")).thenReturn(List.of(3L));
        when(dao.listByParentIds(anyCollection())).thenReturn(List.of());

        var form = new ProjectSpaceMoveForm();
        form.setParentId(5L);

        repo.move(3L, form);

        assertThat(repo.listSubtree(3L)).isEmpty();
    }

    @Test
    void moveRejectsMakingTheSpaceItsOwnParent() {
        when(dao.findById(3L)).thenReturn(space(3L, 0L, "g"));
        var form = new ProjectSpaceMoveForm();
        form.setParentId(3L);

        assertThatThrownBy(() -> repo.move(3L, form)).isInstanceOf(BusinessException.class);

        verify(dao, never()).updateParentId(any(), any(), any());
    }

    @Test
    void moveRejectsASubtreeCycle() {
        when(dao.findById(3L)).thenReturn(space(3L, 0L, "g"));
        when(dao.findById(5L)).thenReturn(space(5L, 3L, "g/child"));
        when(dao.listSubtreeIds("g")).thenReturn(List.of(3L, 5L));
        var form = new ProjectSpaceMoveForm();
        form.setParentId(5L);

        assertThatThrownBy(() -> repo.move(3L, form)).isInstanceOf(BusinessException.class);

        verify(dao, never()).updateParentId(any(), any(), any());
    }

    @Test
    void deleteByIdRejectsASpaceThatStillHasProjects() {
        when(dao.findById(3L)).thenReturn(space(3L, 0L, "g"));
        when(dao.listSubtreeIds("g")).thenReturn(List.of(3L));
        when(projectDao.countBySpace(anyCollection())).thenReturn(2L);

        assertThatThrownBy(() -> repo.deleteById(3L)).isInstanceOf(BusinessException.class);

        verify(dao, never()).deleteById(any(), any());
    }

    @Test
    void deleteByIdRejectsANonEmptySubtree() {
        when(dao.findById(3L)).thenReturn(space(3L, 0L, "g"));
        when(dao.listSubtreeIds("g")).thenReturn(List.of(3L, 4L));
        when(projectDao.countBySpace(anyCollection())).thenReturn(0L);

        assertThatThrownBy(() -> repo.deleteById(3L)).isInstanceOf(BusinessException.class);

        verify(dao, never()).deleteById(any(), any());
    }

    @Test
    void deleteByIdRemovesOnlyTheTargetSpace() {
        when(dao.findById(3L)).thenReturn(space(3L, 0L, "g"));
        when(dao.listSubtreeIds("g")).thenReturn(List.of(3L));
        when(projectDao.countBySpace(anyCollection())).thenReturn(0L);

        repo.deleteById(3L);

        verify(dao).deleteById(eq(3L), any());
        verify(dao, never()).deleteByIds(anyCollection(), any());
        verify(audits).publish(any());
    }

    @Test
    void createRejectsPathTakenBySiblingSpace() {
        when(dao.findById(PARENT_ID)).thenReturn(
                space(PARENT_ID, ProjectSpaceRepo.ROOT_SPACE_ID, "group", "group"));
        when(dao.existsByParentIdAndPath(PARENT_ID, "backend", null)).thenReturn(true);

        assertThatThrownBy(() -> repo.create(form("backend")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Project-space path conflict");

        verify(dao, never()).insert(any(ProjectSpacePO.class));
    }

    @Test
    void patchPathRejectsPathTakenBySiblingSpace() {
        when(dao.findById(11L)).thenReturn(
                space(11L, PARENT_ID, "backend", "group/backend"));
        when(dao.existsByParentIdAndPath(PARENT_ID, "taken", 11L)).thenReturn(true);

        assertThatThrownBy(() -> repo.patchPath(11L, "taken"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Project-space path conflict");

        verify(dao, never()).updatePath(any(), any(), any());
    }

    @Test
    void patchPathAllowsKeepingOwnPath() {
        var root = space(11L, ProjectSpaceRepo.ROOT_SPACE_ID, "backend", "backend");
        when(dao.findById(11L)).thenReturn(root);
        when(dao.listByParentIds(anyCollection())).thenReturn(List.of());
        when(dao.existsByParentIdAndPath(ProjectSpaceRepo.ROOT_SPACE_ID, "backend", 11L)).thenReturn(false);

        repo.patchPath(11L, "backend");

        verify(audits).publish(any());
    }

    @Test
    void patchPathToleratesParentSpaceThatBecameInvisible() {
        var child = space(11L, PARENT_ID, "backend", "group/backend");
        when(dao.findById(11L)).thenReturn(child);
        when(dao.findById(PARENT_ID)).thenReturn(null);
        when(dao.listByParentIds(anyCollection())).thenReturn(List.of());
        when(dao.existsByParentIdAndPath(PARENT_ID, "backend", 11L)).thenReturn(false);

        repo.patchPath(11L, "backend");

        verify(audits).publish(any());
        verify(dao, never()).updateStructure(any(), any(), any(), any());
    }
}
