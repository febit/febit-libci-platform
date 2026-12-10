/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.handlers;

import org.febit.common.jsonrpc2.RpcErrors;
import org.febit.common.jsonrpc2.internal.protocol.Notification;
import org.febit.common.jsonrpc2.protocol.IRpcMessage;

import lombok.experimental.Accessors;

@lombok.Getter
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public enum RealtimeRpcErrors implements RpcErrors {
    // Must stay distinct from the login error.UNAUTHORIZED, or realtime failures surface as a wrong password.
    REALTIME_UNAUTHORIZED(401, "Unauthorized", "Unauthorized"),
    INVALID_MESSAGE_FMT(400, "Invalid message format", "Invalid message format"),
    ;

    static final String METHOD_ERROR_NOTIFY = "/v1/notification/errors";

    private final int code;
    private final String message;
    private final String description;

    public IRpcMessage toNotification(String message) {
        var error = toError(message);
        return new Notification(METHOD_ERROR_NOTIFY, error);
    }

    public IRpcMessage toNotification() {
        var error = toError();
        return new Notification(METHOD_ERROR_NOTIFY, error);
    }
}
