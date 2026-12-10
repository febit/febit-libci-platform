/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.console.model.runner.RunnerVO;
import org.febit.libci.platform.console.repository.dao.RunnerDao;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunnerAssemblerTest {

    @Mock
    private RunnerDao runnerDao;
    @Mock
    private SubjectNames subjectNames;
    @Mock
    private ProjectAssembler projectAssembler;
    @Mock
    private GitRepoAssembler gitRepoAssembler;

    private RunnerAssembler assembler() {
        return new RunnerAssembler(runnerDao, subjectNames, projectAssembler, gitRepoAssembler);
    }

    private static RunnerPO po() {
        var po = new RunnerPO();
        po.setId(7L);
        po.setCreatedBy("account:3");
        return po;
    }

    @Test
    void voFillsCreatedByNameForSingle() {
        when(subjectNames.displayNames(any())).thenReturn(Map.of("account:3", "Alice"));

        var vo = assembler().vo(po());

        assertEquals("Alice", vo.getCreatedByName());
    }

    @Test
    void voFillsCreatedByNameForList() {
        when(subjectNames.displayNames(any())).thenReturn(Map.of("account:3", "Alice"));

        var vos = assembler().vo(List.of(po(), po()));

        assertEquals(List.of("Alice", "Alice"), vos.stream().map(RunnerVO::getCreatedByName).toList());
    }
}
