/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.api;

import org.febit.boot.permission.AnonymousApi;
import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.web.JsonApiMapping;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Generic")
@JsonApiMapping({
        "/api/v1/-"
})
@lombok.RequiredArgsConstructor
public class GenericApi implements IBasicApi {

    private final AppAuth auth;

    @AnonymousApi
    @Operation(description = "Returns pong to confirm the service is reachable.")
    @GetMapping(value = "/ping")
    public IResponse<String> ping() {
        return ok("pong");
    }

    @AnonymousApi
    @Operation(description = "Returns the current caller identity.")
    @GetMapping(value = "/who-am-i")
    public IResponse<AppAuthImpl> whoAmI() {
        return ok(
                AppAuthImpl.copyOf(auth)
        );
    }
}
