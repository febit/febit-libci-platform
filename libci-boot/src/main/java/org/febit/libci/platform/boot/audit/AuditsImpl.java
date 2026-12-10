/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.audit;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.boot.auth.ActorEnricher;
import org.febit.libci.platform.boot.bus.EventDispatcher;
import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;

@Component
@lombok.RequiredArgsConstructor
public class AuditsImpl implements Audits {

    private final EventDispatcher dispatcher;
    private final ObjectProvider<ActorEnricher> enrichers;

    @Override
    public void publish(SysAuditEvent.Builder builder) {
        dispatcher.dispatch(enrich(builder));
    }

    @Override
    public void publishAfterCommit(SysAuditEvent.Builder builder) {
        dispatcher.dispatchAfterCommit(() -> enrich(builder));
    }

    private SysAuditEvent enrich(SysAuditEvent.Builder builder) {
        var actor = builder.actor();
        for (var enricher : enrichers.orderedStream().toList()) {
            actor = enricher.enrich(actor);
        }
        return builder.actor(actor).build();
    }
}
