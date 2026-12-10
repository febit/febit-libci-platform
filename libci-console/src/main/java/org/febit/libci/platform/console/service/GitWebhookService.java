/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.git.RefMatcher;
import org.febit.libci.platform.console.model.git.GitWebhookPreviewForm;
import org.febit.libci.platform.console.model.git.GitWebhookPreviewVO;
import org.febit.libci.platform.console.repository.GitRepoRepo;

import java.util.stream.Stream;

@Service
@lombok.RequiredArgsConstructor
public class GitWebhookService {

    private final GitRepoRepo gitRepoRepo;

    public GitWebhookPreviewVO preview(Long repoId, GitWebhookPreviewForm form) {
        gitRepoRepo.require(repoId);
        var rules = Stream.concat(
                RefMatcher.configuredRules(form.getRefsInclude()).stream(),
                RefMatcher.configuredRules(form.getRefsExclude()).stream()
        ).toList();
        var invalidRegex = rules.stream().anyMatch(ProtectedRef::hasInvalidRegex);
        var vo = new GitWebhookPreviewVO();
        vo.setInvalidRegex(invalidRegex);
        vo.setResult(invalidRegex
                ? RefMatcher.Classification.NONE
                : RefMatcher.classify(form.getRefsInclude(), form.getRefsExclude(), form.getRef()));
        return vo;
    }
}
