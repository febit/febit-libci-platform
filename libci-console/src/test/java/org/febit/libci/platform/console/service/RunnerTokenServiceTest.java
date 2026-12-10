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

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.credential.RunnerCredentialScope;
import org.febit.libci.platform.common.credential.RunnerTokenIssuer;
import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.model.runner.ScopedRunnerStub;
import org.febit.libci.platform.console.repository.RunnerRepo;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunnerTokenServiceTest {

    private static final long RUNNER_ID = 1L;

    @Mock
    private Audits audits;
    @Mock
    private RunnerTokenIssuer issuer;
    @Mock
    private RunnerRepo runnerRepo;
    @Mock
    private ArchivedGuard guard;

    @InjectMocks
    private RunnerTokenService service;

    private static RunnerPO runner(RunnerScope scope) {
        var po = new RunnerPO();
        po.setId(RUNNER_ID);
        po.setName("runner-1");
        po.setScope(scope);
        return po;
    }

    private static RunnerTokenVO token() {
        return RunnerTokenVO.builder()
                .id(RUNNER_ID)
                .token(SecretString.of("tok"))
                .tokenExpiresAt(Instant.parse("2026-01-01T00:10:00Z"))
                .build();
    }

    @Test
    void rotatesThroughTheIssuerAndAuditsSystemRunners() {
        var token = token();
        when(issuer.rotate(RUNNER_ID, "runner-1", null)).thenReturn(token);
        when(runnerRepo.require(ScopedRunnerStub.ofSystem(RUNNER_ID))).thenReturn(runner(RunnerScope.SYSTEM));

        assertThat(service.rotate(ScopedRunnerStub.ofSystem(RUNNER_ID))).isSameAs(token);

        verify(audits).publish(any());
    }

    @Test
    void leavesProjectRunnersToTheirOwnScope() {
        var runner = runner(RunnerScope.PROJECT);
        runner.setProjectId(42L);
        when(issuer.rotate(RUNNER_ID, "runner-1", new RunnerCredentialScope(IssuedCredentialScope.PROJECT, "42")))
                .thenReturn(token());
        when(runnerRepo.require(ScopedRunnerStub.ofProject(42L, RUNNER_ID))).thenReturn(runner);

        service.rotate(ScopedRunnerStub.ofProject(42L, RUNNER_ID));

        verifyNoInteractions(audits);
    }
}
