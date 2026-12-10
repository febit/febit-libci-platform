/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import org.febit.libci.platform.common.bus.AppEvent;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "action", include = JsonTypeInfo.As.PROPERTY)
@JsonSubTypes({
        @JsonSubTypes.Type(value = PushEvent.class, name = GitEventActions.PUSH),
        @JsonSubTypes.Type(value = TagEvent.class, name = GitEventActions.TAG_CREATED),
        @JsonSubTypes.Type(value = TagEvent.class, name = GitEventActions.TAG_REMOVED),
        @JsonSubTypes.Type(value = MergeRequestEvent.class, name = GitEventActions.MERGE_REQUEST_OPENED),
        @JsonSubTypes.Type(value = MergeRequestEvent.class, name = GitEventActions.MERGE_REQUEST_UPDATED),
        @JsonSubTypes.Type(value = MergeRequestEvent.class, name = GitEventActions.MERGE_REQUEST_MERGED),
        @JsonSubTypes.Type(value = CommandEvent.class, name = GitEventActions.COMMAND)
})
@JsonIgnoreProperties(ignoreUnknown = true)
public sealed interface GitEvent
        extends AppEvent
        permits PushEvent, TagEvent, MergeRequestEvent, CommandEvent {

    @NonNull
    EventContext context();

    /**
     * Primary ref for routing / filtering: push = {@code refs/heads/x}, tag = {@code refs/tags/x}, merge_request =
     * target branch ref.
     */
    @NonNull
    String ref();

    @Nullable
    String commitSha();

    /**
     * Needs both a source action and a resolved commit; publish and consume must agree or events get dropped.
     */
    default boolean triggerable() {
        return kind().source() != null && commitSha() != null;
    }

    @NonNull
    default UUID traceId() {
        return context().traceId();
    }

    default String deliveryId() {
        return context().deliveryId();
    }

    default String version() {
        return context().version();
    }

    default GitInstanceKind provider() {
        return context().provider();
    }

    default Repository repository() {
        return context().repository();
    }

    default EventActor sender() {
        return context().sender();
    }

    default GitEventKind kind() {
        return context().action();
    }

    default Boolean protectedContext() {
        return context().protectedContext();
    }

    default Long gitRepoId() {
        return context().repository().id();
    }

    default @Nullable Long webhookId() {
        return context().webhookId();
    }
}
