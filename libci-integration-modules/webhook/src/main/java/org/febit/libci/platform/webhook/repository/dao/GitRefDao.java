/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.GitRefPO;
import org.febit.libci.platform.jmodel.record.GitRefRecord;
import org.febit.libci.platform.jmodel.table.TGitRef;

import java.time.Instant;

@Repository
public class GitRefDao extends BaseReadWriteDao<TGitRef, GitRefPO, Long, GitRefRecord> {

    public GitRefDao(Configuration conf) {
        super(conf);
    }

    public void upsert(GitRefPO po) {
        var now = Instant.now();
        dsl().insertInto(T)
                .columns(
                        T.REPO_ID,
                        T.PROJECT_ID,
                        T.KIND,
                        T.NAME,
                        T.COMMIT_SHA,
                        T.COMMIT_TITLE,
                        T.COMMIT_AUTHOR,
                        T.COMMITTED_AT,
                        T.LAST_SEEN_AT,
                        T.CREATED_AT,
                        T.UPDATED_AT
                )
                .values(
                        DSL.val(po.getRepoId()),
                        DSL.val(po.getProjectId()),
                        DSL.val(po.getKind(), T.KIND),
                        DSL.val(po.getName()),
                        DSL.val(po.getCommitSha()),
                        DSL.val(po.getCommitTitle(), T.COMMIT_TITLE),
                        DSL.val(po.getCommitAuthor(), T.COMMIT_AUTHOR),
                        DSL.val(po.getCommittedAt(), T.COMMITTED_AT),
                        DSL.val(now, T.LAST_SEEN_AT),
                        DSL.val(now, T.CREATED_AT),
                        DSL.val(now, T.UPDATED_AT)
                )
                .onConflict(T.REPO_ID, T.KIND, T.NAME)
                .doUpdate()
                .set(T.COMMIT_SHA, DSL.excluded(T.COMMIT_SHA))
                .set(T.COMMIT_TITLE, DSL.excluded(T.COMMIT_TITLE))
                .set(T.COMMIT_AUTHOR, DSL.excluded(T.COMMIT_AUTHOR))
                .set(T.COMMITTED_AT, DSL.excluded(T.COMMITTED_AT))
                .set(T.LAST_SEEN_AT, DSL.excluded(T.LAST_SEEN_AT))
                .set(T.UPDATED_AT, DSL.excluded(T.UPDATED_AT))
                .execute();
    }

    public void deleteRef(Long repoId, GitRefKind kind, String name) {
        dsl().deleteFrom(T)
                .where(DSL.and(
                        T.REPO_ID.eq(repoId),
                        T.KIND.eq(kind),
                        T.NAME.eq(name)
                ))
                .execute();
    }
}
