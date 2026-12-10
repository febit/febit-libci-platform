/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.boot.config.auth.RunnerTokensProps;
import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.RunnerTokenGenerator;
import org.febit.libci.platform.common.auth.RunnerTokenPrefix;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.domain.job.JobAttemptTrait;

import java.time.Instant;

@Component
@lombok.RequiredArgsConstructor
public class RunnerTokenGeneratorImpl implements RunnerTokenGenerator {

    private final RunnerTokensProps props;
    private final AuthTokenCodec tokenCodec;

    @Override
    public RunnerTokenVO forRunner(Long runnerId, Long credentialId) {
        var obtainedAt = Instant.now();
        var expireAt = obtainedAt.plusSeconds(props.runnerExpireSeconds());
        var authed = AppAuthImpl.ofRunner(runnerId,
                b -> b.attrs(AuthAttrs.builder().credentialId(credentialId).build()));
        var token = tokenCodec.generate(authed, expireAt).prepend(RunnerTokenPrefix.PREFIX);
        return RunnerTokenVO.builder()
                .id(runnerId)
                .token(token)
                .tokenExpiresAt(expireAt)
                .tokenObtainedAt(obtainedAt)
                .build();
    }

    @Override
    public RunnerTokenVO forJobAttempt(Long runnerId, JobAttemptTrait trait, int ttlSeconds) {
        var attrs = AuthAttrs.builder()
                .jobId(trait.getJobId())
                .jobAttempt(trait.getAttempt())
                .build();
        var authed = AppAuthImpl.ofRunnerJob(runnerId, b -> b.attrs(attrs));
        var obtainedAt = Instant.now();
        var expireSeconds = Math.clamp(ttlSeconds, props.jobExpireSeconds(), props.jobMaxExpireSeconds());
        var expireAt = obtainedAt.plusSeconds(expireSeconds);
        var token = tokenCodec.generate(authed, expireAt);
        return RunnerTokenVO.builder()
                .id(runnerId)
                .token(token)
                .tokenExpiresAt(expireAt)
                .jobAttemptId(trait.getId())
                .tokenObtainedAt(obtainedAt)
                .build();
    }

}
