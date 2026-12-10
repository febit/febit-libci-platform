/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.bus;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public interface EventBus {

    CompletableFuture<Void> publish(AppEvent event);

    Map<String, List<String>> subscribers();
}
