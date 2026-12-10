/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository;

import org.apache.commons.codec.digest.DigestUtils;
import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.runner.RunnerInfo;
import org.febit.libci.platform.jmodel.po.RunnerPO;
import org.febit.libci.platform.runner.coordinator.repository.dao.RunnerDao;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@RealPostgresTest
class RunnerRepoTest {

    private static RunnerPO seed(RunnerDao dao) {
        return SeedData.insertOne(dao, """
                {"scope": "SYSTEM", "name": "r1"}
                """);
    }

    private static RunnerRepo repoOf(RunnerDao dao) {
        return new RunnerRepo(Auths.SYSTEM, dao);
    }

    private static RunnerInfo info(String name) {
        return info(name, "1.2.3");
    }

    private static RunnerInfo info(String name, String version) {
        return RunnerInfo.builder()
                .name(name)
                .version(version)
                .build();
    }

    private static String fingerprintOf(RunnerInfo info) {
        return DigestUtils.sha256Hex(JacksonUtils.jsonify(info).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void patchWithoutInfoLeavesTheRowUntouched(RunnerDao dao) {
        var po = seed(dao);
        var before = dao.findById(po.getId());

        repoOf(dao).patch(po.getId(), null);

        var stored = dao.findById(po.getId());
        assertEquals(before.getUpdatedAt(), stored.getUpdatedAt());
        assertNull(stored.getInfo());
        assertNull(stored.getInfoFingerprint());
    }

    @Test
    void patchPersistsTheInfoSnapshotWithItsFingerprint(RunnerDao dao) {
        var po = seed(dao);

        repoOf(dao).patch(po.getId(), info("runner-1"));

        var expected = fingerprintOf(info("runner-1"));
        var stored = dao.findById(po.getId());
        assertEquals(expected, stored.getInfoFingerprint());
        assertEquals("runner-1", stored.getInfo().name());
        assertEquals(Auths.SYSTEM.identifier(), stored.getUpdatedBy());
        assertEquals("r1", stored.getName());
    }

    @Test
    void patchIsNoopWhenTheSnapshotFingerprintIsUnchanged(RunnerDao dao) {
        var po = seed(dao);
        var repo = repoOf(dao);
        repo.patch(po.getId(), info("runner-1"));
        var afterFirst = dao.findById(po.getId());

        repo.patch(po.getId(), info("runner-1"));

        assertEquals(afterFirst.getUpdatedAt(), dao.findById(po.getId()).getUpdatedAt());
    }

    @Test
    void patchDiffersWhenOnlyOneInfoFieldChanges(RunnerDao dao) {
        var po = seed(dao);
        var repo = repoOf(dao);
        repo.patch(po.getId(), info("runner-1"));

        repo.patch(po.getId(), info("runner-1", "9.9.9"));

        var stored = dao.findById(po.getId());
        assertEquals("9.9.9", stored.getInfo().version());
        assertEquals(fingerprintOf(info("runner-1", "9.9.9")), stored.getInfoFingerprint());
    }

    @Test
    void patchRequiresAnExistingRunner(RunnerDao dao) {
        assertThatThrownBy(() -> repoOf(dao).patch(999L, info("runner-1")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Runner not found: 999");
    }

    @Test
    void bindSystemIdWritesWhileUnbound(RunnerDao dao) {
        var po = seed(dao);

        assertTrue(repoOf(dao).bindSystemId(po.getId(), "sys-1"));

        assertEquals("sys-1", dao.findById(po.getId()).getSystemId());
    }

    @Test
    void bindSystemIdWritesOnlyOnce(RunnerDao dao) {
        var po = seed(dao);
        var repo = repoOf(dao);

        assertTrue(repo.bindSystemId(po.getId(), "sys-1"));
        assertFalse(repo.bindSystemId(po.getId(), "sys-1"));
        assertFalse(repo.bindSystemId(po.getId(), "sys-2"));

        assertEquals("sys-1", dao.findById(po.getId()).getSystemId());
    }

    @Test
    void countsDelegateToTheDao(RunnerDao dao) {
        seed(dao);
        seed(dao);
        var repo = repoOf(dao);

        assertEquals(2, repo.countAll());
        assertEquals(2, repo.countByEnabled(true));
        assertEquals(0, repo.countByEnabled(false));
    }
}
