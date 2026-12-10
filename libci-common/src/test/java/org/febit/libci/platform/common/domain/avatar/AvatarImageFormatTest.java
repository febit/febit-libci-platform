/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.avatar;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class AvatarImageFormatTest {

    private static final byte[] PNG_HEAD = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] JPEG_HEAD = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] GIF_HEAD = {'G', 'I', 'F', '8'};

    @Test
    void probesByMagicBytes() {
        assertEquals(AvatarImageFormat.PNG, AvatarImageFormat.probe(PNG_HEAD));
        assertEquals(AvatarImageFormat.JPEG, AvatarImageFormat.probe(JPEG_HEAD));
        assertEquals(AvatarImageFormat.GIF, AvatarImageFormat.probe(GIF_HEAD));
    }

    @Test
    void probesPayloadWithTrailingBytes() {
        var payload = new byte[]{'G', 'I', 'F', '8', '9', 'a', 0x01, 0x02};
        assertEquals(AvatarImageFormat.GIF, AvatarImageFormat.probe(payload));
    }

    @Test
    void rejectsUnknownAndShortHeads() {
        assertNull(AvatarImageFormat.probe(new byte[]{'B', 'M', 0x00, 0x00}));
        assertNull(AvatarImageFormat.probe(new byte[]{(byte) 0xFF, (byte) 0xD8}));
        assertNull(AvatarImageFormat.probe(new byte[0]));
    }

    @Test
    void rejectsHeadWithWrongByteInsideMagic() {
        var corrupted = new byte[]{(byte) 0x89, 'P', 'N', 'X', 0x0D, 0x0A, 0x1A, 0x0A};
        assertNull(AvatarImageFormat.probe(corrupted));
    }

    @TableTest("""
            Scenario | format | extension | readerName | expectOriginalFormat
            png      | PNG    | png       | png        | PNG
            jpeg     | JPEG   | jpg       | jpeg       | JPEG
            gif      | GIF    | gif       | gif        | PNG
                    """)
            void reportsMetadata(AvatarImageFormat format, String extension,
                                 String readerName, AvatarImageFormat expectOriginalFormat) {
                assertThat(format.extension()).as("extension of %s", format).isEqualTo(extension);
                assertThat(format.readerName()).as("readerName of %s", format).isEqualTo(readerName);
                assertThat(format.originalFormat()).as("originalFormat of %s", format).isEqualTo(expectOriginalFormat);
    }
}
