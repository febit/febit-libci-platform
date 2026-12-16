/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component.etcd;

import io.etcd.jetcd.Lease;
import org.febit.common.caffeine.CaffeineThrottle;
import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.common.etcd.store.ExceptionUtils;

import org.febit.libci.platform.workflow.contract.state.HeartbeatShared;

import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Slf4j
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor(
        staticName = "of"
)
public class HeartbeatLease<K> {

    @lombok.NonNull
    private final Lease lease;
    @lombok.NonNull
    private final CaffeineThrottle<K> throttle;
    @lombok.Getter
    @lombok.NonNull
    private final EtcdAccessor<K, HeartbeatShared> accessor;
    @lombok.Getter
    private final long leaseTtlSeconds;
    @lombok.NonNull
    private final Duration operationTimeout;

    public boolean isAlive(K stub) {
        return accessor.get(stub).isPresent();
    }

    public void touch(K stub) {
        throttle.execute(stub, () -> doTouch(stub));
    }

    public void stop(K stub) {
        throttle.reset(stub);
        var shared = accessor.get(stub);
        if (shared.isEmpty()) {
            log.debug("[Etcd] Heartbeat state already cleaned stub={}", stub);
            return;
        }
        var leaseId = shared.get().value().leaseId();
        try {
            lease.revoke(leaseId).get(operationTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[Etcd] Interrupted while revoking lease leaseId={}", leaseId, e);
        } catch (Exception e) {
            log.error("[Etcd] Failed to revoke lease leaseId={}", leaseId, e);
        }
        accessor.delete(stub);
        log.debug("[Etcd] Heartbeat canceled stub={}", stub);
    }

    public void tryStop(K stub) {
        try {
            stop(stub);
        } catch (Exception e) {
            log.warn("[Etcd] Failed to stop heartbeat stub={}", stub, e);
        }
    }

    private void doTouch(K stub) {
        var shared = accessor.get(stub);
        if (shared.isEmpty()) {
            doCreate(stub);
            return;
        }
        var leaseId = shared.get().value().leaseId();
        try {
            lease.keepAliveOnce(leaseId).get(operationTimeout.toMillis(), TimeUnit.MILLISECONDS);
            log.trace("[Etcd] Heartbeat keepalive stub={}", stub);
        } catch (Exception e) {
            log.warn("[Etcd] Heartbeat keepalive failed stub={}", stub, e);
        }
    }

    private void doCreate(K stub) {
        long leaseId;
        try {
            var resp = lease.grant(leaseTtlSeconds).get(operationTimeout.toMillis(), TimeUnit.MILLISECONDS);
            leaseId = resp.getID();
        } catch (Exception e) {
            throw ExceptionUtils.unwrap(e, "Failed to grant lease");
        }
        boolean succeeded = false;
        try {
            var result = accessor.putIfAbsentWithLease(stub, new HeartbeatShared(leaseId), leaseId);
            if (result.isPresent()) {
                succeeded = true;
                log.debug("[Etcd] Heartbeat created stub={} leaseId={}", stub, leaseId);
                return;
            }
            log.debug("[Etcd] Heartbeat create conflict (another instance won) stub={}", stub);
        } finally {
            if (!succeeded) {
                try {
                    lease.revoke(leaseId).get(operationTimeout.toMillis(), TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.warn("[Etcd] Interrupted while revoking lease leaseId={}", leaseId, e);
                } catch (Exception e) {
                    log.warn("[Etcd] Failed to revoke lease leaseId={}", leaseId, e);
                }
            }
        }
    }

}
