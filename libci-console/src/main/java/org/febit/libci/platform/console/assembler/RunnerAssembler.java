/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.aware.RunnerAware;
import org.febit.libci.platform.console.model.lite.RunnerLiteVO;
import org.febit.libci.platform.console.model.runner.RunnerBasicVO;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceVO;
import org.febit.libci.platform.console.model.runner.RunnerVO;
import org.febit.libci.platform.console.repository.dao.RunnerDao;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

@Service
public class RunnerAssembler {

    private final SubjectNames subjectNames;
    private final ProjectAssembler projectAssembler;
    private final GitRepoAssembler gitRepoAssembler;
    private final LiteAssembler<RunnerAware, Long, RunnerPO, RunnerLiteVO> delegate;

    public RunnerAssembler(
            RunnerDao runnerDao,
            SubjectNames subjectNames,
            ProjectAssembler projectAssembler,
            GitRepoAssembler gitRepoAssembler
    ) {
        this.subjectNames = subjectNames;
        this.projectAssembler = projectAssembler;
        this.gitRepoAssembler = gitRepoAssembler;
        this.delegate = LiteAssembler.<RunnerAware, Long, RunnerPO, RunnerLiteVO>builder()
                .idExtractor(RunnerAware::getRunnerId)
                .liteSetter(RunnerAware::setRunner)
                .lister(runnerDao::listByIds)
                .toLite(RunnerLiteVO::of)
                .keyOf(RunnerPO::getId)
                .build();
    }

    public void fill(@Nullable RunnerAware aware) {
        delegate.fill(aware);
    }

    public void fillAll(@Nullable Collection<? extends RunnerAware> collection) {
        delegate.fillAll(collection);
    }

    public RunnerVO vo(RunnerPO po) {
        var vo = RunnerVO.of(po);
        var rows = List.of(vo);
        fillProjectAndGitRepo(rows);
        fillCreatedByName(rows);
        return vo;
    }

    public RunnerBasicVO basicVO(RunnerPO po) {
        return RunnerBasicVO.of(po);
    }

    public RunnerMaintenanceVO maintenanceVO(RunnerPO po) {
        return RunnerMaintenanceVO.of(po);
    }

    public List<RunnerVO> vo(List<RunnerPO> pos) {
        var vos = Lists.collect(pos, RunnerVO::of);
        fillProjectAndGitRepo(vos);
        fillCreatedByName(vos);
        return vos;
    }

    public Page<RunnerVO> vo(Page<RunnerPO> page) {
        var result = page.map(RunnerVO::of);
        fillProjectAndGitRepo(result.getRows());
        fillCreatedByName(result.getRows());
        return result;
    }

    private void fillProjectAndGitRepo(List<RunnerVO> vos) {
        if (vos.isEmpty()) {
            return;
        }
        projectAssembler.fillAll(vos);
        gitRepoAssembler.fillAll(vos);
    }

    private void fillCreatedByName(List<RunnerVO> rows) {
        if (rows.isEmpty()) {
            return;
        }
        var identities = rows.stream()
                .map(RunnerVO::getCreatedBy)
                .filter(Objects::nonNull)
                .toList();
        if (identities.isEmpty()) {
            return;
        }
        var names = subjectNames.displayNames(identities);
        for (var vo : rows) {
            vo.setCreatedByName(names.get(vo.getCreatedBy()));
        }
    }

    public RunnerLiteVO liteVO(RunnerPO po) {
        return RunnerLiteVO.of(po);
    }

    public List<RunnerLiteVO> liteVO(List<RunnerPO> pos) {
        return Lists.collect(pos, RunnerLiteVO::of);
    }

    public Page<RunnerLiteVO> liteVO(Page<RunnerPO> page) {
        return page.map(RunnerLiteVO::of);
    }
}
