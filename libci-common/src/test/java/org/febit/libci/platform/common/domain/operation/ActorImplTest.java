/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.auth.SubjectIds;

import static org.assertj.core.api.Assertions.assertThat;

class ActorImplTest {

    @Test
    void capsIdentityToColumnLength() {
        var actor = new ActorImpl(
                ActorType.USER,
                "user:" + "1".repeat(SubjectIds.MAX_LENGTH),
                null
        );

        assertThat(actor.identifier()).hasSize(SubjectIds.MAX_LENGTH);
    }

    @Test
    void withSourceIpKeepsTheSubject() {
        var actor = new ActorImpl(ActorType.USER, "user:7", null);

        var withIp = actor.withSourceIp("203.0.113.7");

        assertThat(withIp.sourceIp()).isEqualTo("203.0.113.7");
        assertThat(withIp.identifier()).isEqualTo("user:7");
        assertThat(withIp.type()).isEqualTo(ActorType.USER);
        assertThat(actor.sourceIp()).isNull();
    }

    @Test
    void accountIdIsReadFromTheIdentityCode() {
        assertThat(new ActorImpl(ActorType.USER, "user:7", null).accountId()).isEqualTo(7L);
        assertThat(new ActorImpl(ActorType.BOT, "bot:8", null).accountId()).isEqualTo(8L);
    }

    @Test
    void accountIdIsEmptyForExternalAndNonNumericCodes() {
        assertThat(new ActorImpl(ActorType.EXTERNAL, "external:octocat", null).accountId()).isNull();
        assertThat(new ActorImpl(ActorType.USER, "alice", null).accountId()).isNull();
    }
}
