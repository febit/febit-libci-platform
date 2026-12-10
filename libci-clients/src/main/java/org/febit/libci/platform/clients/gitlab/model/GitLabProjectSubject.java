/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import org.febit.libci.platform.clients.gitlab.GitLabSubject;
import org.febit.libci.platform.clients.gitlab.GitLabTokenType;
import org.febit.libci.platform.common.security.SecretString;

@lombok.Builder(
        builderClassName = "Builder"
)
public record GitLabProjectSubject(
        String baseUrl,
        SecretString token,
        GitLabTokenType tokenType,
        String project
) implements GitLabSubject, GitLabSubject.WithProject {

    public static class Builder implements SubjectBuilder<Builder> {
    }
}
