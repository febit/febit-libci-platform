/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.security;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SecretStringTest {

    @Test
    void wireStaysPlainString() {
        assertEquals("\"s3cr3t\"", JacksonUtils.toJsonString(SecretString.of("s3cr3t")));
        assertEquals("s3cr3t", JacksonUtils.parse("\"s3cr3t\"", SecretString.class).reveal());
    }

    @Test
    void nullJsonBecomesNull() {
        assertNull(JacksonUtils.parse("null", SecretString.class));
    }

    @Test
    void rejectsNullValue() {
        assertThrows(NullPointerException.class, () -> SecretString.of((String) null));
    }

    @Test
    void ofNullableMapsNullToNull() {
        assertNull(SecretString.ofNullable(null));
        assertEquals("x", SecretString.ofNullable("x").reveal());
    }

    @Test
    void equalityComparesRevealedValue() {
        assertEquals(SecretString.of("s3cr3t"), SecretString.of("s3cr3t"));
        assertEquals(SecretString.of("s3cr3t").hashCode(), SecretString.of("s3cr3t").hashCode());
        assertNotEquals(SecretString.of("s3cr3t"), SecretString.of("other"));
    }

    @Test
    void toStringIsRedacted() {
        assertThat(SecretString.of("s3cr3t").toString())
                .contains("<redacted>")
                .doesNotContain("s3cr3t");
    }

    @Test
    void sizeAndBlankness() {
        var secret = SecretString.of(" s3cr3t ");
        assertEquals(8, secret.length());
        assertThat(secret.isBlank()).isFalse();
        assertThat(SecretString.of("  ").isBlank()).isTrue();
        assertThat(SecretString.of("").isEmpty()).isTrue();
    }

    @Test
    void sizeCountsUtf16CodeUnits() {
        assertEquals(2, SecretString.of("😀").length());
    }

    @Test
    void startsWithVariants() {
        var secret = SecretString.of("glrt-TOKEN");
        assertThat(secret.startsWith("glrt-")).isTrue();
        assertThat(secret.startsWith("GLRT-")).isFalse();
        assertThat(secret.startsWithIgnoreCase("GLRT-")).isTrue();
    }

    @Test
    void prependAndAppendStayRedacted() {
        var secret = SecretString.of("TOKEN");
        assertEquals("glrt-TOKEN", secret.prepend("glrt-").reveal());
        assertEquals("TOKEN!", secret.append("!").reveal());
        assertThat(secret.prepend("glrt-").toString()).contains("<redacted>").doesNotContain("TOKEN");
    }

    @Test
    void stripPrefixAndSuffix() {
        var secret = SecretString.of("glrt-TOKEN-end");
        assertEquals("TOKEN-end", secret.stripPrefix("glrt-").reveal());
        assertEquals("TOKEN-end", secret.stripPrefixIgnoreCase("GLRT-").reveal());
        assertEquals("glrt-TOKEN", secret.stripSuffix("-end").reveal());
        assertEquals("glrt-TOKEN-end", secret.stripPrefix("GLRT-").reveal());
        assertEquals("glrt-TOKEN-end", secret.stripSuffix("-miss").reveal());
    }

    @Test
    void stripOnlyTouchesLeadingOrTrailingAffix() {
        var inner = SecretString.of("eyJ.a-glrt-b.c");

        assertSame(inner, inner.stripPrefix("glrt-"));
        assertSame(inner, inner.stripSuffix("glrt-a"));
        assertEquals("a-glrt-b.c", SecretString.of("glrt-a-glrt-b.c").stripPrefix("glrt-").reveal());
    }

    @Test
    void noMatchStripReturnsSameInstance() {
        var secret = SecretString.of("TOKEN");

        assertSame(secret, secret.stripPrefix("glrt-"));
        assertSame(secret, secret.stripPrefixIgnoreCase("GLRT-"));
        assertSame(secret, secret.stripSuffix("-end"));
    }

    @Test
    void prependAndAppendAlwaysReturnNewInstances() {
        var secret = SecretString.of("TOKEN");

        assertNotSame(secret, secret.prepend(""));
        assertNotSame(secret, secret.append(""));
    }

    @Test
    void transformedValuesStayRedactedInLogs() {
        var secret = SecretString.of("TOKEN");

        assertThat(secret.prepend("glrt-").stripPrefix("glrt-").toString())
                .contains("<redacted>")
                .doesNotContain("TOKEN");
    }
}
