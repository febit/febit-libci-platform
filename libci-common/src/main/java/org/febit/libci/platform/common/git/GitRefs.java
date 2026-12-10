/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.git;

import org.febit.libci.platform.common.domain.git.GitRefKind;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

@UtilityClass
public class GitRefs {

    public static final String REFS = "refs/";
    public static final String REFS_HEADS = "refs/heads/";
    public static final String REFS_TAGS = "refs/tags/";

    private static @Nullable String prefixOf(String ref) {
        if (ref.startsWith(REFS_HEADS)) {
            return REFS_HEADS;
        }
        if (ref.startsWith(REFS_TAGS)) {
            return REFS_TAGS;
        }
        return null;
    }

    public static @Nullable GitRefKind kindOf(String ref) {
        var prefix = prefixOf(ref);
        if (prefix == null) {
            return null;
        }
        return REFS_TAGS.equals(prefix) ? GitRefKind.TAG : GitRefKind.BRANCH;
    }

    public static boolean isTagRef(String ref) {
        return ref.startsWith(REFS_TAGS);
    }

    public static String fullBranchRef(String ref) {
        return fullRef(ref, REFS_HEADS);
    }

    public static String fullTagRef(String ref) {
        return fullRef(ref, REFS_TAGS);
    }

    private static String fullRef(String ref, String prefix) {
        return ref.startsWith(REFS) ? ref : prefix + ref;
    }

    public static String shortName(String ref) {
        var prefix = prefixOf(ref);
        return prefix == null ? ref : ref.substring(prefix.length());
    }
}
