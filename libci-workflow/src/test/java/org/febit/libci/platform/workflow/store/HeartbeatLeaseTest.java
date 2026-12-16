/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.Lease;
import io.etcd.jetcd.lease.LeaseGrantResponse;
import org.febit.common.caffeine.CaffeineThrottle;
import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.common.etcd.store.KVRecord;
import org.febit.lang.func.ThrowingRunnable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.component.etcd.HeartbeatLease;
import org.febit.libci.platform.workflow.contract.state.HeartbeatShared;

import java.time.Duration;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HeartbeatLeaseTest {

    private static final JobStub STUB = new JobStub(7L, 2, 3);
    private static final long LEASE_ID = 11L;
    private static final long TTL_SECONDS = 30L;

    @Mock
    private Lease lease;
    @Mock
    private CaffeineThrottle<JobStub> throttle;
    @Mock
    private EtcdAccessor<JobStub, HeartbeatShared> accessor;

    @AfterEach
    void clearInterruptFlag() {
        Thread.interrupted();
    }

    private HeartbeatLease<JobStub> heartbeat() {
        return HeartbeatLease.of(lease, throttle, accessor, TTL_SECONDS, Duration.ofSeconds(5));
    }

    private static KVRecord<JobStub, HeartbeatShared> record(long leaseId) {
        return KVRecord.ofGeneric(STUB, new HeartbeatShared(leaseId), 1L);
    }

    private void runThrottledAction() {
        doAnswer(invocation -> {
            ((ThrowingRunnable) invocation.getArgument(1)).run();
            return true;
        }).when(throttle).execute(eq(STUB), any());
    }

    @Test
    void isAlive_followsPresenceOfHeartbeatState() {
        when(accessor.get(STUB))
                .thenReturn(Optional.of(record(LEASE_ID)))
                .thenReturn(Optional.empty());

        var heartbeat = heartbeat();

        assertTrue(heartbeat.isAlive(STUB));
        assertFalse(heartbeat.isAlive(STUB));
    }

    @Test
    void touch_createsLeaseWhenStateMissing() {
        runThrottledAction();
        when(accessor.get(STUB)).thenReturn(Optional.empty());
        var granted = mock(LeaseGrantResponse.class);
        when(granted.getID()).thenReturn(LEASE_ID);
        when(lease.grant(TTL_SECONDS)).thenReturn(CompletableFuture.completedFuture(granted));
        when(accessor.putIfAbsentWithLease(eq(STUB), any(HeartbeatShared.class), eq(LEASE_ID)))
                .thenReturn(OptionalLong.of(1L));

        heartbeat().touch(STUB);

        verify(lease).grant(TTL_SECONDS);
        verify(lease, never()).revoke(anyLong());
    }

    @Test
    void touch_revokesGrantedLeaseWhenAnotherInstanceWon() {
        runThrottledAction();
        when(accessor.get(STUB)).thenReturn(Optional.empty());
        var granted = mock(LeaseGrantResponse.class);
        when(granted.getID()).thenReturn(LEASE_ID);
        when(lease.grant(TTL_SECONDS)).thenReturn(CompletableFuture.completedFuture(granted));
        when(accessor.putIfAbsentWithLease(eq(STUB), any(HeartbeatShared.class), eq(LEASE_ID)))
                .thenReturn(OptionalLong.empty());
        when(lease.revoke(LEASE_ID)).thenReturn(CompletableFuture.completedFuture(null));

        heartbeat().touch(STUB);

        verify(lease).revoke(LEASE_ID);
    }

    @Test
    void touch_keepsExistingLeaseAlive() {
        runThrottledAction();
        when(accessor.get(STUB)).thenReturn(Optional.of(record(LEASE_ID)));
        when(lease.keepAliveOnce(LEASE_ID)).thenReturn(CompletableFuture.completedFuture(null));

        heartbeat().touch(STUB);

        verify(lease).keepAliveOnce(LEASE_ID);
        verify(lease, never()).grant(anyLong());
    }

    @Test
    void touch_swallowsKeepAliveFailure() {
        runThrottledAction();
        when(accessor.get(STUB)).thenReturn(Optional.of(record(LEASE_ID)));
        when(lease.keepAliveOnce(LEASE_ID))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("gone")));

        assertDoesNotThrow(() -> heartbeat().touch(STUB));
    }

    @Test
    void stop_skipsRevokeWhenStateAlreadyGone() {
        when(accessor.get(STUB)).thenReturn(Optional.empty());

        heartbeat().stop(STUB);

        verify(lease, never()).revoke(anyLong());
        verify(accessor, never()).delete(any());
        verify(throttle).reset(STUB);
    }

    @Test
    void stop_revokesLeaseAndDeletesState() {
        when(accessor.get(STUB)).thenReturn(Optional.of(record(LEASE_ID)));
        when(lease.revoke(LEASE_ID)).thenReturn(CompletableFuture.completedFuture(null));

        heartbeat().stop(STUB);

        verify(lease).revoke(LEASE_ID);
        verify(accessor).delete(STUB);
    }

    @Test
    void stop_deletesStateEvenWhenRevokeFails() {
        when(accessor.get(STUB)).thenReturn(Optional.of(record(LEASE_ID)));
        when(lease.revoke(LEASE_ID))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("etcd down")));

        heartbeat().stop(STUB);

        verify(accessor).delete(STUB);
    }

    @Test
    void stop_restoresInterruptFlagWhenInterrupted() {
        when(accessor.get(STUB)).thenReturn(Optional.of(record(LEASE_ID)));
        when(lease.revoke(LEASE_ID)).thenAnswer(invocation -> {
            Thread.currentThread().interrupt();
            throw new InterruptedException("interrupted");
        });

        heartbeat().stop(STUB);

        assertTrue(Thread.interrupted());
        verify(accessor).delete(STUB);
    }

    @Test
    void tryStop_swallowsFailure() {
        when(accessor.get(STUB)).thenThrow(new IllegalStateException("etcd down"));

        assertDoesNotThrow(() -> heartbeat().tryStop(STUB));
    }
}
