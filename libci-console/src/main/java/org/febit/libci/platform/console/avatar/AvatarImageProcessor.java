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
import org.febit.libci.platform.common.domain.avatar.AvatarMeta;
import org.febit.libci.platform.console.config.AvatarProps;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class AvatarImageProcessor {

    public static final int AVATAR_SMALL = 64;
    public static final int AVATAR_LARGE = 256;
    private static final int[] AVATAR_TIERS = {AVATAR_SMALL, AVATAR_LARGE};

    private final AvatarImages images;
    private final AvatarStore store;
    private final AvatarProps props;

    public static boolean isAvatarTier(int size) {
        for (var tier : AVATAR_TIERS) {
            if (tier == size) {
                return true;
            }
        }
        return false;
    }

    public static void checkTier(int size) {
        Errors.BAD_REQUEST.whenFalse(
                isAvatarTier(size),
                String.format("Unsupported avatar size: %d, expected %d or %d", size, AVATAR_SMALL, AVATAR_LARGE)
        );
    }

    private static AvatarImageFormat formatOf(Path originalPath) {
        var name = originalPath.getFileName().toString();
        return name.endsWith(AvatarImageFormat.JPEG.extension()) ? AvatarImageFormat.JPEG : AvatarImageFormat.PNG;
    }

    private static AvatarUploadResult summarize(
            BufferedImage image, AvatarImageFormat format, byte[] originalBytes
    ) {
        var contentType = format == AvatarImageFormat.JPEG ? "image/jpeg" : "image/png";
        return new AvatarUploadResult(
                image.getWidth(),
                image.getHeight(),
                AvatarCrop.centered(image.getWidth(), image.getHeight()),
                format,
                contentType,
                Base64.getEncoder().encodeToString(originalBytes)
        );
    }

    public AvatarUploadResult upload(AvatarOwner owner, long id, InputStream in, long size) {
        var uploaded = readUpload(in, size);
        var normalized = decodeOriginal(uploaded);
        var storeFormat = uploaded.format().originalFormat();
        var originalBytes = encodeOriginal(owner, id, normalized, storeFormat);
        persistOriginal(owner, id, originalBytes, storeFormat);
        return summarize(normalized, storeFormat, originalBytes);
    }

    private UploadedImage readUpload(InputStream in, long size) {
        var maxBytes = props.uploadMax().toBytes();
        Errors.BAD_REQUEST.whenFalse(
                size <= maxBytes,
                String.format("Image too large: %d bytes exceeds limit %d", size, maxBytes)
        );
        byte[] raw;
        try {
            raw = in.readAllBytes();
        } catch (IOException e) {
            log.error("[Avatar] Failed to read uploaded image bytes", e);
            throw Errors.BAD_REQUEST.exception("Unreadable image upload");
        }
        var format = AvatarImageFormat.probe(raw);
        Errors.BAD_REQUEST.whenNull(format, "Unsupported or corrupted image");
        return new UploadedImage(raw, format);
    }

    /**
     * The real pixel size is checked before decoding: a decompression bomb has far more pixels than bytes, so a byte
     * cap cannot stop it.
     */
    private BufferedImage decodeOriginal(UploadedImage uploaded) {
        int longest;
        try {
            longest = images.readSize(new ByteArrayInputStream(uploaded.raw()), uploaded.format()).longestEdge();
        } catch (IOException e) {
            log.error("[Avatar] Failed to probe uploaded image dimensions", e);
            throw Errors.BAD_REQUEST.exception("Unreadable image dimensions");
        }
        Errors.BAD_REQUEST.whenFalse(
                (long) longest <= props.sourceMaxEdge(),
                String.format("Image too large: longest edge %d exceeds %d", longest, props.sourceMaxEdge())
        );

        BufferedImage original;
        try {
            original = images.decode(new ByteArrayInputStream(uploaded.raw()));
        } catch (IOException e) {
            log.error("[Avatar] Failed to decode uploaded image", e);
            throw Errors.BAD_REQUEST.exception("Failed to decode image");
        }
        return images.toOriginal(original, props.originalMaxEdge());
    }

    private byte[] encodeOriginal(AvatarOwner owner, long id, BufferedImage image, AvatarImageFormat format) {
        try {
            return images.encode(image, format);
        } catch (IOException e) {
            log.error("[Avatar] Failed to encode original image owner={} id={}", owner, id, e);
            throw Errors.SYSTEM.exception("Failed to encode original image");
        }
    }

    private void persistOriginal(AvatarOwner owner, long id, byte[] originalBytes, AvatarImageFormat format) {
        try {
            store.writeOriginal(owner, id, originalBytes, format);
        } catch (IOException e) {
            log.error("[Avatar] Failed to store original image owner={} id={}", owner, id, e);
            throw Errors.SYSTEM.exception("Failed to store original image");
        }
    }

    public AvatarMeta apply(
            AvatarOwner owner, long id, @Nullable AvatarCrop crop, @Nullable AvatarImageFormat knownFormat
    ) {
        var originalPath = knownFormat != null
                ? store.resolveOriginal(owner, id, knownFormat)
                : store.findOriginal(owner, id);
        Errors.BAD_REQUEST.whenNull(originalPath, "No uploaded original image; upload first");
        BufferedImage original;
        try (var in = Files.newInputStream(originalPath)) {
            original = images.decode(in);
        } catch (IOException e) {
            log.error("[Avatar] Failed to read original image owner={} id={}", owner, id, e);
            throw Errors.SYSTEM.exception("Failed to read original image");
        }
        var format = knownFormat != null ? knownFormat : formatOf(originalPath);
        var effective = crop == null
                ? AvatarCrop.centered(original.getWidth(), original.getHeight())
                : crop;
        var square = images.cropSquare(original, effective);
        try {
            for (var tier : AVATAR_TIERS) {
                store.writeAvatar(owner, id, tier, images.encode(images.resize(square, tier), AvatarImageFormat.PNG));
            }
        } catch (IOException e) {
            log.error("[Avatar] Failed to store avatar tiers owner={} id={}", owner, id, e);
            throw Errors.SYSTEM.exception("Failed to store avatar");
        }
        return AvatarMeta.applied(effective, format, original.getWidth(), original.getHeight());
    }

    public void remove(AvatarOwner owner, long id) {
        try {
            store.delete(owner, id);
        } catch (IOException e) {
            // Cleanup failure must not abort removal; the DB version still goes negative (404 for stale URLs).
            log.warn("[Avatar] Failed to remove avatar files for {}/{}", owner, id, e);
        }
    }

    @Nullable
    public Path resolve(AvatarOwner owner, long id, int size) {
        return store.findAvatar(owner, id, size);
    }

    @Nullable
    public Path resolveOriginal(AvatarOwner owner, long id, AvatarImageFormat format) {
        return store.resolveOriginal(owner, id, format);
    }

    private record UploadedImage(byte[] raw, AvatarImageFormat format) {
    }
}
