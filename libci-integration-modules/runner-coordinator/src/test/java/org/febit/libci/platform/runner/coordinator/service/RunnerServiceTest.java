/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.credential.RunnerTokenIssuer;
import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.jmodel.po.RunnerPO;
import org.febit.libci.platform.runner.coordinator.component.WorkflowHeartbeat;
import org.febit.libci.platform.runner.coordinator.repository.RunnerRepo;
import org.febit.libci.platform.workflow.client.WfRunnerApi;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunnerServiceTest {

    private static final long RUNNER_ID = 5L;
    private static final Instant EXPIRES_AT = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    private RunnerTokenIssuer runnerTokenIssuer;
    @Mock
    private RunnerRepo repo;
    @Mock
    private WfRunnerApi workflowApi;
    @Mock
    private WorkflowHeartbeat heartbeat;
    @Mock
    private IssuedCredentialRegistry registry;

    @InjectMocks
    private RunnerService service;

    private static RunnerTokenVO token() {
        return RunnerTokenVO.builder()
                .id(RUNNER_ID)
                .token(SecretString.of("tok-1"))
                .tokenExpiresAt(EXPIRES_AT)
                .build();
    }

    private static RunnerPO runner() {
        var po = new RunnerPO();
        po.setId(RUNNER_ID);
        po.setName("runner-5");
        po.setScope(RunnerScope.SYSTEM);
        return po;
    }

    @Test
    void bindSystemIdSkipsABlankId() {
        service.bindSystemId(RunnerStub.of(RUNNER_ID), "  ");

        verifyNoInteractions(repo);
    }

    @Test
    void bindSystemIdAcceptsTheSameMachine() {
        var bound = runner();
        bound.setSystemId("sys-1");
        when(repo.bindSystemId(RUNNER_ID, "sys-1")).thenReturn(false);
        when(repo.require(RUNNER_ID)).thenReturn(bound);

        service.bindSystemId(RunnerStub.of(RUNNER_ID), "sys-1");
    }

    /**
     * One token, one machine: a second machine presenting the same token must not take the runner over.
     */
    @Test
    void bindSystemIdRejectsADifferentMachine() {
        var bound = runner();
        bound.setSystemId("sys-1");
        when(repo.bindSystemId(RUNNER_ID, "sys-2")).thenReturn(false);
        when(repo.require(RUNNER_ID)).thenReturn(bound);

        var ex = assertThrows(RuntimeException.class,
                () -> service.bindSystemId(RunnerStub.of(RUNNER_ID), "sys-2"));

        assertThat(ex).hasMessageContaining("system_id");
    }

    @Test
    void resetTokenRenewsTheTokenAndHeartbeatsTheRunner() {
        var runner = runner();
        when(repo.require(RUNNER_ID)).thenReturn(runner);
        when(runnerTokenIssuer.rotate(RUNNER_ID, "runner-5", null)).thenReturn(token());

        var vo = service.resetToken(RunnerStub.of(RUNNER_ID));

        assertEquals(SecretString.of("tok-1"), vo.token());
        assertThat(vo.toString())
                .doesNotContain("tok-1")
                .contains("<redacted>");
        assertEquals(EXPIRES_AT, vo.tokenExpiresAt());
        verify(heartbeat).runner(RUNNER_ID);
    }

    @Test
    void unregisterRevokesTheCredentialAndStopsTheRunner() {
        service.unregister(RunnerStub.of(RUNNER_ID));

        verify(registry).revokeBySubject(IssuedCredentialSubjectType.RUNNER, "5");
        verify(workflowApi).stop(RUNNER_ID);
    }
}
