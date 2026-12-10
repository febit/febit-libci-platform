/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import org.febit.libci.platform.common.domain.avatar.AvatarImageFormat;
import org.febit.libci.platform.console.config.AvatarProps;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AvatarImageProcessorTest {

    private final AvatarImages images = spy(new AvatarImages());
    private final AvatarStore store = mock(AvatarStore.class);
    private final AvatarProps props = mock(AvatarProps.class);
    private final AvatarImageProcessor processor = new AvatarImageProcessor(images, store, props);

    @Test
    void rejectsOversizedSourceByDimensionBeforeDecode() throws IOException {
        var raw = images.encode(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), AvatarImageFormat.PNG);
        when(props.uploadMax()).thenReturn(DataSize.ofBytes(10_000_000));
        when(props.sourceMaxEdge()).thenReturn(2048);
        doReturn(new AvatarSize(100_000, 10))
                .when(images).readSize(any(InputStream.class), eq(AvatarImageFormat.PNG));
        // doReturn, not when(...): on a spy the latter really calls decode(null) and throws.
        doReturn(new BufferedImage(100_000, 10, BufferedImage.TYPE_INT_RGB))
                .when(images).decode(any(InputStream.class));

        assertThrows(RuntimeException.class, () -> processor.upload(AvatarOwner.ACCOUNT, 1L, new ByteArrayInputStream(raw), raw.length));

        // Oversize must be rejected before decode, or a pixel bomb allocates first (DoS).
        verify(images, never()).decode(any(InputStream.class));
    }

    @Test
    void uploadsWithinLimitAndDecodesOnce() throws IOException {
        var raw = images.encode(new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB), AvatarImageFormat.PNG);
        when(props.uploadMax()).thenReturn(DataSize.ofBytes(10_000_000));
        when(props.sourceMaxEdge()).thenReturn(2048);
        when(props.originalMaxEdge()).thenReturn(2048);

        var result = processor.upload(AvatarOwner.ACCOUNT, 1L, new ByteArrayInputStream(raw), raw.length);

        assertEquals(64, result.width());
        assertEquals(64, result.height());
        verify(images).decode(any(InputStream.class));
        verify(images).toOriginal(any(BufferedImage.class), anyInt());
    }
}
