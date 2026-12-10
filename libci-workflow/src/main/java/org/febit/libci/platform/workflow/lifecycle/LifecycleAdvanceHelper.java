/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.common.caffeine.CaffeineDebouncer;
import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.util.MdcScope;
import org.febit.libci.platform.workflow.config.LifecycleAdvanceProps;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
@Component
public class LifecycleAdvanceHelper {

    private final LifecycleAdvanceProps props;
    private final CaffeineDebouncer<Object> debouncer;

    public LifecycleAdvanceHelper(LifecycleAdvanceProps props) {
        this.props = props;
        this.debouncer = CaffeineDebouncer.builder()
                .executor(Executors.newVirtualThreadPerTaskExecutor())
                .debounce(props.debounce().window())
                .maxDebounce(props.debounce().max())
                .initCap(props.debounce().initCap())
                .build();
    }

    public <K> void debounce(K key, @lombok.NonNull Consumer<K> action) {
        debouncer.call(key, MdcScope.wrap(action));
    }

    /**
     * {@code action} must re-derive an idempotent transition from the current state, never replay a captured intent.
     *
     * <p>404 returns at once; thrown exceptions propagate without retry.
     */
    public <K, V> IResponse<V> withRetry(K stub, @lombok.NonNull Function<K, IResponse<V>> action) {
        for (int attempt = 1; ; attempt++) {
            var result = action.apply(stub);
            if (result.isSuccess()) {
                return result;
            }
            if (result.isFailedWithStatus(404)) {
                log.info("[Workflow] Advance skipped: entity no longer exists stub={}", stub);
                return result;
            }
            if (attempt >= props.retry().max()) {
                log.error("[Workflow] Advance exhausted retries stub={} code={}", stub, result.getCode());
                return result;
            }
            log.warn(
                    "[Workflow] Advance retry stub={} attempt={}/{} code={}",
                    stub, attempt, props.retry().max(), result.getCode()
            );
            if (!backoff(stub, attempt)) {
                return result;
            }
        }
    }

    private <K> boolean backoff(K stub, int attempt) {
        try {
            Thread.sleep(props.retry().delayBase().toMillis() * attempt);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn(
                    "[Workflow] Advance retry interrupted stub={} attempt={}/{}",
                    stub, attempt, props.retry().max(), e
            );
            return false;
        }
    }
}
