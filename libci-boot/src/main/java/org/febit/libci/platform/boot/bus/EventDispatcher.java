/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.bus;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.febit.libci.platform.common.bus.AppEvent;
import org.febit.libci.platform.common.bus.EventBus;

import java.util.function.Supplier;

/**
 * In an active transaction publishing waits for commit; on rollback nothing is dispatched.
 */
@Component
@lombok.RequiredArgsConstructor
public class EventDispatcher {

    private final EventBus bus;
    private final PlatformTransactionManager txManager;

    public void dispatch(AppEvent event) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    bus.publish(event);
                }
            });
            return;
        }
        bus.publish(event);
    }

    public <E extends AppEvent> void dispatchAfterCommit(Supplier<E> eventFactory) {
        new TransactionTemplate(txManager).executeWithoutResult(status -> dispatch(eventFactory.get()));
    }
}
