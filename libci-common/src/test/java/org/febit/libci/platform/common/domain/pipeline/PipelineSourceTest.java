/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.pipeline;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

class PipelineSourceTest {

    @TableTest("""
            Scenario      | value               | expectSource
            push name     | PUSH                | PUSH
            push wire     | push                | PUSH
            api wire      | api                 | API
            merge request | merge_request_event | MERGE_REQUEST_EVENT
            web wire      | web                 | WEB
            webide wire   | webide              | WEBIDE
            """)
    void resolvesByNameOrWireValue(String value, PipelineSource expectSource) {
        assertThat(PipelineSource.of(value)).as("of(%s)", value).isEqualTo(expectSource);
    }

    @Test
    void rejectsUnknownValue() {
        assertThatThrownBy(() -> PipelineSource.of("ghost"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ghost");
    }

    @Test
    void resolvesEveryValueByNameAndWireValue() {
        for (var source : PipelineSource.values()) {
            assertSame(source, PipelineSource.of(source.name()));
            assertSame(source, PipelineSource.of(source.getValue()));
            assertThat(source.getDescription()).as("description of %s", source).isNotBlank();
        }
    }
}
