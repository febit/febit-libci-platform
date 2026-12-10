/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.febit.libci.platform.runner.coordinator.model.fetch.JobSignal;
import org.febit.libci.platform.runner.coordinator.model.fetch.RoutingKey;

import lombok.experimental.Accessors;

import java.util.Set;
import java.util.concurrent.locks.Condition;
import java.util.function.Predicate;

@Accessors(fluent = true)
@lombok.RequiredArgsConstructor(access = lombok.AccessLevel.PACKAGE)
public class WaitStub {

    final Condition condition;
    @lombok.Getter
    private final Set<RoutingKey> routingKeys;
    @lombok.Getter
    private final Predicate<JobSignal> quickMatch;
    boolean wakePending;
}
