/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.avatar.AvatarCrop;
import org.febit.libci.platform.common.domain.avatar.AvatarImageFormat;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

@Service
public class AvatarImages {

    private static final float JPEG_QUALITY = 0.92f;

    public AvatarSize readSize(InputStream in, AvatarImageFormat format) throws IOException {
        var readers = ImageIO.getImageReadersByFormatName(format.readerName());
        if (!readers.hasNext()) {
            throw Errors.BAD_REQUEST.exception("Unsupported image format: {0}", format);
        }
        var reader = readers.next();
        try (ImageInputStream iis = ImageIO.createImageInputStream(in)) {
            if (iis == null) {
                throw Errors.BAD_REQUEST.exception("Broken image stream");
            }
            reader.setInput(iis, true, true);
            return new AvatarSize(reader.getWidth(0), reader.getHeight(0));
        } finally {
            reader.dispose();
        }
    }

    public BufferedImage decode(InputStream in) throws IOException {
        var image = ImageIO.read(in);
        if (image == null) {
            throw Errors.BAD_REQUEST.exception("Broken image");
        }
        return image;
    }

    public BufferedImage toOriginal(BufferedImage source, int maxEdge) {
        int width = source.getWidth();
        int height = source.getHeight();
        int longest = Math.max(width, height);
        if (longest <= maxEdge) {
            return source;
        }
        double scale = (double) maxEdge / longest;
        return resize(
                source,
                Math.max(1, (int) Math.round(width * scale)),
                Math.max(1, (int) Math.round(height * scale))
        );
    }

    public BufferedImage cropSquare(BufferedImage original, AvatarCrop crop) {
        int mw = original.getWidth();
        int mh = original.getHeight();
        int x = Math.clamp(crop.x(), 0, mw - 1);
        int y = Math.clamp(crop.y(), 0, mh - 1);
        int w = Math.clamp(crop.w(), 1, mw - x);
        int h = Math.clamp(crop.h(), 1, mh - y);
        int size = Math.min(w, h);
        return original.getSubimage(x, y, size, size);
    }

    public BufferedImage resize(BufferedImage source, int size) {
        int width = source.getWidth();
        int height = source.getHeight();
        int longest = Math.max(width, height);
        if (longest <= size) {
            return source;
        }
        double scale = (double) size / longest;
        return resize(source, (int) Math.round(width * scale), (int) Math.round(height * scale));
    }

    public byte[] encode(BufferedImage image, AvatarImageFormat format) throws IOException {
        var out = new ByteArrayOutputStream();
        if (format == AvatarImageFormat.JPEG) {
            writeJpeg(image, out);
        } else {
            ImageIO.write(image, AvatarImageFormat.PNG.readerName(), out);
        }
        return out.toByteArray();
    }

    private void writeJpeg(BufferedImage image, ByteArrayOutputStream out) throws IOException {
        var writer = ImageIO.getImageWritersByFormatName(AvatarImageFormat.JPEG.readerName()).next();
        var param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(JPEG_QUALITY);
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            writer.write(null, new IIOImage(toRgb(image), null, null), param);
        } finally {
            writer.dispose();
        }
    }

    private BufferedImage resize(BufferedImage source, int width, int height) {
        var scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return scaled;
    }

    private BufferedImage toRgb(BufferedImage source) {
        if (source.getType() == BufferedImage.TYPE_INT_RGB) {
            return source;
        }
        var rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try {
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }
        return rgb;
    }
}
