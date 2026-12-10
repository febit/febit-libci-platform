/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.avatar.AvatarImageFormat;
import org.febit.libci.platform.console.config.AvatarProps;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Overwrites must go through a temp file + atomic rename, never a plain in-place overwrite.
 */
@Slf4j
@Service
public class AvatarStore {

    private static final String ORIGINAL_PREFIX = "original.";
    private static final String LEGACY_MASTER_PREFIX = "master.";
    private static final String TMP_SUFFIX = ".tmp";
    private static final List<AvatarImageFormat> ORIGINAL_FORMATS =
            List.of(AvatarImageFormat.PNG, AvatarImageFormat.JPEG);

    private final Path root;

    public AvatarStore(AvatarProps props) {
        this.root = Path.of(props.storeDir());
    }

    private static String avatarFile(int size) {
        return "avatar-" + size + ".png";
    }

    public void writeOriginal(AvatarOwner owner, long id, byte[] bytes, AvatarImageFormat format) throws IOException {
        var dir = dirOf(owner, id);
        write(dir.resolve(ORIGINAL_PREFIX + format.extension()), bytes);
        for (var stale : ORIGINAL_FORMATS) {
            if (stale != format) {
                Files.deleteIfExists(dir.resolve(ORIGINAL_PREFIX + stale.extension()));
                Files.deleteIfExists(dir.resolve(LEGACY_MASTER_PREFIX + stale.extension()));
            }
        }
    }

    public void writeAvatar(AvatarOwner owner, long id, int size, byte[] bytes) throws IOException {
        write(dirOf(owner, id).resolve(avatarFile(size)), bytes);
    }

    @Nullable
    public Path findOriginal(AvatarOwner owner, long id) {
        var dir = dirOf(owner, id);
        for (var format : ORIGINAL_FORMATS) {
            var original = dir.resolve(ORIGINAL_PREFIX + format.extension());
            if (Files.isRegularFile(original)) {
                return original;
            }
            var legacy = dir.resolve(LEGACY_MASTER_PREFIX + format.extension());
            if (Files.isRegularFile(legacy)) {
                return legacy;
            }
        }
        return null;
    }

    @Nullable
    public Path resolveOriginal(AvatarOwner owner, long id, AvatarImageFormat format) {
        var dir = dirOf(owner, id);
        var original = dir.resolve(ORIGINAL_PREFIX + format.extension());
        if (Files.isRegularFile(original)) {
            return original;
        }
        var legacy = dir.resolve(LEGACY_MASTER_PREFIX + format.extension());
        return Files.isRegularFile(legacy) ? legacy : null;
    }

    @Nullable
    public Path findAvatar(AvatarOwner owner, long id, int size) {
        var path = dirOf(owner, id).resolve(avatarFile(size));
        return Files.isRegularFile(path) ? path : null;
    }

    public void delete(AvatarOwner owner, long id) throws IOException {
        var dir = dirOf(owner, id);
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (var entries = Files.list(dir)) {
            for (var path : entries.toList()) {
                Files.deleteIfExists(path);
            }
        }
        Files.deleteIfExists(dir);
    }

    private Path dirOf(AvatarOwner owner, long id) {
        return root.resolve(owner.dir()).resolve(Long.toString(id));
    }

    private void write(Path target, byte[] bytes) throws IOException {
        Files.createDirectories(target.getParent());
        var tmp = target.resolveSibling(target.getFileName() + TMP_SUFFIX);
        try {
            Files.write(tmp, bytes);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ignored) {
            log.trace("[Avatar] Atomic move not supported, falling back to non-atomic move target={}", target);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
