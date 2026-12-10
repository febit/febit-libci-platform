/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.util.Maps;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

public class LiteAssembler<A, ID, P, L> {

    private final Function<A, @Nullable ID> idExtractor;

    private final LiteSetter<A, L> liteSetter;

    private final Function<Collection<ID>, List<P>> lister;

    private final Function<P, L> toLite;

    private final Function<P, ID> keyOf;

    private final @Nullable Consumer<Collection<L>> postProcess;

    @lombok.Builder(
            builderClassName = "Builder"
    )
    private LiteAssembler(
            @lombok.NonNull Function<A, @Nullable ID> idExtractor,
            @lombok.NonNull LiteSetter<A, L> liteSetter,
            @lombok.NonNull Function<Collection<ID>, List<P>> lister,
            @lombok.NonNull Function<P, L> toLite,
            @lombok.NonNull Function<P, ID> keyOf,
            @Nullable Consumer<Collection<L>> postProcess
    ) {
        this.idExtractor = idExtractor;
        this.liteSetter = liteSetter;
        this.lister = lister;
        this.toLite = toLite;
        this.keyOf = keyOf;
        this.postProcess = postProcess;
    }

    @FunctionalInterface
    public interface LiteSetter<A, L> {
        void set(A aware, @Nullable L lite);
    }

    public void fill(@Nullable A aware) {
        if (aware == null) {
            return;
        }
        fillAll(List.of(aware));
    }

    public void fillAll(@Nullable Collection<? extends @Nullable A> collection) {
        if (collection == null || collection.isEmpty()) {
            return;
        }
        var ids = new LinkedHashSet<ID>();
        for (var aware : collection) {
            if (aware == null) {
                continue;
            }
            var id = idExtractor.apply(aware);
            if (id != null) {
                ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            return;
        }
        var liteByIds = resolveLites(ids);
        for (var aware : collection) {
            if (aware == null) {
                continue;
            }
            liteSetter.set(aware, liteByIds.get(idExtractor.apply(aware)));
        }
    }

    private Map<ID, L> resolveLites(Collection<ID> ids) {
        var map = Maps.mapping(lister.apply(ids), keyOf, toLite);
        if (postProcess != null) {
            postProcess.accept(map.values());
        }
        return map;
    }
}
