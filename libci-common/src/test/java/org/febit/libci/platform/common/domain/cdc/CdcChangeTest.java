/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.cdc;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class CdcChangeTest {

    private static CdcChange parse(String json) {
        return CdcChange.parse(json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void parse_returnsNullWhenBodyMissing() {
        assertNull(CdcChange.parse(null));
        assertNull(CdcChange.parse(new byte[0]));
    }

    @Test
    void parse_readsSnakeCasePayload() {
        var change = parse("""
                {
                  "rule": "libci-pipeline",
                  "kind": "PUT",
                  "prefix": "/libci/pipeline/",
                  "full_key": "/libci/pipeline/7",
                  "namespace": "libci",
                  "key": "pipeline/7",
                  "value": "{\\"id\\":7}",
                  "prev_value": null,
                  "lease_id": 0,
                  "revision": 42,
                  "captured_at": 1767225600000,
                  "change_set_size": 3
                }
                """);

        assertNotNull(change);
        assertEquals("libci-pipeline", change.rule());
        assertEquals(CdcChange.Kind.PUT, change.kind());
        assertEquals("/libci/pipeline/", change.prefix());
        assertEquals("/libci/pipeline/7", change.fullKey());
        assertEquals("libci", change.namespace());
        assertEquals("pipeline/7", change.key());
        assertEquals("{\"id\":7}", change.value());
        assertNull(change.prevValue());
        assertEquals(0L, change.leaseId());
        assertEquals(42L, change.revision());
        assertEquals(1767225600000L, change.capturedAt());
        assertEquals(3, change.changeSetSize());
        assertFalse(change.isDelete());
    }

    @Test
    void isDelete_followsKind() {
        var change = parse("""
                {"kind":"DELETE","full_key":"/libci/pipeline/7","prev_value":"{\\"id\\":7}"}
                """);

        assertNotNull(change);
        assertTrue(change.isDelete());
        assertNull(change.value());
        assertEquals("{\"id\":7}", change.prevValue());
    }
}
