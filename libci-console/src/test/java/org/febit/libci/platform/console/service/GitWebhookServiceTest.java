/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.git.RefMatcher;
import org.febit.libci.platform.console.model.git.GitWebhookPreviewForm;
import org.febit.libci.platform.console.repository.GitRepoRepo;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class GitWebhookServiceTest {

    private static final Long REPO_ID = 3L;

    @Mock
    private GitRepoRepo gitRepoRepo;

    @InjectMocks
    private GitWebhookService service;

    @Test
    void previewChecksRepoAndClassifiesTheRef() {
        var include = new ProtectedRef();
        include.setMatchType(ProtectedRef.MatchType.EXACT);
        include.setPattern("main");
        var form = new GitWebhookPreviewForm();
        form.setRefsInclude(List.of(include));
        form.setRef("main");

        var vo = service.preview(REPO_ID, form);

        verify(gitRepoRepo).require(REPO_ID);
        assertFalse(vo.isInvalidRegex());
        assertEquals(RefMatcher.Classification.INCLUDE, vo.getResult());
    }

    @Test
    void previewMarksInvalidRegexAndSkipsClassification() {
        var exclude = new ProtectedRef();
        exclude.setMatchType(ProtectedRef.MatchType.REGEX);
        exclude.setPattern("[");
        var form = new GitWebhookPreviewForm();
        form.setRefsExclude(List.of(exclude));
        form.setRef("main");

        var vo = service.preview(REPO_ID, form);

        assertTrue(vo.isInvalidRegex());
        assertEquals(RefMatcher.Classification.NONE, vo.getResult());
    }
}
