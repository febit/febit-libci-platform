/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.runner.RunnerFeatures;
import org.febit.libci.platform.common.domain.runner.RunnerInfo;
import org.febit.libci.platform.jmodel.po.RunnerPO;
import org.febit.libci.platform.jmodel.table.TRunner;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@RealPostgresTest
class RunnerDaoTest {

    private static RunnerInfo info(String name) {
        return RunnerInfo.builder()
                .name(name)
                .version("1.2.3")
                .platform("linux")
                .architecture("amd64")
                .executor("shell")
                .features(RunnerFeatures.builder().variables(true).build())
                .labels(Map.of("os", "linux"))
                .build();
    }

    private static RunnerPO seed(RunnerDao dao, String json) {
        return SeedData.insertOne(dao, json);
    }

    @Test
    void patchWritesInfoFingerprintAndAuditButNotTheNameColumn(RunnerDao dao) {
        var po = seed(dao, """
                {"scope": "SYSTEM", "name": "before"}
                """);

        assertTrue(dao.patch(po.getId(), info("after"), "fp-1", Auths.SYSTEM));

        var after = dao.findById(po.getId());
        assertEquals("before", after.getName());
        assertEquals("fp-1", after.getInfoFingerprint());
        assertEquals("after", after.getInfo().name());
        assertEquals("1.2.3", after.getInfo().version());
        assertEquals("linux", after.getInfo().platform());
        assertEquals("amd64", after.getInfo().architecture());
        assertEquals("shell", after.getInfo().executor());
        assertTrue(after.getInfo().features().variables());
        assertEquals(Map.of("os", "linux"), after.getInfo().labels());
        assertEquals(Auths.SYSTEM.identifier(), after.getUpdatedBy());
        assertNotNull(after.getUpdatedAt());
    }

    @Test
    void patchReportsNothingWrittenOnSoftDeletedOrUnknownRunner(RunnerDao dao) {
        var deleted = seed(dao, """
                {"scope": "SYSTEM", "name": "gone", "deregisteredAt": "2026-01-01T00:00:00Z"}
                """);

        assertFalse(dao.patch(deleted.getId(), info("after"), "fp-1", Auths.SYSTEM));
        assertFalse(dao.patch(999L, info("after"), "fp-1", Auths.SYSTEM));

        var rows = dao.listBy(TRunner.RUNNER.ID.eq(deleted.getId()));
        assertEquals(1, rows.size());
        assertEquals("gone", rows.getFirst().getName());
        assertNull(rows.getFirst().getInfoFingerprint());
    }

    @Test
    void bindSystemIdWritesOnceAndOnlyWhileUnbound(RunnerDao dao) {
        var po = seed(dao, """
                {"scope": "SYSTEM", "name": "r1"}
                """);

        assertTrue(dao.bindSystemId(po.getId(), "sys-1", Auths.SYSTEM));
        assertEquals("sys-1", dao.findById(po.getId()).getSystemId());
        assertEquals(Auths.SYSTEM.identifier(), dao.findById(po.getId()).getUpdatedBy());

        assertFalse(dao.bindSystemId(po.getId(), "sys-2", Auths.SYSTEM));
        assertEquals("sys-1", dao.findById(po.getId()).getSystemId());
    }

    @Test
    void bindSystemIdTreatsABlankStoredIdAsAlreadyBound(RunnerDao dao) {
        var po = seed(dao, """
                {"scope": "SYSTEM", "name": "r1", "systemId": ""}
                """);

        // Blank is a legacy way of writing "unbound"; only NULL may be claimed now.
        assertFalse(dao.bindSystemId(po.getId(), "sys-1", Auths.SYSTEM));
        assertEquals("", dao.findById(po.getId()).getSystemId());
    }

    @Test
    void countAllCountsLiveRunnersOnly(RunnerDao dao) {
        seed(dao, """
                {"scope": "SYSTEM", "name": "a"}
                """);
        seed(dao, """
                {"scope": "SYSTEM", "name": "b"}
                """);
        seed(dao, """
                {"scope": "SYSTEM", "name": "gone", "deregisteredAt": "2026-01-01T00:00:00Z"}
                """);

        assertEquals(2, dao.countAll());
    }

    @Test
    void countByEnabledBucketsLiveRunnersByTheEnabledFlag(RunnerDao dao) {
        seed(dao, """
                {"scope": "SYSTEM", "name": "enabled"}
                """);
        seed(dao, """
                {"scope": "SYSTEM", "name": "disabled", "enabled": false}
                """);
        seed(dao, """
                {"scope": "SYSTEM", "name": "gone", "enabled": true, "deregisteredAt": "2026-01-01T00:00:00Z"}
                """);

        assertEquals(1, dao.countByEnabled(true));
        assertEquals(1, dao.countByEnabled(false));
    }
}
