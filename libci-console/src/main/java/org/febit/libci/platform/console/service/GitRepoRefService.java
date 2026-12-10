/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.git.GitDataSource;
import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.console.assembler.GitRefAssembler;
import org.febit.libci.platform.console.model.ref.GitRefFilter;
import org.febit.libci.platform.console.model.ref.GitRefListVO;
import org.febit.libci.platform.console.model.ref.GitRefQueryForm;
import org.febit.libci.platform.console.model.ref.GitRefVO;
import org.febit.libci.platform.console.repository.GitRefRepo;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.console.util.PageUtils;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Service
@lombok.RequiredArgsConstructor
public class GitRepoRefService {

    private static final int DEFAULT_LIMIT = 100;

    private final GitRepoRepo gitRepoRepo;
    private final GitRefRepo refRepo;
    private final RemoteRepoReadService remoteReadService;
    private final GitRefAssembler refAssembler;

    public GitRefListVO list(Long repoId, GitRefQueryForm form, @Nullable Integer limit) {
        var po = gitRepoRepo.require(repoId);
        var rowsLimit = PageUtils.clampSize(nvl(limit, DEFAULT_LIMIT));
        var q = StringUtils.trimToNull(form.getQ());
        var target = form.getSource() == GitDataSource.LOCAL ? null : remoteReadService.tryResolveTarget(po);
        if (form.getSource() == GitDataSource.REMOTE && target == null) {
            throw ConsoleErrors.CONSOLE_REMOTE_SOURCE_UNAVAILABLE.exception(
                    "Remote source is unavailable for repo {0}", po.getId());
        }
        var source = target == null ? GitDataSource.LOCAL : GitDataSource.REMOTE;
        var rows = switch (source) {
            case LOCAL -> local(po.getId(), form.getKind(), q, rowsLimit);
            case REMOTE -> remote(po, target, form.getKind(), q, rowsLimit);
        };
        var vo = new GitRefListVO();
        vo.setSource(source);
        vo.setRows(rows);
        return vo;
    }

    private List<GitRefVO> local(Long repoId, @Nullable GitRefKind kind, @Nullable String q, int limit) {
        var filter = new GitRefFilter();
        filter.setRepoId(repoId);
        filter.setKind(kind);
        if (q != null) {
            filter.setQ(q);
        }
        return refAssembler.vo(refRepo.list(filter, limit));
    }

    private List<GitRefVO> remote(
            GitRepoPO po,
            RemoteRepoTarget target,
            @Nullable GitRefKind kind,
            @Nullable String q,
            int limit
    ) {
        var rows = refAssembler.vo(remoteReadService.listRefs(po, target, kind, q));
        return rows.size() <= limit ? rows : new ArrayList<>(rows.subList(0, limit));
    }
}
