/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.activity.ProjectActivityDailyVO;
import org.febit.libci.platform.console.model.activity.ProjectActivityVO;
import org.febit.libci.platform.jmodel.po.ProjectActivityPO;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class ProjectActivityAssembler {

    private final SubjectNames subjectNames;

    public ProjectActivityAssembler(SubjectNames subjectNames) {
        this.subjectNames = subjectNames;
    }

    public KeysetPage<ProjectActivityVO, UUID> vo(KeysetPage<ProjectActivityPO, UUID> page) {
        var rows = page.rows();
        var refs = rows.stream()
                .map(ProjectActivityPO::getActorRef)
                .filter(Objects::nonNull)
                .filter(ref -> !ref.isBlank())
                .toList();
        var names = subjectNames.displayNames(refs);
        var vos = rows.stream()
                .map(po -> ProjectActivityVO.of(po, names.get(po.getActorRef())))
                .toList();
        return new KeysetPage<>(vos, page.nextAfter());
    }

    public List<ProjectActivityDailyVO> vo(Map<LocalDate, Integer> counts) {
        return counts.entrySet().stream()
                .map(entry -> ProjectActivityDailyVO.of(entry.getKey(), entry.getValue()))
                .toList();
    }
}
