/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit.data;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.audit.SysAuditObjectType;
import org.febit.libci.platform.common.domain.operation.ObjectRef;

import static org.junit.jupiter.api.Assertions.*;

class SysAuditDataBuilderTest {

    @Test
    void toEventCarriesDataAndObjectRef() {
        var builder = AccountCreatedData.builder()
                .username("alice")
                .kind(AccountKind.USER);
        var data = builder.build();

        var event = builder.toEvent(ObjectRef.of("7", "alice")).build();

        assertEquals(data.type(), event.eventType());
        assertEquals(SysAuditObjectType.ACCOUNT, event.objectType());
        assertEquals("7", event.objectId());
        assertEquals("alice", event.objectLabel());
        assertEquals(data, event.data());
    }

    @Test
    void toEventLeavesActorUnset() {
        var event = AccountCreatedData.builder()
                .username("alice")
                .kind(AccountKind.BOT)
                .toEvent(ObjectRef.of("7", "alice"))
                .build();

        assertNull(event.actor());
    }
}
