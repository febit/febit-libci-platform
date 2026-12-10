/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AvatarHttpTest {

    private static final long ID = 7L;

    private final AvatarService service = mock(AvatarService.class);

    @Test
    void staleRevisionIsNotFound() {
        assertThat(AvatarHttp.derived(service, AvatarOwner.PROJECT, ID, 0, AvatarImageProcessor.AVATAR_SMALL).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unsupportedTierIsRejected() {
        assertThatThrownBy(() -> AvatarHttp.derived(service, AvatarOwner.PROJECT, ID, 1, 100))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Unsupported avatar size: 100");
    }

    @Test
    void revisionMismatchIsNotFound() {
        when(service.revision(AvatarOwner.PROJECT, ID)).thenReturn(6);

        assertThat(AvatarHttp.derived(service, AvatarOwner.PROJECT, ID, 5, AvatarImageProcessor.AVATAR_SMALL).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void missingTierFileIsNotFound() {
        when(service.revision(AvatarOwner.PROJECT, ID)).thenReturn(5);

        assertThat(AvatarHttp.derived(service, AvatarOwner.PROJECT, ID, 5, AvatarImageProcessor.AVATAR_SMALL).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void servesImmutableDerivedBytes(@TempDir Path tempDir) throws IOException {
        var path = Files.write(tempDir.resolve("64.png"), new byte[] {1, 2, 3});
        when(service.revision(AvatarOwner.PROJECT, ID)).thenReturn(5);
        when(service.resolve(AvatarOwner.PROJECT, ID, AvatarImageProcessor.AVATAR_LARGE)).thenReturn(path);

        var response = AvatarHttp.derived(service, AvatarOwner.PROJECT, ID, 5, AvatarImageProcessor.AVATAR_LARGE);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(1, 2, 3);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
        assertThat(response.getHeaders().getCacheControl()).contains("immutable");
    }

    @Test
    void missingOriginalFileIsNotFound() {
        assertThat(AvatarHttp.original(service, AvatarOwner.PROJECT, ID).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void servesUncachedOriginalBytes(@TempDir Path tempDir) throws IOException {
        var path = Files.write(tempDir.resolve("original.jpg"), "jpeg".getBytes(StandardCharsets.UTF_8));
        when(service.original(AvatarOwner.PROJECT, ID)).thenReturn(path);

        var response = AvatarHttp.original(service, AvatarOwner.PROJECT, ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_JPEG);
        assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-cache");
    }

    @Test
    void unreadableFileIsNotFound(@TempDir Path tempDir) {
        var missing = tempDir.resolve("gone.png");

        ResponseEntity<byte[]> response = AvatarHttp.derived(missing);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNull();
    }
}
