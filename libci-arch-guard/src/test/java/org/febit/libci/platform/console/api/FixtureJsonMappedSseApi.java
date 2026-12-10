/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;

import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Fixture Json Mapped SSE")
@JsonApiMapping("/api/v1/fixture-sse")
public class FixtureJsonMappedSseApi implements IBasicApi {

    @Permissions.BasicUser
    @GetMapping("/stream")
    public SseEmitter stream() {
        return new SseEmitter();
    }

    @Permissions.BasicUser
    @GetMapping("/ping")
    public IResponse<String> ping() {
        return ok("pong");
    }
}
