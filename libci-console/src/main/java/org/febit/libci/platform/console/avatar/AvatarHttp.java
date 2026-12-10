/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

/**
 * Derived images are immutable-cached, the original is never cached.
 */
@Slf4j
@UtilityClass
public class AvatarHttp {

    private static final String IMMUTABLE_CACHE = "public, max-age=31536000, immutable";

    public static ResponseEntity<byte[]> derived(Path path) {
        return of(path, IMMUTABLE_CACHE);
    }

    public static ResponseEntity<byte[]> original(Path path) {
        return of(path, "no-cache");
    }

    public static ResponseEntity<byte[]> derived(AvatarService avatars, AvatarOwner owner, Long id, int rev, int size) {
        if (rev <= 0) {
            return ResponseEntity.notFound().build();
        }
        AvatarImageProcessor.checkTier(size);
        if (avatars.revision(owner, id) != rev) {
            return ResponseEntity.notFound().build();
        }
        var path = avatars.resolve(owner, id, size);
        return path == null ? ResponseEntity.notFound().build() : derived(path);
    }

    public static ResponseEntity<byte[]> original(AvatarService avatars, AvatarOwner owner, Long id) {
        var path = avatars.original(owner, id);
        return path == null ? ResponseEntity.notFound().build() : original(path);
    }

    private static ResponseEntity<byte[]> of(Path path, String cacheControl) {
        try {
            var bytes = Files.readAllBytes(path);
            var headers = new HttpHeaders();
            headers.setContentType(contentType(path));
            headers.setCacheControl(cacheControl);
            return ResponseEntity.ok().headers(headers).body(bytes);
        } catch (NoSuchFileException e) {
            // The version in the URL outlived the file (concurrent removal or a rolled-back delete): stale, not broken.
            log.debug("[Avatar] Avatar file is gone: {}", path);
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            log.warn("[Avatar] IO failure degraded to 404 for avatar file {}", path, e);
            return ResponseEntity.notFound().build();
        }
    }

    private static MediaType contentType(Path path) {
        var name = path.getFileName().toString().toLowerCase();
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
            return MediaType.IMAGE_JPEG;
        }
        return MediaType.IMAGE_PNG;
    }
}
