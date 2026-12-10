/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import org.febit.libci.platform.clients.gitea.GiteaSubject;
import org.febit.libci.platform.clients.gitea.GiteaTokenType;
import org.febit.libci.platform.common.security.SecretString;

@lombok.Builder(
        builderClassName = "Builder"
)
public record GiteaRepoSubject(
        String baseUrl,
        SecretString token,
        GiteaTokenType tokenType,
        String owner,
        String repo
) implements GiteaSubject, GiteaSubject.WithRepo {

    public static class Builder implements SubjectBuilder<Builder> {
    }
}
