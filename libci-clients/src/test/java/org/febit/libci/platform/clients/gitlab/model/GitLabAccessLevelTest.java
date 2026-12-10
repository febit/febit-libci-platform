/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import org.febit.lang.jackson.JacksonStandard;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GitLabAccessLevelTest {

    /** Must mirror gitlab.config.JsonMapperHolder: standard mapper + SNAKE_CASE. */
    private static final ObjectMapper MAPPER = JacksonStandard.standard(JsonMapper.builder())
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .build();

    @Test
    void wireValueIsTheNumericLevel() {
        assertEquals("40", MAPPER.writeValueAsString(GitLabAccessLevel.MAINTAINER));
        assertEquals(GitLabAccessLevel.REPORTER, MAPPER.readValue("20", GitLabAccessLevel.class));
        assertNull(MAPPER.readValue("99", GitLabAccessLevel.class));
        assertNull(MAPPER.readValue("null", GitLabAccessLevel.class));
    }

    @Test
    void createFormSendsNumericAccessLevel() {
        var form = GitLabProjectAccessTokenCreateForm.builder()
                .name("libci-quick-link")
                .scopes(List.of("read_repository"))
                .accessLevel(GitLabAccessLevel.REPORTER)
                .build();

        assertThat(MAPPER.writeValueAsString(form)).contains("\"access_level\":20");
    }

    @Test
    void comparesByLevel() {
        assertThat(GitLabAccessLevel.MAINTAINER.atLeast(GitLabAccessLevel.MAINTAINER)).isTrue();
        assertThat(GitLabAccessLevel.OWNER.atLeast(GitLabAccessLevel.MAINTAINER)).isTrue();
        assertThat(GitLabAccessLevel.DEVELOPER.atLeast(GitLabAccessLevel.MAINTAINER)).isFalse();
    }
}
