/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GitInstanceKindTest {

    @Nested
    class Family {

        @TableTest("""
                Scenario         | kind          | expectFamily
                gitea ce         | GITEA_CE         | gitea
                gitea cloud      | GITEA_CLOUD      | gitea
                gitea enterprise | GITEA_ENTERPRISE | gitea
                github           | GITHUB           | github
                gitlab ce        | GITLAB_CE        | gitlab
                gitlab premium   | GITLAB_PREMIUM   | gitlab
                gitlab ultimate  | GITLAB_ULTIMATE  | gitlab
                """)
        void groupsEditionsByProvider(GitInstanceKind kind, String expectFamily) {
            assertThat(kind.family()).as("family of %s", kind).isEqualTo(expectFamily);
        }

        @Test
        void rejectsOthers() {
            assertThatThrownBy(GitInstanceKind.OTHERS::family)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("OTHERS");
        }
    }

    @Nested
    class IsGitea {

        @TableTest("""
                Scenario         | kind          | isGitea
                gitea ce         | GITEA_CE         | true
                gitea cloud      | GITEA_CLOUD      | true
                gitea enterprise | GITEA_ENTERPRISE | true
                github           | GITHUB           | false
                gitlab ce        | GITLAB_CE        | false
                gitlab premium   | GITLAB_PREMIUM   | false
                gitlab ultimate  | GITLAB_ULTIMATE  | false
                others           | OTHERS           | false
                """)
        void onlyTheGiteaFamilyIsGitea(GitInstanceKind kind, boolean isGitea) {
            assertThat(kind.isGitea()).as("isGitea of %s", kind).isEqualTo(isGitea);
        }

        /**
         * {@link GitInstanceKind#family()} throws for {@code OTHERS}: the predicate must not be built on it.
         */
        @Test
        void decidesForEveryKind() {
            for (var kind : GitInstanceKind.values()) {
                assertThatCode(kind::isGitea).as("isGitea of %s", kind).doesNotThrowAnyException();
            }
        }
    }
}
