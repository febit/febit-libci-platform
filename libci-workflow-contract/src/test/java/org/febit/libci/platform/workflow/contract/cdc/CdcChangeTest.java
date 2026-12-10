/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.cdc.CdcChange;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CdcChangeTest {

    private static String json(CdcChange.Kind kind) {
        return "{\"rule\":\"r\",\"kind\":\"" + kind + "\",\"prefix\":\"p\",\"full_key\":\"f\"," +
                "\"namespace\":\"n\",\"key\":\"k\",\"value\":\"v\",\"prev_value\":\"pv\"," +
                "\"lease_id\":1,\"revision\":2,\"captured_at\":3,\"change_set_size\":4}";
    }

    @Test
    void parse_nullYieldsNull() {
        assertNull(CdcChange.parse(null));
    }

    @Test
    void parse_emptyYieldsNull() {
        assertNull(CdcChange.parse(new byte[0]));
    }

    @Test
    void parse_putKind_isNotDelete() {
        var c = CdcChange.parse(json(CdcChange.Kind.PUT).getBytes(StandardCharsets.UTF_8));
        assertNotNull(c);
        assertEquals(CdcChange.Kind.PUT, c.kind());
        assertFalse(c.isDelete());
        assertEquals("v", c.value());
        assertEquals(2L, c.revision());
    }

    @Test
    void parse_deleteKind_isDelete() {
        var c = CdcChange.parse(json(CdcChange.Kind.DELETE).getBytes(StandardCharsets.UTF_8));
        assertNotNull(c);
        assertEquals(CdcChange.Kind.DELETE, c.kind());
        assertTrue(c.isDelete());
    }
}
