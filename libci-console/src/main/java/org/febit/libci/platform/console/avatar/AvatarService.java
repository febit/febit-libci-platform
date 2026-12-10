/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.avatar.AvatarCrop;
import org.febit.libci.platform.common.domain.avatar.AvatarMeta;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;

@Slf4j
@Service
@RequiredArgsConstructor
public class AvatarService {

    private final AppAuth auth;
    private final AvatarImageProcessor images;
    private final AvatarBindings bindings;

    @Transactional(rollbackFor = Exception.class)
    public void apply(AvatarOwner owner, Long id, @Nullable AvatarCrop crop) {
        var binding = bindings.get(owner);
        var dao = binding.dao();
        var meta = dao.getAvatarMeta(id);
        var knownFormat = meta == null ? null : meta.originalFormat();
        dao.replaceAvatar(id, images.apply(owner, id, crop, knownFormat), auth);
        binding.afterApply(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(AvatarOwner owner, Long id) {
        var dao = bindings.get(owner).dao();
        images.remove(owner, id);
        dao.resetAvatar(id, auth);
    }

    public AvatarUploadResult upload(AvatarOwner owner, Long id, MultipartFile file) {
        var dao = bindings.get(owner).dao();
        try (var in = file.getInputStream()) {
            var result = images.upload(owner, id, in, file.getSize());
            var meta = AvatarMeta.uploaded(result.originalFormat(), result.width(), result.height());
            dao.updateAvatarMeta(id, meta, auth);
            return result;
        } catch (IOException e) {
            log.error("[Avatar] Failed to read {} avatar upload stream id={}", owner, id, e);
            throw Errors.SYSTEM.exception("Unreadable upload");
        }
    }

    @Nullable
    public Path resolve(AvatarOwner owner, Long id, int size) {
        return images.resolve(owner, id, size);
    }

    @Nullable
    public Path original(AvatarOwner owner, Long id) {
        var meta = bindings.get(owner).dao().getAvatarMeta(id);
        if (meta == null || meta.originalFormat() == null) {
            return null;
        }
        return images.resolveOriginal(owner, id, meta.originalFormat());
    }

    @Nullable
    public AvatarMeta meta(AvatarOwner owner, Long id) {
        return bindings.get(owner).dao().getAvatarMeta(id);
    }

    public int revision(AvatarOwner owner, Long id) {
        return bindings.get(owner).dao().getAvatarRevision(id);
    }
}
