/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.common.exception.EtcdException;
import io.grpc.Status;

import java.util.concurrent.TimeoutException;

/**
 * Runtime state could not be read, so its absence is unproven; callers must not treat it as missing.
 */
public class RuntimeStateUnreadableException extends RuntimeException {

    public RuntimeStateUnreadableException(String message, Throwable cause) {
        super(message, cause);
    }

    public static boolean isUnreadable(Throwable e) {
        for (var t = e; t != null; t = t.getCause()) {
            if (t instanceof EtcdException || t instanceof TimeoutException) {
                return true;
            }
        }
        var code = Status.fromThrowable(e).getCode();
        return code == Status.Code.UNAVAILABLE || code == Status.Code.DEADLINE_EXCEEDED;
    }
}
