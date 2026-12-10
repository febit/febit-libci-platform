/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimitedInputStreamTest {

    private static LimitedInputStream stream(String body, int limit) {
        return new LimitedInputStream(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)), limit);
    }

    @Test
    void readsAFittingBodyToTheEnd() throws IOException {
        var stream = stream("hello", 5);

        assertArrayEquals("hello".getBytes(StandardCharsets.UTF_8), stream.readAllBytes());
        assertFalse(stream.exceeded());
    }

    @Test
    void failsExactlyWhenTheLimitIsCrossed() {
        var stream = stream("hello", 4);

        assertThrows(LimitedInputStream.PayloadTooLargeException.class, stream::readAllBytes);
        assertTrue(stream.exceeded());
    }

    @Test
    void supportsSingleByteReads() throws IOException {
        var stream = stream("ab", 2);

        assertEquals('a', stream.read());
        assertEquals('b', stream.read());
        assertEquals(-1, stream.read());
        assertFalse(stream.exceeded());
    }

    @Test
    void flagsTheSizeRejectionForTheCaller() {
        var stream = stream("toolong", 3);

        assertThrows(IOException.class, stream::readAllBytes);
        assertTrue(stream.exceeded());
    }
}
