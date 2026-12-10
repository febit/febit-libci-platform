/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.bus.OnAppEvent;
import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.common.domain.git.event.Commit;
import org.febit.libci.platform.common.domain.git.event.GitEvent;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.TagEvent;
import org.febit.libci.platform.common.git.GitRefs;
import org.febit.libci.platform.common.util.Texts;
import org.febit.libci.platform.jmodel.po.GitRefPO;
import org.febit.libci.platform.webhook.repository.GitCommitRepo;
import org.febit.libci.platform.webhook.repository.GitRefRepo;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class GitRefPersistService {

    private final GitCommitRepo commitRepo;
    private final GitRefRepo refRepo;

    private static @Nullable RefTarget refTargetOf(String ref) {
        var kind = GitRefs.kindOf(ref);
        if (kind == null) {
            return null;
        }
        return new RefTarget(kind, GitRefs.shortName(ref));
    }

    @OnAppEvent
    @Transactional(rollbackFor = Exception.class)
    public void handle(PushEvent event) {
        var head = event.headCommit();
        if (head != null) {
            commitRepo.upsert(event.gitRepoId(), head);
            log.trace("[WebhookEvent] Commit upserted repo={} commit={}", event.gitRepoId(), head.id());
        }
        var branch = event.branch();
        var target = refTargetOf(branch.ref());
        if (target == null) {
            log.warn("[WebhookEvent] Unclassifiable push ref repo={} ref={}", event.gitRepoId(), branch.ref());
            return;
        }
        var sha = branch.sha();
        if (sha == null) {
            log.debug("[WebhookEvent] Ref deleted repo={} ref={}", event.gitRepoId(), branch.ref());
            refRepo.deleteRef(event.gitRepoId(), target.kind(), target.name());
            return;
        }
        archiveRef(event, target, sha, head);
    }

    @OnAppEvent
    public void handle(TagEvent event) {
        var tag = event.tag();
        var name = GitRefs.shortName(tag.ref());
        var sha = tag.sha();
        if (sha == null) {
            log.debug("[WebhookEvent] Tag ref deleted repo={} ref={}", event.gitRepoId(), tag.ref());
            refRepo.deleteRef(event.gitRepoId(), GitRefKind.TAG, name);
            return;
        }
        archiveRef(event, new RefTarget(GitRefKind.TAG, name), sha, event.headCommit());
    }

    private void archiveRef(GitEvent event, RefTarget target, String commitSha, @Nullable Commit head) {
        var projectId = event.context().projectId();
        if (projectId == null) {
            log.warn(
                    "[WebhookEvent] Skip ref archive: event carries no project repo={} webhookId={}",
                    event.gitRepoId(), event.webhookId()
            );
            return;
        }
        var committer = head == null ? null
                : nvl(head.committer(), head.author());

        var po = new GitRefPO();
        po.setRepoId(event.gitRepoId());
        po.setProjectId(projectId);
        po.setKind(target.kind());
        po.setName(target.name());
        po.setCommitSha(commitSha);
        po.setCommitTitle(head == null ? null : Texts.firstLine(head.message()));
        po.setCommitAuthor(committer == null ? null : committer.name());
        po.setCommittedAt(head == null ? null : head.timestamp());
        refRepo.upsert(po);
        log.trace("[WebhookEvent] Ref upserted repo={} kind={} name={} sha={}",
                event.gitRepoId(), target.kind(), target.name(), commitSha);
    }

    private record RefTarget(GitRefKind kind, String name) {
    }
}
