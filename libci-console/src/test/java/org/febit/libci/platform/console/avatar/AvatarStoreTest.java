/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;

import org.febit.libci.platform.common.domain.avatar.AvatarImageFormat;
import org.febit.libci.platform.console.config.AvatarProps;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class AvatarStoreTest {

    private static final long ACCOUNT_ID = 7L;
    private static final byte[] PNG_BYTES = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};
    private static final byte[] JPEG_BYTES = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 4, 5, 6};

    @TempDir
    private Path tempDir;

    private AvatarStore store() {
        return new AvatarStore(new AvatarProps(
                tempDir.toString(),
                DataSize.ofMegabytes(2),
                1024,
                512
        ));
    }

    private Path accountDir() {
        return tempDir.resolve(AvatarOwner.ACCOUNT.dir()).resolve(Long.toString(ACCOUNT_ID));
    }

    @Test
    void writeOriginal_writesFileUnderOwnerDirectory() throws IOException {
        var store = store();

        store.writeOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, PNG_BYTES, AvatarImageFormat.PNG);

        var path = accountDir().resolve("original.png");
        assertTrue(Files.isRegularFile(path));
        assertArrayEquals(PNG_BYTES, Files.readAllBytes(path));
    }

    @Test
    void writeOriginal_purgesStaleFormatOnSwitch() throws IOException {
        var store = store();
        store.writeOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, PNG_BYTES, AvatarImageFormat.PNG);

        store.writeOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, JPEG_BYTES, AvatarImageFormat.JPEG);

        assertFalse(Files.exists(accountDir().resolve("original.png")));
        assertArrayEquals(JPEG_BYTES, Files.readAllBytes(accountDir().resolve("original.jpg")));
    }

    @Test
    void writeOriginal_overwritesWithoutLeavingTempFile() throws IOException {
        var store = store();
        store.writeOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, PNG_BYTES, AvatarImageFormat.PNG);
        var replacement = new byte[]{(byte) 0x89, 'P', 'N', 'G', 9};

        store.writeOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, replacement, AvatarImageFormat.PNG);

        assertArrayEquals(replacement, Files.readAllBytes(accountDir().resolve("original.png")));
        try (var entries = Files.list(accountDir())) {
            assertThat(entries.map(p -> p.getFileName().toString()))
                    .noneMatch(name -> name.endsWith(".tmp"));
        }
    }

    @Test
    void findOriginal_returnsNullWhenAbsentThenFindsPersistedFormat() throws IOException {
        var store = store();
        assertNull(store.findOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID));

        store.writeOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, JPEG_BYTES, AvatarImageFormat.JPEG);

        assertEquals(accountDir().resolve("original.jpg"), store.findOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID));
    }

    @Test
    void findAndResolveOriginal_readLegacyMasterFile() throws IOException {
        var store = store();
        Files.createDirectories(accountDir());
        var legacy = Files.write(accountDir().resolve("master.png"), PNG_BYTES);

        assertEquals(legacy, store.findOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID));
        assertEquals(legacy, store.resolveOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, AvatarImageFormat.PNG));
    }

    @Test
    void resolveOriginal_onlyResolvesTheGivenFormat() throws IOException {
        var store = store();
        assertNull(store.resolveOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, AvatarImageFormat.PNG));

        store.writeOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, JPEG_BYTES, AvatarImageFormat.JPEG);

        assertNull(store.resolveOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, AvatarImageFormat.PNG));
        assertEquals(accountDir().resolve("original.jpg"),
                store.resolveOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, AvatarImageFormat.JPEG));
    }

    @Test
    void writeAvatar_thenFindAvatarBySize() throws IOException {
        var store = store();
        assertNull(store.findAvatar(AvatarOwner.ACCOUNT, ACCOUNT_ID, 64));

        store.writeAvatar(AvatarOwner.ACCOUNT, ACCOUNT_ID, 64, PNG_BYTES);

        var path = store.findAvatar(AvatarOwner.ACCOUNT, ACCOUNT_ID, 64);
        assertNotNull(path);
        assertEquals("avatar-64.png", path.getFileName().toString());
        assertArrayEquals(PNG_BYTES, Files.readAllBytes(path));
        assertNull(store.findAvatar(AvatarOwner.ACCOUNT, ACCOUNT_ID, 32));
    }

    @Test
    void delete_removesOwnerDirectoryWithFiles() throws IOException {
        var store = store();
        store.writeOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, PNG_BYTES, AvatarImageFormat.PNG);
        store.writeAvatar(AvatarOwner.ACCOUNT, ACCOUNT_ID, 64, PNG_BYTES);

        store.delete(AvatarOwner.ACCOUNT, ACCOUNT_ID);

        assertFalse(Files.exists(accountDir()));
        assertNull(store.findOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID));
    }

    @Test
    void delete_isNoOpWhenNothingStored() {
        assertDoesNotThrow(() -> store().delete(AvatarOwner.PROJECT, 42L));
    }

    @Test
    void ownersAreIsolatedByDirectory() throws IOException {
        var store = store();
        store.writeOriginal(AvatarOwner.ACCOUNT, ACCOUNT_ID, PNG_BYTES, AvatarImageFormat.PNG);

        assertNull(store.findOriginal(AvatarOwner.PROJECT, ACCOUNT_ID));
        assertThat(List.of(AvatarOwner.ACCOUNT.dir(), AvatarOwner.PROJECT.dir(),
                        AvatarOwner.PROJECT_SPACE.dir()))
                .containsExactly("account", "project", "project-space");
    }
}
