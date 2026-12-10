/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.handlers;

import org.febit.common.jsonrpc2.annotation.RpcMapping;
import org.febit.common.jsonrpc2.annotation.RpcParamsKind;
import org.febit.common.jsonrpc2.annotation.RpcRequest;
import org.febit.lang.protocol.BusinessException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.WebRequestAppAuthResolver;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.security.SecretString;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
@RpcMapping()
public class AuthHandler implements RealtimeRpcHandler {

    private final List<WebRequestAppAuthResolver.StdTokenBased> authResolvers;

    @RpcRequest(value = "/v1/auth", paramsKind = RpcParamsKind.FLATTEN_OBJECT)
    public String auth(@Nullable SecretString token) {
        var session = session();
        if (token == null || token.isBlank()) {
            throw RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException("Missing token");
        }
        AppAuth auth;
        try {
            auth = authResolvers.stream()
                    .map(r -> r.resolve(token))
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .findFirst()
                    .orElse(Auths.ANONYMOUS);
        } catch (BusinessException e) {
            // Invalid tokens are uniformly treated as unauthenticated.
            log.info("[Realtime] Auth rejected sessionId={}", session.sessionId());
            log.debug("[Realtime] Auth rejected sessionId={}, reason={}", session.sessionId(), e.getMessage(), e);
            // Close after the reply: a bare close frame reads like a transport failure.
            session.channel().closeAfterReply(CloseStatus.POLICY_VIOLATION);
            throw RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException("Invalid token");
        }
        if (Auths.isAnonymous(auth)) {
            log.info("[Realtime] Auth rejected, anonymous token sessionId={}", session.sessionId());
            session.channel().closeAfterReply(CloseStatus.POLICY_VIOLATION);
            throw RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException("Invalid token");
        }
        if (!auth.kind().isAccount()) {
            // Machine subjects hold no account grants, and their sid belongs to another id space: a session opened by
            // one would inherit the roles of whatever account shares its number.
            log.info(
                    "[Realtime] Auth rejected, non-account subject kind={} sessionId={}",
                    auth.kind(), session.sessionId()
            );
            session.channel().closeAfterReply(CloseStatus.POLICY_VIOLATION);
            throw RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException("Invalid token");
        }
        var current = session.auth();
        // Renewal is only allowed for the same subject: switching would keep old subscriptions and push data across the authorization boundary.
        boolean sameSubject = current != null
                && current.sid().equals(auth.sid())
                && current.kind() == auth.kind();
        if (current != null && !sameSubject) {
            log.warn(
                    "[Realtime] Auth subject switched, rejecting sessionId={}, from={}, to={}",
                    session.sessionId(), current.sid(), auth.sid()
            );
            session.channel().closeAfterReply(CloseStatus.POLICY_VIOLATION);
            throw RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException("Token subject mismatch");
        }
        session.authenticate(auth);
        log.info("[Realtime] Authenticated sessionId={}, userId={}", session.sessionId(), auth.sid());
        return "ok";
    }

}
