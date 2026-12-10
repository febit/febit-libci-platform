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
public enum GitLabErrors implements IErrors {

    GITLAB_REQUEST_FAILED(500, Logger.WARN),
    GITLAB_TOKEN_INVALID(400, Logger.INFO),
    GITLAB_FORBIDDEN(403, Logger.INFO),
    GITLAB_NOT_FOUND(404, Logger.INFO),
    GITLAB_DELEGATE_FAILED(400, Logger.INFO),
    ;

    public static final String CODE_PREFIX = "GITLAB_";

    private final int status;
    private final Logger logger;

    public static GitLabErrors ofDelegate(int status) {
        return switch (status) {
            case 401 -> GITLAB_TOKEN_INVALID;
            case 403 -> GITLAB_FORBIDDEN;
            case 404 -> GITLAB_NOT_FOUND;
            default -> GITLAB_DELEGATE_FAILED;
        };
    }

    public void failedFrom(IResponse<?> response, String action) {
        if (!response.isFailed()) {
            return;
        }
        this.getLogger().log(this, "GitLab upstream failed: action=%s, status=%d, code=%s, message=%s".formatted(
                action, response.getStatus(), response.getCode(), response.getMessage()
        ));
        throw this.exception("GitLab request failed: {0} (HTTP {1})", action, response.getStatus());
    }
}
