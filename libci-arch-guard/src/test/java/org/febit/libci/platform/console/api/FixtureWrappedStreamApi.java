/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import org.febit.libci.platform.common.auth.Permissions;

import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Fixture Wrapped Stream")
@Controller
@RequestMapping("/api/v1/fixture-stream")
public class FixtureWrappedStreamApi implements IBasicApi {

    @Permissions.BasicUser
    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public IResponse<String> events() {
        return ok("event");
    }
}
