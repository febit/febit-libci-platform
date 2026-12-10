/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.web.service.invoker.HttpRequestValues;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class EncodedPathArgumentResolverTest {

    private final EncodedPathArgumentResolver resolver = new EncodedPathArgumentResolver();

    @SuppressWarnings("unused")
    interface SampleApi {
        void encoded(@EncodedPath("branch") String arg);

        void plain(String arg);
    }

    private static MethodParameter param(String name) {
        try {
            return new MethodParameter(SampleApi.class.getMethod(name, String.class), 0);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void bindsRawPathToUriVariable() {
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve("feature/foo", param("encoded"), builder));

        assertThat(builder.build().getUriVariables()).containsEntry("branch", "feature/foo");
    }

    @Test
    void normalizesInternalDotSegments() {
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve("a/b/../c", param("encoded"), builder));

        assertThat(builder.build().getUriVariables()).containsEntry("branch", "a/c");
    }

    @Test
    void rejectsTraversal() {
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve("../secret", param("encoded"), HttpRequestValues.builder()));
    }

    @Test
    void rejectsAbsolutePath() {
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve("/etc/passwd", param("encoded"), HttpRequestValues.builder()));
    }

    @Test
    void rejectsBlankPath() {
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve("  ", param("encoded"), HttpRequestValues.builder()));
    }

    @Test
    void ignoresUnannotatedParameter() {
        assertFalse(resolver.resolve("x", param("plain"), HttpRequestValues.builder()));
    }
}
