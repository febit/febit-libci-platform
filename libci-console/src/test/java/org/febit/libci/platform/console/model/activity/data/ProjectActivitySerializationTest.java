/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.activity.data;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.activity.ProjectActivityData;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.activity.ProjectActivityObjectType;
import org.febit.libci.platform.common.domain.activity.data.PipelineCanceledData;
import org.febit.libci.platform.common.domain.activity.data.PipelineFailedData;
import org.febit.libci.platform.common.domain.activity.data.PipelineSucceededData;
import org.febit.libci.platform.common.domain.activity.data.PipelineTriggeredData;
import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;

import java.util.List;

import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;
import static org.febit.libci.platform.console.EventAssertions.assertConnectivity;

class ProjectActivitySerializationTest {

    private static final long PROJECT_ID = 7L;

    private static ProjectActivityEvent event(ProjectActivityData data, ProjectActivityObjectType objectType) {
        return ProjectActivityEvent.builder()
                .projectId(PROJECT_ID)
                .eventType(data.type())
                .actor(new ActorImpl(ActorType.USER, "user:1", "127.0.0.1"))
                .objectType(objectType)
                .objectId("obj")
                .objectLabel("label")
                .data(data)
                .build();
    }

    @Test
    void projectCreated() {
        var data = ProjectCreatedData.builder().name("proj").visibility(Visibility.PUBLIC).build();
        var event = event(data, ProjectActivityObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "proj")
                .isEqualTo("$.data.visibility", Visibility.PUBLIC.name());
    }

    @Test
    void pipelineTriggered() {
        var data = PipelineTriggeredData.builder()
                .pipelineName("ci").pipelineIid(3L).branch("main").trigger("manual").build();
        var event = event(data, ProjectActivityObjectType.PIPELINE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.pipelineName", "ci")
                .isEqualTo("$.data.branch", "main");
    }

    @Test
    void memberAdded() {
        var data = MemberAddedData.builder()
                .memberId(2L).role(List.of(ProjectRole.MAINTAINER)).build();
        var event = event(data, ProjectActivityObjectType.MEMBER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .asList("$.data.role").containsExactly(ProjectRole.MAINTAINER.name());
    }

    @Test
    void webhookCreated() {
        var data = WebhookCreatedData.builder()
                .repoPath("g/r").eventTypes(List.of("push", "tag")).build();
        var event = event(data, ProjectActivityObjectType.WEBHOOK);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .asList("$.data.eventTypes").containsExactly("push", "tag");
    }

    @Test
    void variableCreated() {
        var data = VariableCreatedData.builder()
                .key("TOKEN").scope(CiVariableScope.PROJECT).masked(true).build();
        var event = event(data, ProjectActivityObjectType.VARIABLE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.key", "TOKEN")
                .isEqualTo("$.data.masked", true)
                .isEqualTo("$.data.scope", CiVariableScope.PROJECT.name());
    }

    @Test
    void settingChanged() {
        var data = SettingChangedData.builder()
                .scope("GIT_REPO").category("ci").setting("timeout").from("60").to("120").build();
        var event = event(data, ProjectActivityObjectType.GIT_REPO);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.scope", "GIT_REPO")
                .isEqualTo("$.data.category", "ci")
                .isEqualTo("$.data.setting", "timeout")
                .isEqualTo("$.data.from", "60")
                .isEqualTo("$.data.to", "120");
    }

    @Test
    void memberRoleChanged() {
        var data = MemberRoleChangedData.builder()
                .memberId(2L)
                .roleFrom(List.of(ProjectRole.DEVELOPER))
                .roleTo(List.of(ProjectRole.MAINTAINER, ProjectRole.OWNER)).build();
        var event = event(data, ProjectActivityObjectType.MEMBER);

        assertConnectivity(event);
        var path = assertJsonPath(JacksonUtils.toNamedMap(event));
        path.asList("$.data.roleFrom").containsExactly(ProjectRole.DEVELOPER.name());
        path.asList("$.data.roleTo").containsExactly(
                ProjectRole.MAINTAINER.name(), ProjectRole.OWNER.name());
    }

    @Test
    void projectPathChanged() {
        var data = ProjectPathChangedData.builder().from("a").to("b").build();
        var event = event(data, ProjectActivityObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.from", "a")
                .isEqualTo("$.data.to", "b");
    }

    @Test
    void variableDeleted() {
        var data = VariableDeletedData.builder().key("TOKEN").scope(CiVariableScope.PROJECT).build();
        var event = event(data, ProjectActivityObjectType.VARIABLE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.key", "TOKEN")
                .isEqualTo("$.data.scope", CiVariableScope.PROJECT.name());
    }

    @Test
    void pipelineCanceled() {
        var data = PipelineCanceledData.builder().pipelineIid(3L).build();
        var event = event(data, ProjectActivityObjectType.PIPELINE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.pipelineIid", 3L);
    }

    @Test
    void runnerBound() {
        var data = RunnerBoundData.builder().runnerId(9L).build();
        var event = event(data, ProjectActivityObjectType.RUNNER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.runnerId", 9L);
    }

    @Test
    void gitWebhookDeleted() {
        var data = GitWebhookDeletedData.builder().repoPath("g/r").build();
        var event = event(data, ProjectActivityObjectType.WEBHOOK);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.repoPath", "g/r");
    }

    @Test
    void memberRemoved() {
        var data = MemberRemovedData.builder().memberId(2L).build();
        var event = event(data, ProjectActivityObjectType.MEMBER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.objectLabel", "label")
                .isEqualTo("$.data.memberId", 2L);
    }

    @Test
    void pipelineFailed() {
        var data = PipelineFailedData.builder().pipelineIid(3L).du(123L).reason("boom").build();
        var event = event(data, ProjectActivityObjectType.PIPELINE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.pipelineIid", 3L)
                .isEqualTo("$.data.du", 123L)
                .isEqualTo("$.data.reason", "boom");
    }

    @Test
    void pipelineSucceeded() {
        var data = PipelineSucceededData.builder()
                .pipelineIid(3L).branch("main").commit("abc").du(123L).build();
        var event = event(data, ProjectActivityObjectType.PIPELINE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.pipelineIid", 3L)
                .isEqualTo("$.data.branch", "main")
                .isEqualTo("$.data.commit", "abc")
                .isEqualTo("$.data.du", 123L);
    }

    @Test
    void projectArchived() {
        var data = ProjectArchivedData.builder().build();
        var event = event(data, ProjectActivityObjectType.PROJECT);

        assertConnectivity(event);
    }

    @Test
    void projectAvatarChanged() {
        var data = ProjectAvatarChangedData.builder().build();
        var event = event(data, ProjectActivityObjectType.PROJECT);

        assertConnectivity(event);
    }

    @Test
    void projectUnarchived() {
        var data = ProjectUnarchivedData.builder().build();
        var event = event(data, ProjectActivityObjectType.PROJECT);

        assertConnectivity(event);
    }

    @Test
    void projectUpdated() {
        var data = ProjectUpdatedData.builder().name("proj").build();
        var event = event(data, ProjectActivityObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "proj");
    }

    @Test
    void projectVisibilityChanged() {
        var data = ProjectVisibilityChangedData.builder()
                .from(Visibility.PRIVATE).to(Visibility.PUBLIC).build();
        var event = event(data, ProjectActivityObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.from", Visibility.PRIVATE.name())
                .isEqualTo("$.data.to", Visibility.PUBLIC.name());
    }

    @Test
    void repoLinked() {
        var data = GitRepoLinkedData.builder().repoPath("g/r").instance("gitea").build();
        var event = event(data, ProjectActivityObjectType.GIT_REPO);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.repoPath", "g/r")
                .isEqualTo("$.data.instance", "gitea");
    }

    @Test
    void repoUnlinked() {
        var data = GitRepoUnlinkedData.builder().repoPath("g/r").build();
        var event = event(data, ProjectActivityObjectType.GIT_REPO);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.repoPath", "g/r");
    }

    @Test
    void runnerUnbound() {
        var data = RunnerUnboundData.builder().runnerId(9L).build();
        var event = event(data, ProjectActivityObjectType.RUNNER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.runnerId", 9L);
    }

    @Test
    void variableUpdated() {
        var data = VariableUpdatedData.builder()
                .key("TOKEN").scope(CiVariableScope.PROJECT).masked(true)
                .changes(List.of("masked")).build();
        var event = event(data, ProjectActivityObjectType.VARIABLE);

        assertConnectivity(event);
        var path = assertJsonPath(JacksonUtils.toNamedMap(event));
        path.isEqualTo("$.data.key", "TOKEN")
                .isEqualTo("$.data.masked", true)
                .isEqualTo("$.data.scope", CiVariableScope.PROJECT.name());
        path.asList("$.data.changes").containsExactly("masked");
    }

    @Test
    void webhookUpdated() {
        var data = WebhookUpdatedData.builder()
                .repoPath("g/r").changes(List.of("events")).build();
        var event = event(data, ProjectActivityObjectType.WEBHOOK);

        assertConnectivity(event);
        var path = assertJsonPath(JacksonUtils.toNamedMap(event));
        path.isEqualTo("$.data.repoPath", "g/r");
        path.asList("$.data.changes").containsExactly("events");
    }
}
