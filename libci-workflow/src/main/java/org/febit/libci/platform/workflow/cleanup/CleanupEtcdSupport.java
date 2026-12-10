/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.Client;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.KeyValue;
import io.etcd.jetcd.kv.TxnResponse;
import io.etcd.jetcd.op.Cmp;
import io.etcd.jetcd.op.CmpTarget;
import io.etcd.jetcd.op.Op;
import io.etcd.jetcd.options.DeleteOption;
import io.etcd.jetcd.options.GetOption;
import io.etcd.jetcd.options.PutOption;
import org.febit.common.etcd.store.EtcdPagingScanner;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.store.EtcdFactory;
import org.febit.libci.platform.workflow.store.HoldoutStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.RuntimeStateUnreadableException;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static org.febit.common.etcd.store.codec.CodecUtils.bytes;
import static org.febit.common.etcd.store.codec.CodecUtils.utf8;
import static org.febit.libci.platform.workflow.contract.store.Keys.SEPARATOR;

import static java.lang.Thread.currentThread;

@Slf4j
@Component
public class CleanupEtcdSupport {

    // Both must stay strictly below etcd's --max-txn-ops (default 128): a TXN over the limit is rejected
    // outright. A CAS TXN adds one compare op, so batches leave headroom for it.
    private static final int SAFE_TXN_OPS = 64;
    private static final int BATCH_SIZE = SAFE_TXN_OPS / 2;

    private final Client client;
    private final KV kv;

    public CleanupEtcdSupport(Client client, EtcdFactory factory) {
        this.client = client;
        this.kv = factory.kv();
    }

    public Stream<PipelineStateRecord> pipelines(int pageSize) {
        var prefix = Keys.PathParts.RUNNING_PIPELINES;
        var it = EtcdPagingScanner.ofPrefix(client, prefix, pageSize);
        return it.stream()
                .map(CleanupEtcdSupport::decodeOrSkip)
                .filter(Objects::nonNull);
    }

    private static @Nullable PipelineStateRecord decodeOrSkip(KeyValue kv) {
        var record = PipelineStore.decodeOrNull(kv);
        if (record == null) {
            log.warn("[Cleanup] Skip undecodable pipeline runtime state key={}", utf8(kv.getKey()));
        }
        return record;
    }

    public boolean casBatchDelete(PipelineStub stub, long expectedModRevision) {
        var pipelineKey = PipelineStore.CODEC.key().encode(stub);

        var txn = kv.txn()
                .If(new Cmp(pipelineKey, Cmp.Op.EQUAL, CmpTarget.modRevision(expectedModRevision)))
                .Then(deleteOpsForPipeline(stub, pipelineKey))
                .Else(Op.get(pipelineKey, GetOption.DEFAULT));

        var result = commitCasTxn(txn.commit(), "CAS batch delete", stub, expectedModRevision);
        if (result.isEmpty()) {
            return false;
        }
        if (result.get().isSucceeded()) {
            log.debug("[Cleanup] CAS batch delete succeeded for pipeline={}", stub);
            return true;
        }
        log.debug("[Cleanup] CAS batch delete conflict for pipeline={}, expectedRev={}", stub, expectedModRevision);
        return false;
    }

    public boolean copyToHoldout(PipelineStub stub, long expectedModRevision) {
        var pipelineKey = PipelineStore.CODEC.key().encode(stub);

        var running = collectRunningKvs(stub);
        if (running == null) {
            log.warn("[Cleanup] copyToHoldout skipped: running data absent or unreadable pipeline={}", stub);
            return false;
        }
        if (!sameChildren(stub, running.children())) {
            log.warn("[Cleanup] copyToHoldout deferred: running children changed pipeline={}", stub);
            return false;
        }

        var puts = holdoutPuts(running.children());
        var deletes = exactDeleteOps(running.children());
        var finalOps = finalizePipelineOps(pipelineKey, running.pipeline());
        var totalOps = puts.size() + deletes.size() + finalOps.size();

        if (totalOps <= SAFE_TXN_OPS) {
            var ops = new ArrayList<Op>(totalOps);
            ops.addAll(puts);
            ops.addAll(deletes);
            ops.addAll(finalOps);
            return commitFinalizeTxn(stub, pipelineKey, expectedModRevision, ops);
        }

        for (var batch : partition(puts, BATCH_SIZE)) {
            if (!commitCopyBatch(stub, batch)) {
                return false;
            }
        }
        for (var batch : partition(deletes, BATCH_SIZE)) {
            if (!commitCasOps(stub, pipelineKey, expectedModRevision, "copyToHoldout delete", batch)) {
                return false;
            }
        }
        if (!sameChildren(stub, List.of())) {
            log.warn("[Cleanup] copyToHoldout deferred: new children appeared, pipeline key kept pipeline={}", stub);
            return false;
        }
        return commitFinalizeTxn(stub, pipelineKey, expectedModRevision, finalOps);
    }

    public OptionalLong revisionOf(PipelineStub stub) {
        var key = PipelineStore.CODEC.key().encode(stub);
        try {
            var resp = kv.get(key, GetOption.DEFAULT).get();
            if (resp.getCount() == 0) {
                return OptionalLong.empty();
            }
            return OptionalLong.of(resp.getKvs().getFirst().getModRevision());
        } catch (InterruptedException e) {
            currentThread().interrupt();
            throw new RuntimeStateUnreadableException("Interrupted while reading pipelines revision: " + stub, e);
        } catch (Exception e) {
            throw new RuntimeStateUnreadableException("Failed to read pipelines revision: " + stub, e);
        }
    }

    private Op[] deleteOpsForPipeline(PipelineStub stub, ByteSequence pipelineKey) {
        var deleteOpt = DeleteOption.builder().isPrefix(true).build();
        var prefixes = prefixesOf(stub);
        var ops = new ArrayList<Op>(prefixes.size() + 1);
        for (var prefix : prefixes) {
            ops.add(Op.delete(bytes(prefix), deleteOpt));
        }
        ops.add(Op.delete(pipelineKey, DeleteOption.DEFAULT));
        return ops.toArray(Op[]::new);
    }

    private static List<String> prefixesOf(PipelineStub stub) {
        return List.of(
                Keys.Schemas.PIPELINE.format(stub) + SEPARATOR,
                Keys.Schemas.JOBS_IN_PIPELINE.format(stub),
                Keys.Schemas.STAGES_IN_PIPELINE.format(stub),
                Keys.Schemas.RELATIONS_IN_PIPELINE.format(stub)
        );
    }

    @Nullable
    List<KeyValue> readChildren(PipelineStub stub) {
        var kvClient = kv;
        var children = new ArrayList<KeyValue>();
        for (var prefix : prefixesOf(stub)) {
            try {
                var opt = GetOption.builder().isPrefix(true).build();
                children.addAll(kvClient.get(bytes(prefix), opt).get().getKvs());
            } catch (InterruptedException e) {
                currentThread().interrupt();
                log.error("[Cleanup] Read prefix KVs interrupted prefix={}", prefix, e);
                return null;
            } catch (Exception e) {
                log.error("[Cleanup] Failed to read prefix KVs prefix={}", prefix, e);
                return null;
            }
        }
        return children;
    }

    boolean sameChildren(PipelineStub stub, List<KeyValue> expected) {
        var current = readChildren(stub);
        return current != null && revisionsOf(current).equals(revisionsOf(expected));
    }

    private static Map<String, Long> revisionsOf(List<KeyValue> kvs) {
        return Maps.mapping(kvs, kv -> utf8(kv.getKey()), KeyValue::getModRevision);
    }

    private @Nullable RunningKvs collectRunningKvs(PipelineStub stub) {
        var pipelineKey = PipelineStore.CODEC.key().encode(stub);

        KeyValue pipelineKv = null;
        try {
            var resp = kv.get(pipelineKey, GetOption.DEFAULT).get();
            if (resp.getCount() > 0) {
                pipelineKv = resp.getKvs().getFirst();
            }
        } catch (InterruptedException e) {
            currentThread().interrupt();
            log.error("[Cleanup] Read pipelines key interrupted key={}", pipelineKey, e);
        } catch (Exception e) {
            log.error("[Cleanup] Failed to read pipelines key key={}", pipelineKey, e);
        }
        if (pipelineKv == null) {
            return null;
        }

        var children = readChildren(stub);
        if (children == null) {
            return null;
        }
        return new RunningKvs(pipelineKv, children);
    }

    private static ByteSequence holdoutKey(KeyValue kv) {
        return bytes(HoldoutStore.toHoldoutKey(kv.getKey().toString(StandardCharsets.UTF_8)));
    }

    private static List<Op> holdoutPuts(List<KeyValue> children) {
        var ops = new ArrayList<Op>(children.size());
        for (var kv : children) {
            ops.add(Op.put(holdoutKey(kv), kv.getValue(), PutOption.DEFAULT));
        }
        return ops;
    }

    private static List<Op> exactDeleteOps(List<KeyValue> children) {
        var ops = new ArrayList<Op>(children.size());
        for (var kv : children) {
            ops.add(Op.delete(kv.getKey(), DeleteOption.DEFAULT));
        }
        return ops;
    }

    private static List<Op> finalizePipelineOps(ByteSequence pipelineKey, KeyValue pipelineKv) {
        return List.of(
                Op.put(holdoutKey(pipelineKv), pipelineKv.getValue(), PutOption.DEFAULT),
                Op.delete(pipelineKey, DeleteOption.DEFAULT)
        );
    }

    private boolean commitCasOps(
            PipelineStub stub,
            ByteSequence pipelineKey,
            long rev,
            String name,
            List<Op> ops
    ) {
        var txn = kv.txn()
                .If(new Cmp(pipelineKey, Cmp.Op.EQUAL, CmpTarget.modRevision(rev)))
                .Then(ops.toArray(Op[]::new))
                .Else(Op.get(pipelineKey, GetOption.DEFAULT));

        var result = commitCasTxn(txn.commit(), name, stub, rev);
        if (result.isEmpty()) {
            return false;
        }
        if (result.get().isSucceeded()) {
            return true;
        }
        log.debug("[Cleanup] {} conflict for pipeline={}, expectedRev={}", name, stub, rev);
        return false;
    }

    private boolean commitFinalizeTxn(
            PipelineStub stub,
            ByteSequence pipelineKey,
            long rev,
            List<Op> ops
    ) {
        if (!commitCasOps(stub, pipelineKey, rev, "copyToHoldout finalize", ops)) {
            return false;
        }
        log.info("[Cleanup] copyToHoldout succeeded pipeline={}", stub);
        return true;
    }

    private boolean commitCopyBatch(PipelineStub stub, List<Op> batch) {
        try {
            kv.txn().Then(batch.toArray(Op[]::new)).commit().get();
            return true;
        } catch (InterruptedException e) {
            currentThread().interrupt();
            log.error("[Cleanup] copyToHoldout copy batch interrupted pipeline={}", stub, e);
        } catch (Exception e) {
            log.error("[Cleanup] copyToHoldout copy batch failed pipeline={}", stub, e);
        }
        return false;
    }

    static <T> List<List<T>> partition(List<T> items, int batchSize) {
        var batches = new ArrayList<List<T>>(items.size() / batchSize + 1);
        for (int i = 0; i < items.size(); i += batchSize) {
            batches.add(List.copyOf(items.subList(i, Math.min(i + batchSize, items.size()))));
        }
        return batches;
    }

    private record RunningKvs(KeyValue pipeline, List<KeyValue> children) {
    }

    private Optional<TxnResponse> commitCasTxn(
            CompletableFuture<TxnResponse> future,
            String name,
            PipelineStub stub,
            long rev
    ) {
        try {
            return Optional.of(future.get());
        } catch (InterruptedException e) {
            currentThread().interrupt();
            log.error("[Cleanup] {} TXN interrupted for pipeline={}", name, stub, e);
        } catch (Exception e) {
            log.error("[Cleanup] {} TXN failed for pipeline={}, expectedRev={}", name, stub, rev, e);
        }
        return Optional.empty();
    }
}
