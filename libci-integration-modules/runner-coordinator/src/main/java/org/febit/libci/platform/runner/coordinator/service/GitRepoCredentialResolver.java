/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.common.PasswordPlainCredential;
import org.febit.libci.platform.common.git.GitRepoCredentials;
import org.febit.libci.platform.runner.coordinator.repository.GitRepoRepo;

import org.jspecify.annotations.Nullable;


@Component
@lombok.RequiredArgsConstructor
public class GitRepoCredentialResolver {

    private final GitRepoRepo gitRepoRepo;
    private final StoredValueCipher cipher;

    public @Nullable PasswordPlainCredential resolve(Long repoId) {
        return GitRepoCredentials.decrypt(cipher, gitRepoRepo.find(repoId));
    }

}
