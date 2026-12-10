/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.aware.ProjectAware;
import org.febit.libci.platform.console.model.lite.ProjectLiteVO;
import org.febit.libci.platform.console.model.project.ProjectBasicVO;
import org.febit.libci.platform.console.model.project.ProjectPathVO;
import org.febit.libci.platform.console.model.project.ProjectVO;
import org.febit.libci.platform.console.model.project.ProjectVisibilityVO;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.jmodel.po.ProjectPO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

@Service
public class ProjectAssembler {

    private final LiteAssembler<ProjectAware, Long, ProjectPO, ProjectLiteVO> delegate;
    private final ProjectSpaceAssembler spaceAssembler;

    public ProjectAssembler(ProjectDao projectDao, ProjectSpaceAssembler spaceAssembler) {
        this.spaceAssembler = spaceAssembler;
        this.delegate = LiteAssembler.<ProjectAware, Long, ProjectPO, ProjectLiteVO>builder()
                .idExtractor(ProjectAware::getProjectId)
                .liteSetter(ProjectAware::setProject)
                .lister(projectDao::listByIds)
                .toLite(ProjectLiteVO::of)
                .keyOf(ProjectPO::getId)
                .build();
    }

    public void fill(@Nullable ProjectAware aware) {
        delegate.fill(aware);
    }

    public void fillAll(@Nullable Collection<? extends ProjectAware> collection) {
        delegate.fillAll(collection);
    }

    public ProjectVO vo(ProjectPO po) {
        var vo = ProjectVO.of(po);
        spaceAssembler.fill(vo);
        return vo;
    }

    public ProjectBasicVO basicVO(ProjectPO po) {
        return ProjectBasicVO.of(po);
    }

    public ProjectVisibilityVO visibilityVO(ProjectPO po) {
        return ProjectVisibilityVO.of(po);
    }

    public ProjectPathVO pathVO(ProjectPO po) {
        return ProjectPathVO.of(po);
    }

    public List<ProjectVO> vo(List<ProjectPO> pos) {
        var vos = Lists.collect(pos, ProjectVO::of);
        spaceAssembler.fillAll(vos);
        return vos;
    }

    public Page<ProjectVO> vo(Page<ProjectPO> page) {
        var result = page.map(ProjectVO::of);
        spaceAssembler.fillAll(result.getRows());
        return result;
    }

    public ProjectLiteVO liteVO(ProjectPO po) {
        return ProjectLiteVO.of(po);
    }

    public List<ProjectLiteVO> liteVO(List<ProjectPO> pos) {
        return Lists.collect(pos, ProjectLiteVO::of);
    }

    public Page<ProjectLiteVO> liteVO(Page<ProjectPO> page) {
        return page.map(ProjectLiteVO::of);
    }
}
