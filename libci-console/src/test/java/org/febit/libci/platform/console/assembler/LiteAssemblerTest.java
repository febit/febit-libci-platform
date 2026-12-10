/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class LiteAssemblerTest {

    private LiteAssembler<Holder, String, Lite, String> newAssembler(
            AtomicInteger listerCalls,
            List<String> postProcessed,
            Predicate<String> exists
    ) {
        return LiteAssembler.<Holder, String, Lite, String>builder()
                .idExtractor(h -> h.id)
                .liteSetter((h, l) -> h.lite = l)
                .lister(ids -> {
                    listerCalls.incrementAndGet();
                    return ids.stream()
                            .filter(exists)
                            .map(id -> new Lite(id, "v-" + id))
                            .toList();
                })
                .toLite(Lite::value)
                .keyOf(Lite::id)
                .postProcess(lites -> lites.forEach(postProcessed::add))
                .build();
    }

    private LiteAssembler<Holder, String, Lite, String> newAssembler(
            AtomicInteger listerCalls,
            List<String> postProcessed
    ) {
        return newAssembler(listerCalls, postProcessed, id -> true);
    }

    @Test
    void fillNullAwareIsNoOp() {
        var calls = new AtomicInteger();
        var post = new ArrayList<String>();
        var assembler = newAssembler(calls, post);
        var holder = new Holder("a");

        assembler.fill(null);

        assertNull(holder.lite);
        assertThat(calls.get()).isZero();
        assertThat(post).isEmpty();
    }

    @Test
    void fillAllNullCollectionIsNoOp() {
        var calls = new AtomicInteger();
        var post = new ArrayList<String>();
        var assembler = newAssembler(calls, post);

        assembler.fillAll(null);

        assertThat(calls.get()).isZero();
    }

    @Test
    void fillResolvesAndFillsBack() {
        var calls = new AtomicInteger();
        var post = new ArrayList<String>();
        var assembler = newAssembler(calls, post);
        var holder = new Holder("a");

        assembler.fill(holder);

        assertEquals("v-a", holder.lite);
        assertEquals(1, calls.get());
    }

    @Test
    void fillAllQueriesOnceForDuplicatedIds() {
        var calls = new AtomicInteger();
        var post = new ArrayList<String>();
        var assembler = newAssembler(calls, post);
        var a1 = new Holder("a");
        var a2 = new Holder("a");
        var a3 = new Holder(null);

        assembler.fillAll(List.of(a1, a2, a3));

        assertEquals(1, calls.get());
        assertEquals("v-a", a1.lite);
        assertEquals("v-a", a2.lite);
        assertNull(a3.lite);
    }

    @Test
    void missingIdFillsNull() {
        var calls = new AtomicInteger();
        var post = new ArrayList<String>();
        var assembler = newAssembler(calls, post, id -> !"b".equals(id));
        var known = new Holder("a");
        var unknown = new Holder("b");

        assembler.fillAll(List.of(known, unknown));

        assertEquals("v-a", known.lite);
        assertNull(unknown.lite);
    }

    @Test
    void postProcessReceivesResolvedLites() {
        var calls = new AtomicInteger();
        var post = new ArrayList<String>();
        var assembler = newAssembler(calls, post);

        assembler.fillAll(List.of(new Holder("a"), new Holder("b")));

        assertThat(post).containsExactlyInAnyOrder("v-a", "v-b");
    }

    @Test
    void missingRequiredFunctionFailsAtBuild() {
        assertThrows(NullPointerException.class, () -> LiteAssembler.<Holder, String, Lite, String>builder()
                .idExtractor(h -> h.id)
                .liteSetter((h, l) -> h.lite = l)
                .lister(ids -> List.of())
                .toLite(Lite::value)
                .build());
    }

    static class Holder {
        final String id;
        String lite;

        Holder(String id) {
            this.id = id;
        }
    }

    record Lite(String id, String value) {
    }
}
