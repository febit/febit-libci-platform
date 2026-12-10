/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.avatar.AvatarCrop;
import org.febit.libci.platform.common.domain.avatar.AvatarImageFormat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class AvatarImagesTest {

    private final AvatarImages images = new AvatarImages();

    private byte[] encode(BufferedImage image, String format) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    private InputStream in(byte[] bytes) {
        return new ByteArrayInputStream(bytes);
    }

    @Test
    void probeRecognizesFormatsByMagicBytes() throws IOException {
        var png = encode(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png");
        var jpeg = encode(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "jpg");
        var gif = encode(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "gif");

        assertEquals(AvatarImageFormat.PNG, AvatarImageFormat.probe(png));
        assertEquals(AvatarImageFormat.JPEG, AvatarImageFormat.probe(jpeg));
        assertEquals(AvatarImageFormat.GIF, AvatarImageFormat.probe(gif));
        assertNull(AvatarImageFormat.probe(new byte[]{1, 2, 3, 4, 5}));
    }

    @Test
    void readSizeReturnsRealDimensions() throws IOException {
        var image = new BufferedImage(123, 45, BufferedImage.TYPE_INT_RGB);
        var size = images.readSize(in(encode(image, "png")), AvatarImageFormat.PNG);
        assertEquals(123, size.width());
        assertEquals(45, size.height());
    }

    @Test
    void defaultSelectionIsCenteredMaxInscribedSquare() {
        var crop = AvatarCrop.centered(200, 100);
        assertEquals(100, crop.w());
        assertEquals(50, crop.x());
        assertEquals(0, crop.y());
    }

    @Test
    void cropSquareReturnsNativeSquare() {
        var original = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
        var cropped = images.cropSquare(original, AvatarCrop.centered(200, 100));
        assertEquals(100, cropped.getWidth());
        assertEquals(100, cropped.getHeight());
    }

    @Test
    void resizeShrinksLongestSideToTargetWithoutUpscaling() {
        var img = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        var small = images.resize(img, 64);
        assertEquals(64, small.getWidth());
        assertEquals(64, small.getHeight());
        assertSame(img, images.resize(img, 256));
    }

    @Test
    void toOriginalDownscalesOnlyWhenExceedingMaxEdge() {
        var wide = new BufferedImage(4000, 100, BufferedImage.TYPE_INT_RGB);
        var scaled = images.toOriginal(wide, 2048);
        assertEquals(2048, scaled.getWidth());
        assertThat(scaled.getHeight()).isBetween(50, 52);

        var small = new BufferedImage(100, 80, BufferedImage.TYPE_INT_RGB);
        assertSame(small, images.toOriginal(small, 2048));
    }

    @Test
    void encodeDecodeRoundtripPreservesDimensions() throws IOException {
        var image = new BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB);
        var bytes = images.encode(image, AvatarImageFormat.PNG);
        var decoded = images.decode(in(bytes));
        assertEquals(64, decoded.getWidth());
        assertEquals(48, decoded.getHeight());
    }
}
