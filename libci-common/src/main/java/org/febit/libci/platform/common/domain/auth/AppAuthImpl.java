/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.febit.libci.platform.jmodel.po.AccountPO;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;
import java.util.function.Consumer;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record AppAuthImpl(
        Long sid,
        String identifier,
        @Nullable String displayName,
        SubjectKind kind,
        AuthAttrs attrs,
        @Nullable Instant expireAt
) implements AppAuth {

    public AppAuthImpl {
        Objects.requireNonNull(identifier, "identifier");
    }

    public static AppAuthImpl ofRunner(Long id, Consumer<AppAuthImpl.Builder> customizer) {
        return of(SubjectKind.RUNNER, id, customizer);
    }

    public static AppAuthImpl ofRunner(Long id) {
        return of(SubjectKind.RUNNER, id, b -> {
        });
    }

    /** {@code sid} is the runner id; the job id and attempt travel in {@code attrs}. */
    public static AppAuthImpl ofRunnerJob(Long runnerId, Consumer<AppAuthImpl.Builder> customizer) {
        return of(SubjectKind.RUNNER_JOB, runnerId, customizer);
    }

    public static AppAuthImpl ofBot(Long id, Consumer<AppAuthImpl.Builder> customizer) {
        return of(SubjectKind.BOT, id, customizer);
    }

    public static AppAuthImpl ofBot(Long id) {
        return of(SubjectKind.BOT, id, b -> {
        });
    }

    public static AppAuthImpl ofInternal(Long id, Consumer<AppAuthImpl.Builder> customizer) {
        return of(SubjectKind.INTERNAL, id, customizer);
    }

    public static AppAuthImpl ofInternal(Long id) {
        return of(SubjectKind.INTERNAL, id, b -> {
        });
    }

    private static AppAuthImpl of(SubjectKind kind, Long id, Consumer<AppAuthImpl.Builder> customizer) {
        var builder = AppAuthImpl.builder()
                .sid(id)
                .kind(kind)
                .identifier(SubjectIds.of(kind, id));
        customizer.accept(builder);
        return builder.build();
    }

    public static AppAuthImpl ofGitWebhook(Long repoId, Long webhookId, int webhookVersion, @Nullable Long credentialId) {
        return AppAuthImpl.builder()
                .sid(webhookId)
                .kind(SubjectKind.GIT_WEBHOOK)
                .identifier(SubjectIds.of(SubjectKind.GIT_WEBHOOK, repoId.toString()))
                .attrs(AuthAttrs.builder()
                        .gitRepoId(repoId)
                        .webhookVersion(webhookVersion)
                        .credentialId(credentialId)
                        .build()
                )
                .build();
    }

    public static AppAuthImpl copyOf(AppAuth auth) {
        return AppAuthImpl.builder()
                .sid(auth.sid())
                .kind(auth.kind())
                .identifier(auth.identifier())
                .displayName(auth.displayName())
                .attrs(auth.attrs())
                .expireAt(auth.expireAt())
                .build();
    }

    public static AppAuthImpl of(AccountPO account) {
        var kind = account.getKind().subjectKind();
        return AppAuthImpl.builder()
                .sid(account.getId())
                .kind(kind)
                .identifier(SubjectIds.of(kind, account.getId()))
                .displayName(account.getDisplayName())
                .attrs(AuthAttrs.empty())
                .build();
    }

}
