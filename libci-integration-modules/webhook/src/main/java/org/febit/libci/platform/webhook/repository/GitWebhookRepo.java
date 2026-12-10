/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository;

import org.springframework.stereotype.Repository;

import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.webhook.repository.dao.GitWebhookDao;

import org.jspecify.annotations.Nullable;

@Repository
@lombok.RequiredArgsConstructor
public class GitWebhookRepo {

    private final GitWebhookDao dao;

    @Nullable
    public GitWebhookPO findById(Long id) {
        return dao.findById(id);
    }
}
