/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.handlers;

import org.febit.common.jsonrpc2.internal.protocol.Notification;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RealtimeRpcErrorsTest {

    @Test
    void codesAndMessagesAreDeclared() {
        assertEquals(401, RealtimeRpcErrors.REALTIME_UNAUTHORIZED.code());
        assertEquals("Unauthorized", RealtimeRpcErrors.REALTIME_UNAUTHORIZED.message());
        assertEquals("Unauthorized", RealtimeRpcErrors.REALTIME_UNAUTHORIZED.description());

        assertEquals(400, RealtimeRpcErrors.INVALID_MESSAGE_FMT.code());
        assertEquals("Invalid message format", RealtimeRpcErrors.INVALID_MESSAGE_FMT.message());
    }

    @Test
    void toNotificationCarriesMethodAndDefaultError() {
        var message = assertInstanceOf(Notification.class, RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toNotification());

        assertEquals(RealtimeRpcErrors.METHOD_ERROR_NOTIFY, message.method());
        assertNotNull(message.params());
    }

    @Test
    void toNotificationAcceptsOverrideMessage() {
        var notification = (Notification) RealtimeRpcErrors.INVALID_MESSAGE_FMT
                .toNotification("no such method");

        assertEquals(RealtimeRpcErrors.METHOD_ERROR_NOTIFY, notification.method());
        assertNotNull(notification.params());
    }

    @Test
    void exposesRpcError() {
        assertNotNull(RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toError());
        assertNotNull(RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException());
    }
}
