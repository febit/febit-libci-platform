/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.domain.git.event.EventActor;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record GiteaUser(
        @NotNull Long id,
        @NotNull @Size(max = 255) String login,
        @NotNull @Size(max = 255) String fullName,
        @NotNull @Size(max = 256) String email,
        @Nullable @Size(max = 2048) String avatarUrl,
        @Nullable @Size(max = 2048) String htmlUrl
) {

    public EventActor toActor() {
        return EventActor.builder()
                .id(id)
                .login(login)
                .name(fullName)
                .email(email)
                .avatarUrl(avatarUrl)
                .url(htmlUrl)
                .build();
    }
}
