/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.springframework.stereotype.Repository;

import org.febit.libci.platform.console.model.git.GitWebhookVO;
import org.febit.libci.platform.console.service.FixtureService;

import java.util.List;

@Repository
public class FixtureRepo {

    private final FixtureService service;

    public FixtureRepo(FixtureService service) {
        this.service = service;
    }

    public GitWebhookVO badReturn() {
        return null;
    }

    public List<GitWebhookVO> badGenericReturn() {
        return List.of();
    }
}
