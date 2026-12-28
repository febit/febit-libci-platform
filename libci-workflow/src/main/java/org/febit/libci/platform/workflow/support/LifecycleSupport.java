/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import org.febit.common.caffeine.CaffeineDebouncer;
import org.febit.common.rabbit.delay.DelayMessage;
import org.febit.common.rabbit.delay.DelayQueuePublishException;
import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.febit.lang.jackson.JacksonUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.util.MdcScope;
import org.febit.libci.platform.workflow.config.LifecycleAdvanceProps;
import org.febit.libci.platform.workflow.config.LifecycleConst;
import org.febit.libci.platform.workflow.config.rabbit.DelayConfig;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.lifecycle.DelayScheduler;
import org.febit.libci.platform.workflow.lifecycle.RetryExecutor;

import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
@Component
public class LifecycleSupport implements RetryExecutor, DelayScheduler {

    private final LifecycleAdvanceProps props;
    private final CaffeineDebouncer<Object> debouncer;

    private final RabbitDelayQueue delayQueue;

    public LifecycleSupport(
            LifecycleAdvanceProps props,
            @Qualifier(DelayConfig.DELAY_QUEUE_BEAN_NAME) RabbitDelayQueue delayQueue
    ) {
        this.props = props;
        this.delayQueue = delayQueue;
        this.debouncer = CaffeineDebouncer.builder()
                .executor(Executors.newVirtualThreadPerTaskExecutor())
                .debounce(props.debounce().window())
                .maxDebounce(props.debounce().max())
                .initCap(props.debounce().initCap())
                .build();
    }

    public <K> void debounce(K key, Consumer<K> action) {
        debouncer.call(key, MdcScope.wrap(action));
    }

    /**
     * {@code action} must re-derive an idempotent transition from the current state, never replay a captured intent.
     *
     * <p>Not-found and state conflicts return at once; thrown exceptions propagate without retry.
     */
    @Override
    public <K, V> LifecycleResult<V> withRetry(K stub, Function<K, LifecycleResult<V>> action) {
        for (int attempt = 1; ; attempt++) {
            var result = action.apply(stub);
            if (result.isOk()) {
                return result;
            }
            var error = result.error();
            if (error == LifecycleErrors.LIFECYCLE_PIPELINE_NOT_FOUND
                    || error == LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND
                    || error == LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND) {
                log.info("[Workflow] Retry skipped: entity no longer exists stub={}", stub);
                return result;
            }
            if (error == LifecycleErrors.LIFECYCLE_PIPELINE_STATE_CONFLICT
                    || error == LifecycleErrors.LIFECYCLE_STAGE_STATE_CONFLICT) {
                log.debug("[Workflow] Retry skipped: state conflict stub={} code={}", stub, error.name());
                return result;
            }
            if (attempt >= props.retry().max()) {
                log.error("[Workflow] Retry exhausted stub={} code={}", stub, error.name());
                return result;
            }
            log.warn(
                    "[Workflow] Retry stub={} attempt={}/{} code={}",
                    stub, attempt, props.retry().max(), error.name()
            );
            if (!backoff(stub, attempt)) {
                return result;
            }
        }
    }

    @Override
    public void delay(JobAttemptStub attempt, Instant until) {
        try {
            delayQueue.offer(DelayMessage.builder()
                    .routingKey(LifecycleConst.RoutingKeys.DELAYED_JOB)
                    .jsonContent(JacksonUtils.jsonify(attempt))
                    .deadline(until)
                    .build()
            );
            log.debug("[Workflow] Delayed job armed attempt={} until={}", attempt, until);
        } catch (DelayQueuePublishException e) {
            log.error("[Workflow] Failed to arm delayed job; only the stuck-delayed-job guard can resume it: attempt={}", attempt, e);
        }
    }

    private <K> boolean backoff(K stub, int attempt) {
        try {
            Thread.sleep(props.retry().delayBase().toMillis() * attempt);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn(
                    "[Workflow] Retry interrupted stub={} attempt={}/{}",
                    stub, attempt, props.retry().max(), e
            );
            return false;
        }
    }
}
