/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.ci;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

class CiOptionTest {

    @TableTest("""
            Scenario                   | key              | expectOption
            known enum name resolves   | REPO_CONFIG_PATH | REPO_CONFIG_PATH
            another enum name resolves | REPO_GIT_DEPTH   | REPO_GIT_DEPTH
            unknown name yields null   | unknown          |
            case sensitive yields null | repo_config_path |
            """)
    void creator(String key, String expectOption) {
        var opt = CiOption.creator(key);
        if (expectOption == null) {
            assertThat(opt).as("key=%s", key).isNull();
        } else {
            assertThat(opt).as("key=%s", key).isEqualTo(CiOption.valueOf(expectOption));
        }
    }

    @Test
    void convertReturnsDefaultForNull() {
        String configPath = CiOption.REPO_CONFIG_PATH.convert(null);
        assertEquals(".libci.yaml", configPath);
        Integer gitDepth = CiOption.REPO_GIT_DEPTH.convert(null);
        assertEquals(50, gitDepth);
        String defaultBranch = CiOption.REPO_DEFAULT_BRANCH.convert(null);
        assertEquals("main", defaultBranch);
        List<?> protectedRefs = CiOption.REPO_PROTECTED_REFS.convert(null);
        assertEquals(List.of(), protectedRefs);
    }

    @Test
    void convertReturnsDefaultForBlankString() {
        String configPath = CiOption.REPO_CONFIG_PATH.convert("");
        assertEquals(".libci.yaml", configPath);
        Integer gitDepth = CiOption.REPO_GIT_DEPTH.convert("");
        assertEquals(50, gitDepth);
    }

    @Test
    void convertParsesTypedValue() {
        String configPath = CiOption.REPO_CONFIG_PATH.convert("ci.yml");
        assertEquals("ci.yml", configPath);
        Integer gitDepth = CiOption.REPO_GIT_DEPTH.convert("10");
        assertEquals(10, gitDepth);
        Boolean autoCancel = CiOption.WORKFLOW_AUTO_CANCEL.convert(true);
        assertTrue(autoCancel);
        Boolean autoCancelFalse = CiOption.WORKFLOW_AUTO_CANCEL.convert("false");
        assertFalse(autoCancelFalse);
    }

    @Test
    void convertAndValidateRejectsNegativeGitDepth() {
        assertThatThrownBy(() -> CiOption.REPO_GIT_DEPTH.convertAndValidate(-1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("REPO_GIT_DEPTH must be >= 0");
    }

    @Test
    void convertAndValidateRejectsNegativeBuildTimeout() {
        assertThatThrownBy(() -> CiOption.WORKFLOW_BUILD_TIMEOUT.convertAndValidate(-5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("WORKFLOW_BUILD_TIMEOUT must be >= 0");
    }

    @Test
    void convertAndValidateRejectsNonProtectedRefInList() {
        assertThatThrownBy(() -> CiOption.REPO_PROTECTED_REFS.convertAndValidate(List.of("not-a-protected-ref")))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("ProtectedRef");
    }

    @Test
    void convertAndValidateAcceptsProtectedRefList() {
        var ref = new ProtectedRef();
        ref.setPattern("main");
        ref.setMatchType(ProtectedRef.MatchType.EXACT);
        List<ProtectedRef> result = CiOption.REPO_PROTECTED_REFS.convertAndValidate(List.of(ref));
        assertThat(result).hasSize(1);
        assertEquals("main", result.getFirst().getPattern());
        assertEquals(ProtectedRef.MatchType.EXACT, result.getFirst().getMatchType());
    }
}
