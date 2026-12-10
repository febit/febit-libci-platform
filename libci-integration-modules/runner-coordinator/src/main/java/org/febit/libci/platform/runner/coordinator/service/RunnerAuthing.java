/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.boot.util.AuthErrors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.RunnerTokenPrefix;
import org.febit.libci.platform.common.credential.IssuedCredentialChecker;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageRecorder;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

@Service
@lombok.RequiredArgsConstructor
public class RunnerAuthing {

    private final AppAuth auth;
    private final AuthTokenCodec tokenCodec;
    private final IssuedCredentialChecker credentials;
    private final IssuedCredentialUsageRecorder usage;

    public RunnerStub verify() {
        return verify(auth);
    }

    private RunnerStub verify(AppAuth subject) {
        AuthErrors.FORBIDDEN.whenFalse(subject.kind().isRunner(),
                "Not a runner auth subject");
        return RunnerStub.of(subject.sid());
    }

    public RunnerStub compareWithToken(@Nullable SecretString token) {
        var runner = verify();
        var runnerInToken = verifyToken(token);
        AuthErrors.INVALID_TOKEN.whenFalse(runner.id() == runnerInToken.id(),
                "Invalid token: runner id mismatch");
        return runner;
    }

    public RunnerStub verifyToken(@Nullable SecretString token) {
        if (token == null) {
            throw AuthErrors.INVALID_TOKEN.exception("Token is required");
        }
        if (token.isEmpty()) {
            throw AuthErrors.INVALID_TOKEN.exception("Token is required");
        }
        var subject = tokenCodec.parse(token.stripPrefix(RunnerTokenPrefix.PREFIX));
        // The body token bypasses the header resolver: ledger check and usage recording must happen here.
        usage.record(credentials.requireActive(subject));
        return verify(subject);
    }
}
