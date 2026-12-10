/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.repository.dao.StageDao;
import org.febit.libci.platform.jmodel.po.StagePO;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

@Repository
@lombok.RequiredArgsConstructor
public class StageRepo {

    private final AppAuth auth;
    private final StageDao dao;

    @Nullable
    public Long findProjectIdById(UUID id) {
        return dao.findProjectIdById(id);
    }

    public List<StagePO> listByPipelineId(Long pipelineId) {
        return dao.listByPipelineId(pipelineId);
    }
}
