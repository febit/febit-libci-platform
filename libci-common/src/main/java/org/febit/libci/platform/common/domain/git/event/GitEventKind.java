/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.Valued;
import org.febit.lang.util.Maps;

import org.febit.libci.platform.common.domain.pipeline.PipelineSource;

import lombok.AccessLevel;
import org.jspecify.annotations.Nullable;

import java.util.Map;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum  GitEventKind implements Valued<String> {

    PUSH(GitEventActions.PUSH, Category.BRANCH, PipelineSource.PUSH),
    TAG_CREATED(GitEventActions.TAG_CREATED, Category.TAG, PipelineSource.PUSH),
    TAG_REMOVED(GitEventActions.TAG_REMOVED, Category.TAG, null),
    MERGE_REQUEST_OPENED(
            GitEventActions.MERGE_REQUEST_OPENED, Category.MERGE_REQUEST, PipelineSource.MERGE_REQUEST_EVENT),
    MERGE_REQUEST_UPDATED(
            GitEventActions.MERGE_REQUEST_UPDATED, Category.MERGE_REQUEST, PipelineSource.MERGE_REQUEST_EVENT),
    MERGE_REQUEST_MERGED(
            GitEventActions.MERGE_REQUEST_MERGED, Category.MERGE_REQUEST, PipelineSource.PUSH),
    COMMAND("command", Category.OTHERS, PipelineSource.CHAT),
    ;

    private static final Map<String, GitEventKind> MAPPING = Maps.mappingMultiKeys(
            values(),
            GitEventKind::name,
            GitEventKind::getValue
    );

    @JsonValue
    private final String value;
    private final Category category;

    @Nullable
    @lombok.Getter(AccessLevel.NONE)
    private final PipelineSource source;

    public enum Category {
        BRANCH,
        TAG,
        MERGE_REQUEST,
        OTHERS,
    }

    @JsonCreator
    public static GitEventKind of(String value) {
        var result = MAPPING.get(value);
        if (result == null) {
            throw new IllegalArgumentException("Unknown webhook trigger action: " + value);
        }
        return result;
    }

    @Nullable
    public PipelineSource source() {
        return source;
    }

    public boolean isMergeRequest() {
        return category == Category.MERGE_REQUEST;
    }
}
