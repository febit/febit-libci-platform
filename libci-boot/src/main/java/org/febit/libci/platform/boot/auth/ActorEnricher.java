/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.febit.libci.platform.common.domain.operation.Actor;

import org.jspecify.annotations.Nullable;

public interface ActorEnricher {

    @Nullable Actor enrich(@Nullable Actor actor);
}
