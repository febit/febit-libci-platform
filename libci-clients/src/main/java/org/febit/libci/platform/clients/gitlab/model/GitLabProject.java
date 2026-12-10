/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import org.febit.lang.util.Maps;
import tools.jackson.databind.annotation.JsonDeserialize;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabProject(
        @Nullable Long id,
        @Nullable String name,
        @Nullable String path,
        @Nullable String pathWithNamespace,
        @Nullable String nameWithNamespace,
        @Nullable Namespace namespace,
        @Nullable GitLabUser owner,
        @Nullable String defaultBranch,
        @Nullable String webUrl,
        @Nullable String httpUrlToRepo,
        @Nullable String sshUrlToRepo,
        @Nullable String description,
        @Nullable GitLabVisibility visibility,
        @Nullable Permissions permissions,
        @Nullable Boolean archived,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant createdAt,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant updatedAt
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Permissions(
            @Nullable Access projectAccess,
            @Nullable Access groupAccess
    ) {

        @JsonIgnoreProperties(ignoreUnknown = true)
        public record Access(
                @Nullable GitLabAccessLevel accessLevel
        ) {
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Namespace(
            @Nullable Long id,
            @Nullable String name,
            @Nullable String path,
            @Nullable String fullPath,
            @Nullable Kind kind
    ) {

        @Slf4j
        @Getter
        @RequiredArgsConstructor
        public enum Kind {

            USER("user"),
            GROUP("group"),
            ;

            private static final Map<String, Kind> MAPPING = Maps.mappingMultiKeys(
                    values(),
                    Kind::name,
                    Kind::getValue
            );

            @JsonValue
            private final String value;

            @Nullable
            @JsonCreator
            public static Kind from(@Nullable String raw) {
                if (raw == null) {
                    return null;
                }
                var item = MAPPING.get(raw);
                if (item == null) {
                    log.debug("[GitLab] unknown namespace kind={}", raw);
                }
                return item;
            }
        }
    }
}
