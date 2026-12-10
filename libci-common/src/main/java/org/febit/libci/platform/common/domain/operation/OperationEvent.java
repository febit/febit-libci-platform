/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.febit.libci.platform.common.bus.AppEvent;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public interface OperationEvent extends AppEvent {

    @NonNull
    OperationType eventType();

    /**
     * Who did it; {@code null} until the publisher side fills it from the caller.
     */
    @Nullable
    Actor actor();

    @NonNull
    ObjectType objectType();

    @Nullable
    String objectId();

    @Nullable
    String objectLabel();

    @NonNull
    OperationData data();
}
