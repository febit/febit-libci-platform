/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.springframework.stereotype.Repository;

import org.febit.libci.platform.jmodel.po.CiSettingsPO;
import org.febit.libci.platform.workflow.repository.dao.CiSettingsDao;

import java.util.List;

@Repository
@lombok.RequiredArgsConstructor
public class CiSettingsRepo {

    private final CiSettingsDao dao;

    public List<CiSettingsPO> listByRepoId(Long repoId) {
        return dao.listByRepoId(repoId);
    }

}
