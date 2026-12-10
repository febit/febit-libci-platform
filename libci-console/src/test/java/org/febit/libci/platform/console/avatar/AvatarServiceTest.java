/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.febit.boot.auth.AuthSubject;
import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.multipart.MultipartFile;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.avatar.AvatarCrop;
import org.febit.libci.platform.common.domain.avatar.AvatarImageFormat;
import org.febit.libci.platform.common.domain.avatar.AvatarMeta;

import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AvatarServiceTest {

    private static final long ID = 7L;
    private static final AvatarCrop CROP = new AvatarCrop(0, 0, 400, 400);

    private final AppAuth auth = mock(AppAuth.class);
    private final AvatarImageProcessor images = mock(AvatarImageProcessor.class);
    private final AvatarBindings bindings = mock(AvatarBindings.class);
    private final FakeDao dao = new FakeDao();
    private final List<Long> applied = new ArrayList<>();
    private final AvatarService service = new AvatarService(auth, images, bindings);

    @BeforeEach
    void bindProject() {
        when(bindings.get(AvatarOwner.PROJECT)).thenReturn(new AvatarBinding(dao, applied::add));
    }

    @Test
    void applyUsesStoredOriginalFormat() {
        dao.meta = AvatarMeta.uploaded(AvatarImageFormat.JPEG, 800, 600);
        var appliedMeta = AvatarMeta.applied(CROP, AvatarImageFormat.JPEG, 800, 600);
        when(images.apply(AvatarOwner.PROJECT, ID, CROP, AvatarImageFormat.JPEG)).thenReturn(appliedMeta);

        service.apply(AvatarOwner.PROJECT, ID, CROP);

        assertThat(dao.replacedId).isEqualTo(ID);
        assertThat(dao.replacedMeta).isEqualTo(appliedMeta);
        assertThat(applied).containsExactly(ID);
    }

    @Test
    void applyWithoutStoredMetaHasNoKnownFormat() {
        var appliedMeta = AvatarMeta.applied(CROP, AvatarImageFormat.PNG, 100, 100);
        when(images.apply(AvatarOwner.PROJECT, ID, CROP, null)).thenReturn(appliedMeta);

        service.apply(AvatarOwner.PROJECT, ID, CROP);

        assertThat(dao.replacedMeta).isEqualTo(appliedMeta);
    }

    @Test
    void deleteDropsFilesThenResetsRevision() {
        service.delete(AvatarOwner.PROJECT, ID);

        verify(images).remove(AvatarOwner.PROJECT, ID);
        assertThat(dao.resetId).isEqualTo(ID);
    }

    @Test
    void originalRequiresAStoredFormat() {
        assertThat(service.original(AvatarOwner.PROJECT, ID)).isNull();
        assertThat(service.revision(AvatarOwner.PROJECT, ID)).isZero();

        dao.meta = new AvatarMeta(null, null);
        assertThat(service.original(AvatarOwner.PROJECT, ID)).isNull();

        var path = Path.of("avatars/project/7/original.png");
        dao.meta = AvatarMeta.uploaded(AvatarImageFormat.PNG, 100, 100);
        when(images.resolveOriginal(AvatarOwner.PROJECT, ID, AvatarImageFormat.PNG)).thenReturn(path);
        assertThat(service.original(AvatarOwner.PROJECT, ID)).isEqualTo(path);
    }

    @Test
    void revisionComesFromTheDao() {
        dao.revision = 3;

        assertThat(service.revision(AvatarOwner.PROJECT, ID)).isEqualTo(3);
    }

    @Test
    void uploadStoresOriginalMeta() throws IOException {
        var file = mock(MultipartFile.class);
        when(file.getInputStream()).thenReturn(new ByteArrayInputStream(new byte[] {1, 2, 3}));
        when(file.getSize()).thenReturn(3L);
        var result = new AvatarUploadResult(
                800, 600, CROP, AvatarImageFormat.PNG, "image/png", "AQID"
        );
        when(images.upload(eq(AvatarOwner.PROJECT), eq(ID), any(InputStream.class), eq(3L)))
                .thenReturn(result);

        assertThat(service.upload(AvatarOwner.PROJECT, ID, file)).isEqualTo(result);
        assertThat(dao.updatedMeta).isEqualTo(AvatarMeta.uploaded(AvatarImageFormat.PNG, 800, 600));
    }

    @Test
    void uploadRejectsUnreadableStream() throws IOException {
        var file = mock(MultipartFile.class);
        when(file.getInputStream()).thenThrow(new IOException("broken"));

        assertThatThrownBy(() -> service.upload(AvatarOwner.PROJECT, ID, file))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Unreadable upload");
        assertThat(dao.updatedMeta).isNull();
        verify(images, never()).upload(any(), anyLong(), any(), anyLong());
    }

    @Test
    void resolveDelegatesToImageProcessor(@TempDir Path tempDir) throws IOException {
        var path = Files.createFile(tempDir.resolve("64.png"));
        when(images.resolve(AvatarOwner.PROJECT, ID, AvatarImageProcessor.AVATAR_SMALL)).thenReturn(path);

        assertThat(service.resolve(AvatarOwner.PROJECT, ID, AvatarImageProcessor.AVATAR_SMALL)).isEqualTo(path);
    }

    private static final class FakeDao implements AvatarDao {

        private @Nullable AvatarMeta meta;
        private int revision;
        private @Nullable Long replacedId;
        private @Nullable AvatarMeta replacedMeta;
        private @Nullable AvatarMeta updatedMeta;
        private @Nullable Long resetId;

        @Override
        public @Nullable AvatarMeta getAvatarMeta(Long id) {
            return meta;
        }

        @Override
        public int getAvatarRevision(Long id) {
            return revision;
        }

        @Override
        public int replaceAvatar(Long id, AvatarMeta meta, AuthSubject auth) {
            this.replacedId = id;
            this.replacedMeta = meta;
            return 1;
        }

        @Override
        public int updateAvatarMeta(Long id, AvatarMeta meta, AuthSubject auth) {
            this.updatedMeta = meta;
            return 1;
        }

        @Override
        public int resetAvatar(Long id, AuthSubject auth) {
            this.resetId = id;
            return 1;
        }
    }
}
