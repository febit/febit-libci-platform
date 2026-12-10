/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.activity;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.boot.auth.ActorEnricher;
import org.febit.libci.platform.boot.bus.EventDispatcher;
import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;

@Component
@lombok.RequiredArgsConstructor
public class ActivitiesImpl implements Activities {

    private final EventDispatcher dispatcher;
    private final ObjectProvider<ActorEnricher> enrichers;

    @Override
    public void publish(ProjectActivityEvent.Builder builder) {
        dispatcher.dispatch(enrich(builder));
    }

    @Override
    public void publishAfterCommit(ProjectActivityEvent.Builder builder) {
        dispatcher.dispatchAfterCommit(() -> enrich(builder));
    }

    private ProjectActivityEvent enrich(ProjectActivityEvent.Builder builder) {
        var actor = builder.actor();
        for (var enricher : enrichers.orderedStream().toList()) {
            actor = enricher.enrich(actor);
        }
        return builder.actor(actor).build();
    }
}
