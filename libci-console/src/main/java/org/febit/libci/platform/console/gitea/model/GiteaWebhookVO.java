/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.model;

import org.febit.libci.platform.clients.gitea.model.GiteaHook;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

@lombok.Getter
@lombok.Setter
public class GiteaWebhookVO {

    private @Nullable Long id;
    private @Nullable String name;
    private @Nullable String url;
    private @Nullable List<String> events;
    private @Nullable Boolean active;

    public static GiteaWebhookVO of(GiteaHook webhook) {
        var vo = new GiteaWebhookVO();
        vo.setId(webhook.id());
        vo.setName(webhook.name());
        vo.setEvents(webhook.events());
        vo.setActive(webhook.active());
        Map<String, String> config = webhook.config();
        vo.setUrl(config == null ? null : config.get("url"));
        return vo;
    }
}
