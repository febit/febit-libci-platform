/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.RunnerTokenGenerator;
import org.febit.libci.platform.common.auth.RunnerTokenPrefix;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.credential.RunnerCredentialScope;
import org.febit.libci.platform.common.credential.RunnerTokenIssuer;
import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialIssuance;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class RunnerTokenIssuerImpl implements RunnerTokenIssuer {

    private final IssuedCredentialRegistry registry;
    private final RunnerTokenGenerator tokenGenerator;
    private final AuthTokenCodec tokenCodec;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RunnerTokenVO rotate(Long runnerId, @Nullable String name, @Nullable RunnerCredentialScope scope) {
        var subjectId = String.valueOf(runnerId);
        var credentialId = registry.nextId();
        var token = tokenGenerator.forRunner(runnerId, credentialId);
        registry.supersede(credentialId, IssuedCredentialIssuance.builder()
                .subjectType(IssuedCredentialSubjectType.RUNNER)
                .subjectId(subjectId)
                .rotationGroup(IssuedCredentialIssuance.rotationGroupOf(IssuedCredentialSubjectType.RUNNER, subjectId))
                .scopeType(scope == null ? null : scope.scope())
                .scopeId(scope == null ? null : scope.id())
                .name(labelOf(runnerId, name))
                .expiresAt(token.tokenExpiresAt())
                // The kid lives in the JOSE header, so the glrt- wrapper the runner sees must come off first.
                .signingKeyId(tokenCodec.signingKeyIdOf(
                        token.token().stripPrefix(RunnerTokenPrefix.PREFIX)))
                .build());
        log.info("[Runner] Token issued id={} credentialId={}", runnerId, credentialId);
        return token;
    }

    private static String labelOf(Long runnerId, @Nullable String name) {
        return StringUtils.defaultIfBlank(name, "runner-" + runnerId);
    }
}
