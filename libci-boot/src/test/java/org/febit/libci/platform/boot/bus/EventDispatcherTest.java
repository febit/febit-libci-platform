/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.bus;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import org.febit.libci.platform.common.bus.AppEvent;
import org.febit.libci.platform.common.bus.EventBus;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventDispatcherTest {

    @Mock
    private EventBus bus;

    @Mock
    private PlatformTransactionManager txManager;

    @InjectMocks
    private EventDispatcher dispatcher;

    @AfterEach
    void clearTransactionState() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    @Test
    void dispatch_publishesImmediatelyWithoutTransaction() {
        var event = new SampleEvent("one");

        dispatcher.dispatch(event);

        verify(bus).publish(event);
    }

    @Test
    void dispatch_defersPublicationUntilCommit() {
        startTransaction();

        var event = new SampleEvent("one");
        dispatcher.dispatch(event);

        verify(bus, never()).publish(any());

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(TransactionSynchronization::afterCommit);

        verify(bus).publish(event);
    }

    @Test
    void dispatch_registersNoSynchronizationOutsideTransaction() {
        var event = new SampleEvent("one");

        dispatcher.dispatch(event);

        assertFalse(TransactionSynchronizationManager.isSynchronizationActive());
    }

    @Test
    void dispatchAfterCommit_runsFactoryInsideTransactionAndPublishes() {
        when(txManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));

        var event = new SampleEvent("one");
        dispatcher.dispatchAfterCommit(() -> event);

        verify(bus).publish(event);
        verify(txManager).commit(any());
    }

    private static void startTransaction() {
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
    }

    record SampleEvent(String name) implements AppEvent {
    }
}
