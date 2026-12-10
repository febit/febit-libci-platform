/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.febit.libci.platform.boot.config.auth.RunnerTokensProps;
import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.domain.job.JobAttemptTrait;
import org.febit.libci.platform.common.security.SecretString;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RunnerTokenGeneratorImplTest {

    private final RunnerTokensProps props = new RunnerTokensProps(3600, 1800, 7200);
    private final AuthTokenCodec tokenCodec = mock(AuthTokenCodec.class);
    private final RunnerTokenGeneratorImpl generator = new RunnerTokenGeneratorImpl(props, tokenCodec);

    @Test
    void forRunnerBuildsRunnerScopedToken() {
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));

        var vo = generator.forRunner(5L, 88L);

        assertEquals(5L, vo.id());
        assertEquals("glrt-tok", vo.token().reveal());
        assertThat(vo.tokenExpiresAt()).isAfter(Instant.now());
        assertThat(vo.tokenObtainedAt()).isNotNull();
        assertThat(vo.tokenExpiresAt()).isAfter(vo.tokenObtainedAt());
        assertNull(vo.jobAttemptId());

        var auth = captureGeneratedAuth();
        assertEquals(5L, auth.sid());
        assertEquals(SubjectKind.RUNNER, auth.kind());
        assertEquals(88L, auth.attrs().credentialId());
    }

    @Test
    void forJobAttemptBuildsAJobScopedToken() {
        var trait = new FakeJobAttempt(UUID.randomUUID(), 42L, 3);
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));

        var vo = generator.forJobAttempt(5L, trait, 3600);

        assertEquals(5L, vo.id());
        assertEquals(trait.getId(), vo.jobAttemptId());

        var auth = captureGeneratedAuth();
        // A job token is not a runner token: its sid is the runner, and the job travels as an attribute.
        assertEquals(SubjectKind.RUNNER_JOB, auth.kind());
        assertEquals(5L, auth.sid());
        assertEquals(42L, auth.attrs().jobId());
        assertEquals(3, auth.attrs().jobAttempt());
        assertNull(auth.attrs().credentialId());
    }

    @Test
    void forJobAttemptRaisesATooShortLifetimeToTheFloor() {
        var trait = new FakeJobAttempt(UUID.randomUUID(), 42L, 3);
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));
        var before = Instant.now();

        var vo = generator.forJobAttempt(5L, trait, 60);

        assertThat(vo.tokenExpiresAt()).isAfter(before.plusSeconds(props.jobExpireSeconds() - 10));
    }

    @Test
    void forJobAttemptCapsTheLifetimeAtTheCeiling() {
        var trait = new FakeJobAttempt(UUID.randomUUID(), 42L, 3);
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));
        var before = Instant.now();

        var vo = generator.forJobAttempt(5L, trait, 86_400 * 30);

        assertThat(vo.tokenExpiresAt()).isBefore(before.plusSeconds(props.jobMaxExpireSeconds() + 10));
    }

    private AppAuth captureGeneratedAuth() {
        var captor = ArgumentCaptor.forClass(AppAuth.class);
        verify(tokenCodec).generate(captor.capture(), any());
        return captor.getValue();
    }

    record FakeJobAttempt(UUID id, Long jobId, Integer attempt) implements JobAttemptTrait {
        @Override
        public UUID getId() {
            return id;
        }

        @Override
        public Long getJobId() {
            return jobId;
        }

        @Override
        public Integer getJobIid() {
            return 1;
        }

        @Override
        public Integer getStageIid() {
            return 1;
        }

        @Override
        public Long getPipelineId() {
            return 1L;
        }

        @Override
        public Integer getAttempt() {
            return attempt;
        }
    }
}
