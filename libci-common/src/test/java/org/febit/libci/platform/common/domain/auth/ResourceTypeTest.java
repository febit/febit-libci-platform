/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

class ResourceTypeTest {

    @TableTest("""
            Scenario         | value            | expectType
            space            | SPACE            | SPACE
            project          | PROJECT          | PROJECT
            pipeline plan    | PIPELINE_PLAN    | PIPELINE_PLAN
            runner           | RUNNER           | RUNNER
            git repo         | GIT_REPO         | GIT_REPO
            job              | JOB              | JOB
            pipeline         | PIPELINE         | PIPELINE
            stage            | STAGE            | STAGE
            job attempt      | JOB_ATTEMPT      | JOB_ATTEMPT
            unknown          | nope             |
            """)
    void resolvesByValue(String value, ResourceType expectType) {
        assertThat(ResourceType.of(value)).as("of(%s)", value).isEqualTo(expectType);
    }

    @TableTest("""
            Scenario | type    | expectValue
            project  | PROJECT | PROJECT
            runner   | RUNNER  | RUNNER
            """)
    void reportsValue(ResourceType type, String expectValue) {
        assertThat(type.getValue()).as("value of %s", type).isEqualTo(expectValue);
    }
}
