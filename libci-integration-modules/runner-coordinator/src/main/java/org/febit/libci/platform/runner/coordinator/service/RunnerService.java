/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.boot.util.AuthErrors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.credential.RunnerCredentialScope;
import org.febit.libci.platform.common.credential.RunnerTokenIssuer;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.runner.coordinator.component.WorkflowHeartbeat;
import org.febit.libci.platform.runner.coordinator.model.runner.TokenResetVO;
import org.febit.libci.platform.runner.coordinator.repository.RunnerRepo;
import org.febit.libci.platform.workflow.client.WfRunnerApi;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;


@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class RunnerService {

    private final RunnerTokenIssuer runnerTokenIssuer;
    private final IssuedCredentialRegistry registry;

    private final RunnerRepo repo;
    private final WorkflowHeartbeat heartbeat;
    private final WfRunnerApi workflowApi;

    /**
     * One token, one machine: bind on first use, reject a different {@code system_id} afterwards.
     */
    public void bindSystemId(RunnerStub runner, @Nullable String systemId) {
        if (systemId == null || systemId.isBlank()) {
            return;
        }
        if (repo.bindSystemId(runner.id(), systemId)) {
            return;
        }
        var bound = repo.require(runner.id()).getSystemId();
        AuthErrors.FORBIDDEN.whenFalse(systemId.equals(bound),
                "Runner token is bound to a different system_id");
    }

    public TokenResetVO resetToken(RunnerStub runner) {
        var po = repo.require(runner.id());
        var token = runnerTokenIssuer.rotate(
                po.getId(),
                po.getName(),
                RunnerCredentialScope.of(po.getScope(), po.getProjectId(), po.getGitRepoId())
        );
        heartbeat.runner(runner.id());
        log.info("[Runner] Runner token reset: id={}", runner.id());
        return TokenResetVO.of(token);
    }

    public void unregister(RunnerStub runner) {
        registry.revokeBySubject(IssuedCredentialSubjectType.RUNNER, String.valueOf(runner.id()));
        workflowApi.stop(runner.id());
        log.info("[Runner] Runner unregistered id={}", runner.id());
    }
}
