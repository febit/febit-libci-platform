/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.domain.git.CommitStats;
import org.febit.libci.platform.jmodel.po.GitCommitPO;
import org.febit.libci.platform.workflow.repository.dao.GitCommitDao;

import lombok.extern.slf4j.Slf4j;

import java.time.Instant;

import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_AUTHOR_EMAIL;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_AUTHOR_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_MESSAGE;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHORT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_TIMESTAMP;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_TITLE;

@Slf4j
@Repository
@lombok.RequiredArgsConstructor
public class GitCommitRepo {

    private final GitCommitDao dao;

    @Transactional(rollbackFor = Exception.class)
    public GitCommitPO ensure(Long repoId, VarsHeap<?> inputs) {
        var po = new GitCommitPO();
        po.setRepoId(repoId);
        po.setSha(CI_COMMIT_SHA.require(inputs));
        po.setShortSha(CI_COMMIT_SHORT_SHA.require(inputs));
        po.setTitle(CI_COMMIT_TITLE.require(inputs));
        po.setMessage(CI_COMMIT_MESSAGE.require(inputs));
        po.setAuthorName(CI_COMMIT_AUTHOR_NAME.require(inputs));
        po.setAuthorEmail(CI_COMMIT_AUTHOR_EMAIL.require(inputs));
        po.setAuthoredAt(Instant.parse(CI_COMMIT_TIMESTAMP.require(inputs)));
        po.setStats(new CommitStats());
        po.setCreatedAt(Instant.now());
        dao.insertIgnore(po);
        return po;
    }
}
