/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.KeyValue;
import io.etcd.jetcd.kv.GetResponse;
import io.etcd.jetcd.options.GetOption;
import org.febit.common.etcd.store.EtcdPagingScanner;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;
import org.febit.libci.platform.workflow.contract.model.ScheduledJobPage;
import org.febit.libci.platform.workflow.contract.store.Keys;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

import static org.febit.common.etcd.store.codec.CodecUtils.bytes;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class ScheduledJobScanner {

    static final int MAX_PAGE_SIZE = 1000;

    private final EtcdFactory factory;

    public ScheduledJobPage page(@Nullable String after, int size) {
        var pageSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        var prefix = Keys.PathParts.RUNNING_JOBS;
        var end = EtcdPagingScanner.prefixEndOf(prefix);
        var from = (after == null || after.isBlank())
                ? bytes(prefix)
                : EtcdPagingScanner.incrementKey(bytes(after));

        var rows = new ArrayList<JobStateVO>(pageSize);
        long revision = 0L;
        String scannedTo = null;
        var exhausted = false;
        while (rows.size() < pageSize) {
            var kvs = fetch(from, end, pageSize);
            if (revision == 0L) {
                revision = kvs.revision();
            }
            if (kvs.items().isEmpty()) {
                exhausted = true;
                break;
            }
            for (var kv : kvs.items()) {
                scannedTo = kv.getKey().toString(StandardCharsets.UTF_8);
                var vo = toScheduledJob(kv);
                if (vo != null) {
                    rows.add(vo);
                }
            }
            exhausted = kvs.items().size() < pageSize;
            if (exhausted) {
                break;
            }
            from = EtcdPagingScanner.incrementKey(bytes(scannedTo));
        }
        var cursor = exhausted ? null : scannedTo;
        log.debug("[Store] Scheduled jobs scanned after={} rows={} next={} revision={}",
                after, rows.size(), cursor, revision);
        return new ScheduledJobPage(
                rows,
                cursor,
                revision
        );
    }

    @Nullable
    private static JobStateVO toScheduledJob(KeyValue kv) {
        var state = JobStore.decodeOrNull(kv);
        if (state == null) {
            log.warn("[Store] Undecodable scheduled job entry key={}", kv.getKey().toString(StandardCharsets.UTF_8));
            return null;
        }
        if (!state.value().isScheduled()) {
            return null;
        }
        return JobStateVO.of(state.key(), state.value(), state.revision());
    }

    private Fetched fetch(ByteSequence from, ByteSequence end, int limit) {
        try {
            var response = factory.kv()
                    .get(from, GetOption.builder()
                            .withRange(end)
                            .withLimit(limit)
                            .build())
                    .get();
            return new Fetched(response);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while scanning scheduled jobs", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to scan scheduled jobs", e);
        }
    }

    private record Fetched(List<KeyValue> items, long revision) {

        Fetched(GetResponse response) {
            this(response.getKvs(), response.getHeader().getRevision());
        }
    }
}
