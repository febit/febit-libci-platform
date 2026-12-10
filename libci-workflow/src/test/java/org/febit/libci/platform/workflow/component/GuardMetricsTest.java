/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuardMetricsTest {

    @Test
    void cleanupCountersIncrement() {
        var registry = new SimpleMeterRegistry();
        var metrics = new GuardMetrics(registry);

        metrics.cleanup().lockAcquired();
        metrics.cleanup().lockSkipped();
        metrics.cleanup().scanTotal(5);
        metrics.cleanup().success();
        metrics.cleanup().error();
        metrics.cleanup().deleteFail();

        assertEquals(1, registry.find("guard.cleanup.lock.acquired").counter().count());
        assertEquals(1, registry.find("guard.cleanup.lock.skipped").counter().count());
        assertEquals(5, registry.find("guard.cleanup.scan.total").counter().count());
        assertEquals(1, registry.find("guard.cleanup.success").counter().count());
        assertEquals(1, registry.find("guard.cleanup.error").counter().count());
        assertEquals(1, registry.find("guard.cleanup.delete.fail").counter().count());
    }

    @Test
    void reconcileAndHoldoutAndDelayCountersIncrement() {
        var registry = new SimpleMeterRegistry();
        var metrics = new GuardMetrics(registry);

        metrics.reconcile().fail();
        metrics.reconcile().skip();
        metrics.holdouts().fallback();
        metrics.holdouts().apiSyncOk();
        metrics.holdouts().apiSyncFail();
        metrics.holdouts().skip();
        metrics.holdouts().totalKeys(7);
        metrics.delay().armed();
        metrics.delay().fired();
        metrics.delay().noOp();

        assertEquals(1, registry.find("guard.reconcile.fail").counter().count());
        assertEquals(1, registry.find("guard.reconcile.skip").counter().count());
        assertEquals(1, registry.find("guard.holdouts.fallback").counter().count());
        assertEquals(1, registry.find("guard.holdouts.api.sync.ok").counter().count());
        assertEquals(1, registry.find("guard.holdouts.api.sync.fail").counter().count());
        assertEquals(1, registry.find("guard.holdouts.skip").counter().count());
        assertEquals(7, registry.find("guard.holdouts.total_keys").gauge().value());
        assertEquals(1, registry.find("guard.delay.armed").counter().count());
        assertEquals(1, registry.find("guard.delay.fired").counter().count());
        assertEquals(1, registry.find("guard.delay.noop").counter().count());
    }
}
