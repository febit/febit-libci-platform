/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;

import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class GitEventSerializationTest {

    private static final Long REPO_ID = 9101L;

    private static EventContext context(GitEventKind action) {
        return EventContext.builder()
                .traceId(UUID.randomUUID())
                .deliveryId("delivery-1")
                .version("1.0")
                .provider(GitInstanceKind.GITEA_CE)
                .repository(Repository.builder().id(REPO_ID).fullPath("group/repo").url("https://x").defaultBranch("main")
                        .visibility(RepoVisibility.PUBLIC).build())
                .sender(EventActor.builder().id(1L).login("alice").name("Alice").build())
                .action(action)
                .protectedContext(false)
                .build();
    }

    @Test
    void pushRoundTrip() {
        var event = PushEvent.builder()
                .context(context(GitEventKind.PUSH))
                .branch(new Ref("main", "abc123"))
                .before("0000000")
                .forced(false)
                .totalCommits(3)
                .headCommit(new Commit("sha1", "msg", null, null, null, null, null, null, null))
                .build();
        var json = JacksonUtils.jsonify(event);

        var push = assertInstanceOf(PushEvent.class, JacksonUtils.parse(json, GitEvent.class));
        assertEquals("main", push.ref());
        assertEquals("abc123", push.branch().sha());
        assertEquals("0000000", push.before());
        assertFalse(push.forced());
        assertEquals(3, push.totalCommits());
        assertNotNull(push.headCommit());
        assertNotNull(push.traceId());
        assertEquals(GitEventKind.PUSH, push.kind());
        assertEquals(REPO_ID, push.gitRepoId());
    }

    @Test
    void tagRemovedCarriesNullSha() {
        var event = TagEvent.builder()
                .context(context(GitEventKind.TAG_REMOVED))
                .tag(new Ref("v1.0", null))
                .build();
        var json = JacksonUtils.jsonify(event);

        assertThat(json).contains("\"action\":\"tag_removed\"");
        var tag = assertInstanceOf(TagEvent.class, JacksonUtils.parse(json, GitEvent.class));
        assertNull(tag.tag().sha());
    }

    @Test
    void tagCreatedRoundTrip() {
        var event = TagEvent.builder()
                .context(context(GitEventKind.TAG_CREATED))
                .tag(new Ref("refs/tags/v1.0", "abc123"))
                .headCommit(new Commit("abc123", "Release", null, null, null, null, null, null, null))
                .build();
        var json = JacksonUtils.jsonify(event);

        assertThat(json).contains("\"action\":\"tag_created\"");
        var back = (TagEvent) JacksonUtils.parse(json, GitEvent.class);
        assertInstanceOf(TagEvent.class, back);
        assertEquals("abc123", back.tag().sha());
        assertNotNull(back.headCommit());
        assertEquals("Release", back.headCommit().message());
    }

    @Test
    void mergeRequestRoundTrip() {
        var event = MergeRequestEvent.builder()
                .context(context(GitEventKind.MERGE_REQUEST_MERGED))
                .title("Title")
                .body("body")
                .state(MergeRequestState.MERGED)
                .target(new Ref("refs/heads/main", "targetSha"))
                .source(new Ref("refs/heads/feature", "sourceSha"))
                .mergeCommitSha("mergeSha")
                .webUrl("https://x")
                .build();
        var json = JacksonUtils.jsonify(event);

        var mr = assertInstanceOf(MergeRequestEvent.class, JacksonUtils.parse(json, GitEvent.class));
        assertEquals("refs/heads/main", mr.ref());
        assertEquals("refs/heads/main", mr.target().ref());
        assertEquals("refs/heads/feature", mr.source().ref());
        assertEquals("mergeSha", mr.mergeCommitSha());
        assertEquals("https://x", mr.webUrl());
        assertEquals(MergeRequestState.MERGED, mr.state());
    }

    @Test
    void commandRoundTrip() {
        var event = CommandEvent.builder()
                .context(context(GitEventKind.COMMAND))
                .source(new Ref("refs/heads/feature", "headSha"))
                .build();
        var json = JacksonUtils.jsonify(event);

        assertThat(json).contains("\"action\":\"command\"");
        var command = assertInstanceOf(CommandEvent.class, JacksonUtils.parse(json, GitEvent.class));
        assertEquals("refs/heads/feature", command.ref());
        assertEquals("headSha", command.commitSha());
        assertTrue(command.triggerable());
    }

    @Test
    void everyTriggerableActionHasJsonSubtype() {
        var names = Arrays.stream(GitEvent.class.getAnnotation(JsonSubTypes.class).value())
                .map(JsonSubTypes.Type::name)
                .collect(Collectors.toSet());

        for (var action : GitEventKind.values()) {
            if (action.source() != null) {
                assertTrue(names.contains(action.getValue()), action.name());
            }
        }
    }

    @Test
    void jsonUsesOriginalKindWithoutExt() {
        var base = context(GitEventKind.PUSH);
        var event = PushEvent.builder()
                .context(EventContext.builder()
                        .traceId(base.traceId())
                        .deliveryId(base.deliveryId())
                        .originalKind("push")
                        .version(base.version())
                        .provider(base.provider())
                        .repository(base.repository())
                        .webhookId(base.webhookId())
                        .projectId(base.projectId())
                        .sender(base.sender())
                        .action(base.action())
                        .protectedContext(base.protectedContext())
                        .build())
                .branch(new Ref("refs/heads/main", "abc123"))
                .totalCommits(0)
                .build();
        var json = JacksonUtils.jsonify(event);

        assertThat(json).contains("\"originalKind\":\"push\"");
        assertThat(json).doesNotContain("\"ext\":");
        assertThat(json).doesNotContain("\"externalEventKind\"");
    }
}
