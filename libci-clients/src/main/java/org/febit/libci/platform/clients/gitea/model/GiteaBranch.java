/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import org.jspecify.annotations.NonNull;

import java.time.Instant;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaBranch(
        @NonNull String name,
        @NonNull Commit commit,
        String effectiveBranchProtectionName,
        Boolean enableStatusCheck,
        @JsonProperty("protected")
        Boolean protected_,
        Long requiredApprovals,
        List<String> statusCheckContexts,
        Boolean userCanMerge,
        Boolean userCanPush
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Commit(
            @NonNull String id,
            @NonNull String message,
            @NonNull String url,
            @JsonDeserialize(using = InstantLooseDeserializer.class)
            @NonNull Instant timestamp,
            @NonNull GiteaPayloadUser author,
            @NonNull GiteaPayloadUser committer,
            List<String> added,
            List<String> modified,
            List<String> removed,
            GiteaVerification verification
    ) {
    }
}
