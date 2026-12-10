/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.Client;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.KeyValue;
import io.etcd.jetcd.options.DeleteOption;
import io.etcd.jetcd.options.GetOption;
import org.febit.boot.util.Errors;
import org.febit.common.etcd.store.EtcdPagingScanner;
import org.febit.common.etcd.store.KVRecord;
import org.febit.common.etcd.store.codec.GenericKVCodec;
import org.febit.common.etcd.store.codec.KVCodec;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.model.PipelinePage;
import org.febit.libci.platform.workflow.contract.model.PipelineStateVO;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.febit.common.etcd.store.codec.CodecUtils.bytes;
import static org.febit.libci.platform.workflow.contract.store.Keys.SEPARATOR;

import static java.lang.Thread.currentThread;

@Slf4j
@Component
public class HoldoutStore {

    private final Client client;
    private final KV kv;

    public HoldoutStore(Client client, EtcdFactory factory) {
        this.client = client;
        this.kv = factory.kv();
    }

    public static String toHoldoutKey(String runningKey) {
        return runningKey.replaceFirst("^/running/", Keys.PathParts.HOLDOUTS);
    }

    public PipelinePage page(@Nullable String after, int pageSize) {
        var size = Math.max(1, Math.min(pageSize, ScheduledJobScanner.MAX_PAGE_SIZE));
        var pipelinesPrefix = Keys.PathParts.HOLDOUT_PIPELINES;
        var fromKey = (after == null || after.isBlank())
                ? pipelinesPrefix
                : EtcdPagingScanner.incrementKey(bytes(after))
                .toString(StandardCharsets.UTF_8);
        var endKey = EtcdPagingScanner.prefixEndOf(pipelinesPrefix)
                .toString(StandardCharsets.UTF_8);
        // The range holds undecodable child keys, so a page must not truncate by KV count.
        var scanner = EtcdPagingScanner.ofRange(client, fromKey, endKey, size);

        var items = new ArrayList<PipelineStateVO>(size);
        String lastKey = null;
        while (items.size() < size && scanner.hasNext()) {
            var kv = scanner.next();
            var record = Decoding.pipeline(kv);
            if (record != null) {
                items.add(PipelineStateVO.of(record.key(), record.value(), record.revision()));
                lastKey = kv.getKey().toString(StandardCharsets.UTF_8);
            }
        }
        var hasMore = lastKey != null && items.size() >= size;
        var nextAfter = hasMore ? lastKey : null;
        return new PipelinePage(items, nextAfter);
    }

    public long countPipelines() {
        var pipelinesPrefix = Keys.PathParts.HOLDOUT_PIPELINES;
        var endKey = EtcdPagingScanner.prefixEndOf(pipelinesPrefix).toString(StandardCharsets.UTF_8);
        long count = 0;
        try {
            var scanner = EtcdPagingScanner.ofRange(client, pipelinesPrefix, endKey, 1000);
            while (scanner.hasNext()) {
                var key = scanner.next().getKey().toString(StandardCharsets.UTF_8);
                if (Keys.Schemas.HOLDOUT_PIPELINE.parse(key) != null) {
                    count++;
                }
            }
            return count;
        } catch (Exception e) {
            log.error("[Store] Failed to count holdout pipelines", e);
            throw Errors.SYSTEM.exception("Failed to count holdout pipelines", e);
        }
    }

    @Nullable
    public PipelineStateRecord find(PipelineStub stub) {
        var key = bytes(Keys.Schemas.HOLDOUT_PIPELINE.format(stub));
        try {
            var resp = kv.get(key).get();
            if (resp.getCount() == 0) {
                return null;
            }
            return Decoding.pipeline(resp.getKvs().getFirst());
        } catch (InterruptedException e) {
            currentThread().interrupt();
            log.error("[Store] Get holdout pipelines interrupted pipeline={}", stub, e);
            throw Errors.SYSTEM.exception("Failed to get holdout pipelines: " + stub, e);
        } catch (Exception e) {
            log.error("[Store] Failed to get holdout pipelines pipeline={}", stub, e);
            throw Errors.SYSTEM.exception("Failed to get holdout pipelines: " + stub, e);
        }
    }

    public List<JobStateRecord> jobs(PipelineStub stub) {
        return decodeAll(
                Keys.Schemas.HOLDOUT_JOBS_IN_PIPELINE.format(stub),
                Decoding::job,
                "holdout jobs"
        );
    }

    public List<StageStateRecord> stages(PipelineStub stub) {
        return decodeAll(
                Keys.Schemas.HOLDOUT_STAGES_IN_PIPELINE.format(stub),
                Decoding::stage,
                "holdout stages"
        );
    }

    private <T> List<T> decodeAll(String prefix, Function<KeyValue, T> decoder, String what) {
        var kvs = scanPrefix(prefix);
        var result = new ArrayList<T>(kvs.size());
        for (var kv : kvs) {
            var decoded = decoder.apply(kv);
            if (decoded == null) {
                throw new RuntimeStateUnreadableException(
                        what + " is present but undecodable: " + kv.getKey().toString(StandardCharsets.UTF_8), null);
            }
            result.add(decoded);
        }
        return result;
    }

    public long delete(PipelineStub stub) {
        long total = 0;
        total += deleteByPrefix(Keys.Schemas.HOLDOUT_JOBS_IN_PIPELINE.format(stub));
        total += deleteByPrefix(Keys.Schemas.HOLDOUT_RELATIONS_IN_PIPELINE.format(stub));
        total += deleteByPrefix(Keys.Schemas.HOLDOUT_STAGES_IN_PIPELINE.format(stub));
        total += deleteByPrefix(Keys.Schemas.HOLDOUT_PIPELINE.format(stub) + SEPARATOR);
        total += deleteExact(Keys.Schemas.HOLDOUT_PIPELINE.format(stub));
        return total;
    }

    public long totalKeys() {
        var key = bytes(Keys.PathParts.HOLDOUTS);
        var opt = GetOption.builder().isPrefix(true).build();
        try {
            return kv.get(key, opt).get().getCount();
        } catch (InterruptedException e) {
            currentThread().interrupt();
            log.error("[Store] Count holdout keys interrupted", e);
            throw Errors.SYSTEM.exception("Failed to count holdout keys", e);
        } catch (Exception e) {
            log.error("[Store] Failed to count holdout keys", e);
            throw Errors.SYSTEM.exception("Failed to count holdout keys", e);
        }
    }

    private List<KeyValue> scanPrefix(String prefix) {
        var key = bytes(prefix);
        var opt = GetOption.builder().isPrefix(true).build();
        try {
            return kv.get(key, opt).get().getKvs();
        } catch (InterruptedException e) {
            currentThread().interrupt();
            log.error("[Store] Scan prefix interrupted prefix={}", prefix, e);
            throw Errors.SYSTEM.exception("Failed to scan holdout prefix: " + prefix, e);
        } catch (Exception e) {
            log.error("[Store] Failed to scan prefix prefix={}", prefix, e);
            throw Errors.SYSTEM.exception("Failed to scan holdout prefix: " + prefix, e);
        }
    }

    private long deleteByPrefix(String prefix) {
        var key = bytes(prefix);
        var opt = DeleteOption.builder().isPrefix(true).build();
        try {
            return kv.delete(key, opt).get().getDeleted();
        } catch (InterruptedException e) {
            currentThread().interrupt();
            log.error("[Store] Delete prefix interrupted prefix={}", prefix, e);
            throw Errors.SYSTEM.exception("Failed to delete holdout prefix: " + prefix, e);
        } catch (Exception e) {
            log.error("[Store] Delete prefix failed prefix={}", prefix, e);
            throw Errors.SYSTEM.exception("Failed to delete holdout prefix: " + prefix, e);
        }
    }

    private long deleteExact(String keyStr) {
        var key = bytes(keyStr);
        try {
            return kv.delete(key).get().getDeleted();
        } catch (InterruptedException e) {
            currentThread().interrupt();
            log.error("[Store] Delete key interrupted key={}", keyStr, e);
            throw Errors.SYSTEM.exception("Failed to delete holdout key: " + keyStr, e);
        } catch (Exception e) {
            log.error("[Store] Failed to delete key key={}", keyStr, e);
            throw Errors.SYSTEM.exception("Failed to delete holdout key: " + keyStr, e);
        }
    }

    @UtilityClass
    static class Decoding {

        private static final KVCodec<PipelineStub, PipelineState> CODEC_PIPELINE
                = GenericKVCodec.ofJsonified(Keys.Schemas.HOLDOUT_PIPELINE, PipelineState.class);
        private static final KVCodec<JobStub, JobState> CODEC_JOB
                = GenericKVCodec.ofJsonified(Keys.Schemas.HOLDOUT_JOB, JobState.class);
        private static final KVCodec<StageStub, StageState> CODEC_STAGE
                = GenericKVCodec.ofJsonified(Keys.Schemas.HOLDOUT_STAGE, StageState.class);

        @Nullable
        private static <K, V, R extends KVRecord<K, V>> R decode(
                KVCodec<K, V> codec, @Nullable KeyValue kv,
                Function<KVRecord<K, V>, R> toRecord
        ) {
            var r = codec.decode(kv);
            return r == null ? null : toRecord.apply(r);
        }

        @Nullable
        static PipelineStateRecord pipeline(@Nullable KeyValue kv) {
            return decode(CODEC_PIPELINE, kv, PipelineStateRecord::of);
        }

        @Nullable
        static JobStateRecord job(@Nullable KeyValue kv) {
            return decode(CODEC_JOB, kv, JobStateRecord::of);
        }

        @Nullable
        static StageStateRecord stage(@Nullable KeyValue kv) {
            return decode(CODEC_STAGE, kv, StageStateRecord::of);
        }
    }
}
