/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.git.event.GitEventDecision;

import java.util.EnumMap;
import java.util.Map;

@Component
public class GitEventMetrics {

    static final String FINISHED = "webhook.event.finished";
    static final String REJECTED = "webhook.event.rejected";
    static final String LOG_WRITE_FAILED = "webhook.event.log.write-failed";
    static final String REF_ARCHIVE_FAILED = "webhook.event.ref-archive.failed";

    private static final String TAG_STATUS = "status";

    private final MeterRegistry registry;
    private final Map<GitEventDecision, Counter> finished =
            new EnumMap<>(GitEventDecision.class);
    private final Map<GitEventDecision, Counter> rejected =
            new EnumMap<>(GitEventDecision.class);

    public GitEventMetrics(MeterRegistry registry) {
        this.registry = registry;
        for (var decision : GitEventDecision.values()) {
            finished.put(decision, Counter.builder(FINISHED)
                    .description("Git events that reached an outcome")
                    .tag(TAG_STATUS, decision.value())
                    .register(registry));
            if (decision.failure()) {
                rejected.put(decision, Counter.builder(REJECTED)
                        .description("Git events rejected — alert on any increase")
                        .tag(TAG_STATUS, decision.value())
                        .register(registry));
            }
        }
    }

    public void record(GitEventDecision decision) {
        finished.get(decision).increment();
        var rejectedCounter = rejected.get(decision);
        if (rejectedCounter != null) {
            rejectedCounter.increment();
        }
    }

    public void recordLogWriteFailure(GitEventDecision decision) {
        registry.counter(LOG_WRITE_FAILED, TAG_STATUS, decision.value()).increment();
    }

    public void recordRefArchiveFailure() {
        registry.counter(REF_ARCHIVE_FAILED).increment();
    }
}
