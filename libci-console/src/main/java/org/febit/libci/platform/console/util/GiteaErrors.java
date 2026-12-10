/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.util;

import org.febit.boot.util.IErrors;
import org.febit.lang.protocol.IResponse;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum GiteaErrors implements IErrors {

    GITEA_REQUEST_FAILED(500, Logger.WARN),
    GITEA_TOKEN_INVALID(400, Logger.INFO),
    GITEA_FORBIDDEN(403, Logger.INFO),
    GITEA_NOT_FOUND(404, Logger.INFO),
    GITEA_DELEGATE_FAILED(400, Logger.INFO),
    ;

    public static final String CODE_PREFIX = "GITEA_";

    private final int status;
    private final Logger logger;

    public static GiteaErrors ofDelegate(int status) {
        return switch (status) {
            case 401 -> GITEA_TOKEN_INVALID;
            case 403 -> GITEA_FORBIDDEN;
            case 404 -> GITEA_NOT_FOUND;
            default -> GITEA_DELEGATE_FAILED;
        };
    }

    public void failedFrom(IResponse<?> response, String action) {
        if (!response.isFailed()) {
            return;
        }
        this.getLogger().log(this, "Gitea upstream failed: action=%s, status=%d, code=%s, message=%s".formatted(
                action, response.getStatus(), response.getCode(), response.getMessage()
        ));
        throw this.exception("Gitea request failed: {0} (HTTP {1})", action, response.getStatus());
    }
}
