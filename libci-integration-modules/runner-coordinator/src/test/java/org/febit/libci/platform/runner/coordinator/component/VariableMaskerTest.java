/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.runner.coordinator.config.VariableMaskingProps;

import org.jspecify.annotations.Nullable;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VariableMaskerTest {

    private static VariableMasker masker(@Nullable List<String> keyPatterns) {
        return new VariableMasker(new VariableMaskingProps(keyPatterns));
    }

    @TableTest("""
            Scenario                        | keyPatterns        | key           | expectMasked
            no pattern configured           |                    | CI_JOB_TOKEN  | false
            substring hits a longer key     | [TOKEN]            | MY_TOKEN      | true
            anchored pattern hits the tail  | [PASSWORD$]        | DB_PASSWORD   | true
            anchored pattern rejects middle | [PASSWORD$]        | PASSWORD_HINT | false
            second pattern applies too      | [TOKEN, PASSWORD$] | DB_PASSWORD   | true
            unrelated key stays clear       | [TOKEN, PASSWORD$] | CI_COMMIT_SHA | false
            inline flag ignores case        | [(?i).*token.*]    | gh_Token      | true
            """)
    void matchesConfiguredKeyPatterns(List<String> keyPatterns, String key, boolean expectMasked) {
        assertThat(masker(keyPatterns).shouldMask(key))
                .as("keyPatterns=%s key=%s", keyPatterns, key)
                .isEqualTo(expectMasked);
    }

    @TableTest("""
            Scenario    | keyPatterns | expectEmpty
            no pattern  |             | true
            empty list  | []          | true
            one pattern | [TOKEN]     | false
            """)
    void reportsWhetherAnyPatternIsConfigured(List<String> keyPatterns, boolean expectEmpty) {
        assertThat(masker(keyPatterns).isEmpty()).as("keyPatterns=%s", keyPatterns).isEqualTo(expectEmpty);
    }

    @Test
    void invalidExpressionFailsFastAndNamesTheOffender() {
        assertThatThrownBy(() -> masker(List.of("TOKEN", "(unclosed")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("(unclosed");
    }
}
