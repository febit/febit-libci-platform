/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.apache.commons.lang3.StringUtils;
import org.febit.boot.util.Errors;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.domain.pin.PinTargetType;
import org.febit.libci.platform.console.repository.dao.GitRepoDao;
import org.febit.libci.platform.console.repository.dao.PinDao;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.po.ProjectPO;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Repository
@lombok.RequiredArgsConstructor
public class PinRepo {

    private final AppAuth auth;
    private final PinDao dao;
    private final ProjectDao projectDao;
    private final GitRepoDao gitRepoDao;

    private static <T, V> List<V> collectInOrder(List<T> ids, Map<T, V> byId) {
        return ids.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .toList();
    }

    public List<ProjectPO> listAsProjects(String scene) {
        var ids = PinTargetType.PROJECT.<List<Long>>convert(
                dao.findTargetsByAccountTypeScene(accountId(), PinTargetType.PROJECT, scene)
        );
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        var byId = Maps.mapping(
                projectDao.listByIds(ids),
                ProjectPO::getId,
                po -> po
        );
        return collectInOrder(ids, byId);
    }

    public List<GitRepoPO> listAsGitRepos(String scene) {
        var ids = PinTargetType.GIT_REPO.<List<Long>>convert(
                dao.findTargetsByAccountTypeScene(accountId(), PinTargetType.GIT_REPO, scene)
        );
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        var byId = Maps.mapping(
                gitRepoDao.listByIds(ids),
                GitRepoPO::getId,
                po -> po
        );
        return collectInOrder(ids, byId);
    }

    public void requireGitReposInProject(long projectId, Collection<Long> gitRepoIds) {
        var distinct = new LinkedHashSet<>(gitRepoIds);
        if (distinct.isEmpty()) {
            return;
        }
        var idsInProject = Set.copyOf(dao.findGitRepoIdsByProject(projectId, distinct));
        for (var id : distinct) {
            Errors.BAD_REQUEST.whenFalse(
                    idsInProject.contains(id),
                    "Git repo {0} is not in project {1}", id, projectId
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void put(PinTargetType type, String scene, Collection<?> targetIds) {
        Errors.BAD_REQUEST.whenFalse(!StringUtils.isBlank(scene), "Pin scene must not be blank: {0}", type);
        var typed = type.<List<?>>convert(
                new LinkedHashSet<>(targetIds)
        );
        if (typed == null || typed.isEmpty()) {
            dao.deleteByAccountTypeScene(accountId(), type, scene);
            return;
        }
        dao.upsertTargets(accountId(), type, scene, typed);
    }

    private Long accountId() {
        Errors.FORBIDDEN.whenFalse(
                auth.kind() == SubjectKind.USER,
                "Unsupported subject kind: {0}", auth.kind()
        );
        return auth.sid();
    }
}
