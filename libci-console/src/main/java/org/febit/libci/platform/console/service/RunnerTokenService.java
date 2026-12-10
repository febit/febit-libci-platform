/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.credential.RunnerCredentialScope;
import org.febit.libci.platform.common.credential.RunnerTokenIssuer;
import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.console.model.audit.data.SystemRunnerTokenRenewedData;
import org.febit.libci.platform.console.model.runner.ScopedRunnerStub;
import org.febit.libci.platform.console.repository.RunnerRepo;
import org.febit.libci.platform.console.support.ArchivedGuard;

@Service
@lombok.RequiredArgsConstructor
public class RunnerTokenService {

    private final Audits audits;
    private final RunnerTokenIssuer issuer;
    private final RunnerRepo runnerRepo;
    private final ArchivedGuard guard;

    @Transactional(rollbackFor = Exception.class)
    public RunnerTokenVO rotate(ScopedRunnerStub stub) {
        var runner = runnerRepo.require(stub);
        if (runner.getScope() != RunnerScope.SYSTEM) {
            var projectId = runner.getProjectId();
            if (projectId != null) {
                guard.requireProjectActive(projectId);
            }
            var gitRepoId = runner.getGitRepoId();
            if (gitRepoId != null) {
                guard.requireRepoActive(gitRepoId);
            }
        }
        if (runner.getScope() == RunnerScope.SYSTEM) {
            audits.publish(SystemRunnerTokenRenewedData.builder()
                    .runnerName(runner.getName())
                    .runnerId(runner.getId())
                    .toEvent(ObjectRef.of(runner)));
        }
        return issuer.rotate(
                runner.getId(),
                runner.getName(),
                RunnerCredentialScope.of(runner.getScope(), runner.getProjectId(), runner.getGitRepoId())
        );
    }
}
