/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.aware.ProjectSpaceAware;
import org.febit.libci.platform.console.model.lite.ProjectSpaceLiteVO;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceBasicVO;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceVO;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceDao;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

@Service
public class ProjectSpaceAssembler {

    private final LiteAssembler<ProjectSpaceAware, Long, ProjectSpacePO, ProjectSpaceLiteVO> delegate;

    public ProjectSpaceAssembler(ProjectSpaceDao projectSpaceDao) {
        this.delegate = LiteAssembler.<ProjectSpaceAware, Long, ProjectSpacePO, ProjectSpaceLiteVO>builder()
                .idExtractor(ProjectSpaceAware::getSpaceId)
                .liteSetter(ProjectSpaceAware::setSpace)
                .lister(projectSpaceDao::listByIds)
                .toLite(ProjectSpaceLiteVO::of)
                .keyOf(ProjectSpacePO::getId)
                .build();
    }

    public void fill(@Nullable ProjectSpaceAware aware) {
        delegate.fill(aware);
    }

    public void fillAll(@Nullable Collection<? extends ProjectSpaceAware> collection) {
        delegate.fillAll(collection);
    }

    public ProjectSpaceVO vo(ProjectSpacePO po) {
        return ProjectSpaceVO.of(po);
    }

    public ProjectSpaceBasicVO basicVO(ProjectSpacePO po) {
        return ProjectSpaceBasicVO.of(po);
    }

    public List<ProjectSpaceVO> vo(List<ProjectSpacePO> pos) {
        return Lists.collect(pos, ProjectSpaceVO::of);
    }

    public Page<ProjectSpaceVO> vo(Page<ProjectSpacePO> page) {
        return page.map(ProjectSpaceVO::of);
    }

    public ProjectSpaceLiteVO liteVO(ProjectSpacePO po) {
        return ProjectSpaceLiteVO.of(po);
    }

    public List<ProjectSpaceLiteVO> liteVO(List<ProjectSpacePO> pos) {
        return Lists.collect(pos, ProjectSpaceLiteVO::of);
    }

    public Page<ProjectSpaceLiteVO> liteVO(Page<ProjectSpacePO> page) {
        return page.map(ProjectSpaceLiteVO::of);
    }
}
