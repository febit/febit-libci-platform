/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;

import org.jspecify.annotations.Nullable;

public interface IGitlabV4Api extends IBasicApi {

    /**
     * Must match the GitLab Runner v4 prefix the runner binary appends.
     */
    String API_PREFIX = "/api/v4/";

    default <T extends @Nullable Object> IResponse<T> created(T data) {
        return IResponse.ok(201, data);
    }

    default <T extends @Nullable Object> IResponse<T> ok204() {
        return IResponse.ok(204, null);
    }
}
