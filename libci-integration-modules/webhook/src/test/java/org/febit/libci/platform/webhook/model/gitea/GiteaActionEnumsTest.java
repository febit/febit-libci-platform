/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GiteaActionEnumsTest {

    private static final Class<?>[] ENUMS = {
            GiteaPullRequestAction.class,
            GiteaIssueAction.class,
            GiteaIssueCommentAction.class,
            GiteaReleaseAction.class,
            GiteaRepoAction.class,
            GiteaWikiAction.class,
            GiteaPackageAction.class
    };

    private static Enum<?> invokeFrom(Class<?> enumClass, String raw) {
        try {
            var method = enumClass.getMethod("from", String.class);
            return (Enum<?>) method.invoke(null, raw);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String valueOf(Enum<?> constant) {
        try {
            return (String) constant.getClass().getMethod("getValue").invoke(constant);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void knownValueResolves() {
        for (var enumClass : ENUMS) {
            for (var constant : enumClass.getEnumConstants()) {
                var action = (Enum<?>) constant;
                assertThat(invokeFrom(enumClass, valueOf(action)))
                        .as("%s.from(%s)", enumClass.getSimpleName(), valueOf(action))
                        .isSameAs(action);
            }
        }
    }

    @Test
    void unknownValueFallsBackToUnknown() {
        for (var enumClass : ENUMS) {
            assertThat(invokeFrom(enumClass, "definitely_unknown_action").name())
                    .as("%s unknown fallback", enumClass.getSimpleName())
                    .isEqualTo("UNKNOWN");
        }
    }

    @Test
    void nullFallsBackToUnknown() {
        for (var enumClass : ENUMS) {
            assertThat(invokeFrom(enumClass, null).name())
                    .as("%s null fallback", enumClass.getSimpleName())
                    .isEqualTo("UNKNOWN");
        }
    }
}
