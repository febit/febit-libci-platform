/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.credential.CredentialUsage;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.console.model.iam.IssuedCredentialAdminVO;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class IssuedCredentialAssemblerTest {

    private final ProjectAssembler projectAssembler = mock();
    private final GitRepoAssembler gitRepoAssembler = mock();
    private final RunnerAssembler runnerAssembler = mock();
    private final IssuedCredentialAssembler assembler =
            new IssuedCredentialAssembler(projectAssembler, gitRepoAssembler, runnerAssembler);

    private static IssuedCredentialPO credential() {
        var po = new IssuedCredentialPO();
        po.setId(42L);
        po.setName("token");
        po.setScopeType(IssuedCredentialScope.ACCOUNT);
        po.setScopeId("1");
        return po;
    }

    @Test
    void adminVOMapsTheRow() {
        var vo = assembler.adminVO(credential());

        assertThat(vo.getId()).isEqualTo(42L);
        assertThat(vo.getName()).isEqualTo("token");
        assertThat(vo.getScopeType()).isEqualTo(IssuedCredentialScope.ACCOUNT);
        assertThat(vo.getScopeId()).isEqualTo("1");
    }

    @Test
    void adminVOMapsEveryRow() {
        assertThat(assembler.adminVO(List.of(credential())))
                .extracting(IssuedCredentialAdminVO::getId, IssuedCredentialAdminVO::getName)
                .containsExactly(tuple(42L, "token"));
    }

    @Test
    void adminVOMapsPageWithUsage() {
        var page = Page.of(1, 20, 1, List.of(credential()));
        var usage = Map.of(42L, new CredentialUsage(1_700_000_000_000L, 5));

        var result = assembler.adminVO(page, usage);

        assertThat(result.getRows())
                .extracting(IssuedCredentialAdminVO::getHitsLastHour)
                .containsExactly(5L);
    }

    @Test
    void adminVOFillsEmbeddedEntitiesForEveryRow() {
        assembler.adminVO(List.of(credential()));

        verify(projectAssembler).fillAll(any());
        verify(gitRepoAssembler).fillAll(any());
        verify(runnerAssembler).fillAll(any());
    }

    @Test
    void awareIdsFollowTheEntityType() {
        var projectCredential = credential();
        projectCredential.setScopeType(IssuedCredentialScope.PROJECT);
        projectCredential.setScopeId("42");
        var projectVO = assembler.adminVO(projectCredential);
        assertThat(projectVO.getProjectId()).isEqualTo(42L);
        assertThat(projectVO.getGitRepoId()).isNull();

        var gitRepoCredential = credential();
        gitRepoCredential.setScopeType(IssuedCredentialScope.GIT_REPO);
        gitRepoCredential.setScopeId("17");
        var gitRepoVO = assembler.adminVO(gitRepoCredential);
        assertThat(gitRepoVO.getGitRepoId()).isEqualTo(17L);
        assertThat(gitRepoVO.getProjectId()).isNull();

        var runnerCredential = credential();
        runnerCredential.setSubjectType(IssuedCredentialSubjectType.RUNNER);
        runnerCredential.setSubjectId("7");
        assertThat(assembler.adminVO(runnerCredential).getRunnerId()).isEqualTo(7L);
    }
}
