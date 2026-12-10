/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

public class LimitedInputStream extends FilterInputStream {

    private final long limit;

    private long count;

    private boolean exceeded;

    public LimitedInputStream(InputStream in, long limit) {
        super(in);
        this.limit = limit;
    }

    private void account(long read) throws PayloadTooLargeException {
        count += read;
        if (count > limit) {
            exceeded = true;
            throw new PayloadTooLargeException(limit);
        }
    }

    public boolean exceeded() {
        return exceeded;
    }

    @Override
    public int read() throws IOException {
        var b = super.read();
        if (b >= 0) {
            account(1);
        }
        return b;
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        var n = super.read(b, off, len);
        if (n > 0) {
            account(n);
        }
        return n;
    }

    @Override
    public long skip(long n) throws IOException {
        var skipped = super.skip(n);
        if (skipped > 0) {
            account(skipped);
        }
        return skipped;
    }

    public static class PayloadTooLargeException extends IOException {

        PayloadTooLargeException(long limit) {
            super("Payload exceeds " + limit + " bytes");
        }
    }
}
