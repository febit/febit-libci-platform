/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.Txn;
import io.etcd.jetcd.kv.CompactResponse;
import io.etcd.jetcd.kv.DeleteResponse;
import io.etcd.jetcd.kv.GetResponse;
import io.etcd.jetcd.kv.PutResponse;
import io.etcd.jetcd.kv.TxnResponse;
import io.etcd.jetcd.op.Cmp;
import io.etcd.jetcd.op.Op;
import io.etcd.jetcd.options.CompactOption;
import io.etcd.jetcd.options.DeleteOption;
import io.etcd.jetcd.options.GetOption;
import io.etcd.jetcd.options.PutOption;
import io.etcd.jetcd.options.TxnOption;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * A timed-out future is not cancelled: a CAS may still land, which the revision check on the next
 * attempt detects, and puts overwrite the same key.
 */
@lombok.RequiredArgsConstructor(access = lombok.AccessLevel.PACKAGE)
class DeadlineKv implements KV {

    private final KV delegate;
    private final long readTimeoutMillis;
    private final long writeTimeoutMillis;

    @Override
    public CompletableFuture<GetResponse> get(ByteSequence key) {
        return delegate.get(key).orTimeout(readTimeoutMillis, TimeUnit.MILLISECONDS);
    }

    @Override
    public CompletableFuture<GetResponse> get(ByteSequence key, GetOption option) {
        return delegate.get(key, option).orTimeout(readTimeoutMillis, TimeUnit.MILLISECONDS);
    }

    @Override
    public CompletableFuture<PutResponse> put(ByteSequence key, ByteSequence value) {
        return delegate.put(key, value).orTimeout(writeTimeoutMillis, TimeUnit.MILLISECONDS);
    }

    @Override
    public CompletableFuture<PutResponse> put(ByteSequence key, ByteSequence value, PutOption option) {
        return delegate.put(key, value, option).orTimeout(writeTimeoutMillis, TimeUnit.MILLISECONDS);
    }

    @Override
    public CompletableFuture<DeleteResponse> delete(ByteSequence key) {
        return delegate.delete(key).orTimeout(writeTimeoutMillis, TimeUnit.MILLISECONDS);
    }

    @Override
    public CompletableFuture<DeleteResponse> delete(ByteSequence key, DeleteOption option) {
        return delegate.delete(key, option).orTimeout(writeTimeoutMillis, TimeUnit.MILLISECONDS);
    }

    /**
     * Compaction is an admin operation that legitimately outlives a per-request deadline.
     */
    @Override
    public CompletableFuture<CompactResponse> compact(long rev) {
        return delegate.compact(rev);
    }

    @Override
    public CompletableFuture<CompactResponse> compact(long rev, CompactOption option) {
        return delegate.compact(rev, option);
    }

    @Override
    public Txn txn() {
        return new DeadlineTxn(delegate.txn(), writeTimeoutMillis);
    }

    @Override
    public Txn txn(TxnOption option) {
        return new DeadlineTxn(delegate.txn(option), writeTimeoutMillis);
    }

    @Override
    public void close() {
        delegate.close();
    }

    private record DeadlineTxn(Txn delegate, long timeoutMillis) implements Txn {

        @Override
        public Txn If(Cmp... cmps) {
            delegate.If(cmps);
            return this;
        }

        @Override
        public Txn Then(Op... ops) {
            delegate.Then(ops);
            return this;
        }

        @Override
        public Txn Else(Op... ops) {
            delegate.Else(ops);
            return this;
        }

        @Override
        public CompletableFuture<TxnResponse> commit() {
            return delegate.commit().orTimeout(timeoutMillis, TimeUnit.MILLISECONDS);
        }
    }
}
