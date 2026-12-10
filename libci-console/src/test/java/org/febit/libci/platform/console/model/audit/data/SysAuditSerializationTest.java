/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit.data;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.audit.SysAuditData;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.audit.SysAuditObjectType;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;

import java.util.List;

import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;
import static org.febit.libci.platform.console.EventAssertions.assertConnectivity;

class SysAuditSerializationTest {

    private static SysAuditEvent event(SysAuditData data, SysAuditObjectType objectType) {
        return SysAuditEvent.builder()
                .eventType(data.type())
                .actor(new ActorImpl(ActorType.USER, "user:1", "127.0.0.1"))
                .objectType(objectType)
                .objectId("obj")
                .objectLabel("label")
                .data(data)
                .build();
    }

    @Test
    void loginSucceeded() {
        var data = LoginSucceededData.builder().username("alice").build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.username", "alice");
    }

    @Test
    void authTokenRenewed() {
        var data = AuthTokenRenewedData.builder().username("alice").build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.username", "alice");
    }

    @Test
    void accountCreated() {
        var data = AccountCreatedData.builder().username("bob").kind(AccountKind.USER).build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.username", "bob")
                .isEqualTo("$.data.kind", AccountKind.USER.name());
    }

    @Test
    void permissionGranted() {
        var data = PermissionGrantedData.builder().permissions(List.of("b.perm", "a.perm")).build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .asList("$.data.permissions").containsExactly("a.perm", "b.perm");
    }

    @Test
    void pipelineAdvanced() {
        var data = PipelineAdvancedData.builder().pipelineId(5L).build();
        var event = event(data, SysAuditObjectType.PIPELINE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.pipelineId", 5L);
    }

    @Test
    void pipelineCanceled() {
        var data = PipelineCanceledAuditData.builder().pipelineId(5L).build();
        var event = event(data, SysAuditObjectType.PIPELINE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.pipelineId", 5L);
    }

    @Test
    void pipelineCancelOrphaned() {
        var data = PipelineCancelOrphanedAuditData.builder().pipelineId(5L).build();
        var event = event(data, SysAuditObjectType.PIPELINE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.pipelineId", 5L);
    }

    @Test
    void pipelineRerun() {
        var data = PipelineRerunAuditData.builder().pipelineId(5L).build();
        var event = event(data, SysAuditObjectType.PIPELINE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.pipelineId", 5L);
    }

    @Test
    void jobRetried() {
        var data = JobRetriedAuditData.builder().jobId(7L).attempt(2).build();
        var event = event(data, SysAuditObjectType.JOB);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.jobId", 7L)
                .isEqualTo("$.data.attempt", 2);
    }

    @Test
    void jobCanceled() {
        var data = JobCanceledAuditData.builder().jobId(7L).attempt(2).build();
        var event = event(data, SysAuditObjectType.JOB);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.jobId", 7L)
                .isEqualTo("$.data.attempt", 2);
    }

    @Test
    void memberRoleChanged() {
        var data = MemberRoleChangedData.builder()
                .memberId(2L).spaceName("g")
                .roleFrom(ProjectSpaceRole.MAINTAINER).roleTo(ProjectSpaceRole.OWNER).build();
        var event = event(data, SysAuditObjectType.MEMBER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.roleFrom", ProjectSpaceRole.MAINTAINER.name())
                .isEqualTo("$.data.roleTo", ProjectSpaceRole.OWNER.name());
    }

    @Test
    void projectVisibilityChanged() {
        var data = ProjectVisibilityChangedData.builder()
                .name("proj").from(Visibility.PUBLIC).to(Visibility.PRIVATE).build();
        var event = event(data, SysAuditObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.from", Visibility.PUBLIC.name())
                .isEqualTo("$.data.to", Visibility.PRIVATE.name());
    }

    @Test
    void loginFailed() {
        var data = LoginFailedData.builder().username("bob").reason(LoginFailedData.Reason.BAD_PASSWORD).build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.username", "bob")
                .isEqualTo("$.data.reason", LoginFailedData.Reason.BAD_PASSWORD.name());
    }

    @Test
    void accountDeleted() {
        var data = AccountDeletedData.builder().username("bob").build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.username", "bob");
    }

    @Test
    void permissionRevoked() {
        var data = PermissionRevokedData.builder().permissions(List.of("b.perm", "a.perm")).build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .asList("$.data.permissions").containsExactly("a.perm", "b.perm");
    }

    @Test
    void spaceCreated() {
        var data = SpaceCreatedData.builder().name("s").visibility(Visibility.PUBLIC).build();
        var event = event(data, SysAuditObjectType.SPACE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "s")
                .isEqualTo("$.data.visibility", Visibility.PUBLIC.name());
    }

    @Test
    void accountDisabled() {
        var data = AccountDisabledData.builder().username("bob").build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.username", "bob");
    }

    @Test
    void accountEnabled() {
        var data = AccountEnabledData.builder().username("bob").build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.username", "bob");
    }

    @Test
    void accountUpdated() {
        var data = AccountUpdatedData.builder().username("bob").changes(List.of("email", "name")).build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        var path = assertJsonPath(JacksonUtils.toNamedMap(event));
        path.isEqualTo("$.data.username", "bob");
        path.asList("$.data.changes").containsExactly("email", "name");
    }

    @Test
    void botTokenIssued() {
        var data = BotTokenIssuedData.builder().username("bob").build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.username", "bob");
    }

    @Test
    void gitInstanceCreated() {
        var data = GitInstanceCreatedData.builder().name("gitea").kind(GitInstanceKind.GITLAB_CE).build();
        var event = event(data, SysAuditObjectType.GIT_INSTANCE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "gitea")
                .isEqualTo("$.data.kind", GitInstanceKind.GITLAB_CE.name());
    }

    @Test
    void gitInstanceDisabled() {
        var data = GitInstanceDisabledData.builder().name("gitea").build();
        var event = event(data, SysAuditObjectType.GIT_INSTANCE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "gitea");
    }

    @Test
    void gitInstanceEnabled() {
        var data = GitInstanceEnabledData.builder().name("gitea").build();
        var event = event(data, SysAuditObjectType.GIT_INSTANCE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "gitea");
    }

    @Test
    void gitInstanceUpdated() {
        var data = GitInstanceUpdatedData.builder().name("gitea").build();
        var event = event(data, SysAuditObjectType.GIT_INSTANCE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "gitea");
    }

    @Test
    void holdoutPipelineDeleted() {
        var data = HoldoutPipelineDeletedData.builder().pipelineId(5L).build();
        var event = event(data, SysAuditObjectType.PIPELINE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.pipelineId", 5L);
    }

    @Test
    void holdoutPipelineSynced() {
        var data = HoldoutPipelineSyncedData.builder().pipelineId(5L).build();
        var event = event(data, SysAuditObjectType.PIPELINE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.pipelineId", 5L);
    }

    @Test
    void memberAdded() {
        var data = MemberAddedData.builder()
                .memberId(2L).spaceName("g")
                .role(ProjectSpaceRole.MAINTAINER).build();
        var event = event(data, SysAuditObjectType.MEMBER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.objectLabel", "label")
                .isEqualTo("$.data.memberId", 2L)
                .isEqualTo("$.data.role", ProjectSpaceRole.MAINTAINER.name());
    }

    @Test
    void memberRemoved() {
        var data = MemberRemovedData.builder().memberId(2L).spaceName("g").build();
        var event = event(data, SysAuditObjectType.MEMBER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.objectLabel", "label")
                .isEqualTo("$.data.memberId", 2L);
    }

    @Test
    void passwordChanged() {
        var data = PasswordChangedData.builder().username("bob").build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.username", "bob");
    }

    @Test
    void passwordReset() {
        var data = PasswordResetData.builder().username("bob").build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.username", "bob");
    }

    @Test
    void permissionSet() {
        var data = PermissionSetData.builder().permissions(List.of("b.perm", "a.perm")).build();
        var event = event(data, SysAuditObjectType.ACCOUNT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .asList("$.data.permissions").containsExactly("a.perm", "b.perm");
    }

    @Test
    void projectArchived() {
        var data = ProjectArchivedData.builder().name("proj").build();
        var event = event(data, SysAuditObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "proj");
    }

    @Test
    void projectAvatarChanged() {
        var data = ProjectAvatarChangedData.builder().name("proj").build();
        var event = event(data, SysAuditObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "proj");
    }

    @Test
    void projectDeleted() {
        var data = ProjectDeletedData.builder().name("proj").path("g/proj").build();
        var event = event(data, SysAuditObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "proj")
                .isEqualTo("$.data.path", "g/proj");
    }

    @Test
    void projectPathChanged() {
        var data = ProjectPathChangedData.builder().name("proj").from("a").to("b").build();
        var event = event(data, SysAuditObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "proj")
                .isEqualTo("$.data.from", "a")
                .isEqualTo("$.data.to", "b");
    }

    @Test
    void projectUnarchived() {
        var data = ProjectUnarchivedData.builder().name("proj").build();
        var event = event(data, SysAuditObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "proj");
    }

    @Test
    void projectUpdated() {
        var data = ProjectUpdatedData.builder().name("proj").build();
        var event = event(data, SysAuditObjectType.PROJECT);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "proj");
    }

    @Test
    void spaceDeleted() {
        var data = SpaceDeletedData.builder().name("s").build();
        var event = event(data, SysAuditObjectType.SPACE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "s");
    }

    @Test
    void spaceMoved() {
        var data = SpaceMovedData.builder().name("s").from("a").to("b").build();
        var event = event(data, SysAuditObjectType.SPACE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "s")
                .isEqualTo("$.data.from", "a")
                .isEqualTo("$.data.to", "b");
    }

    @Test
    void spacePathChanged() {
        var data = SpacePathChangedData.builder().name("s").from("a").to("b").build();
        var event = event(data, SysAuditObjectType.SPACE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "s")
                .isEqualTo("$.data.from", "a")
                .isEqualTo("$.data.to", "b");
    }

    @Test
    void spaceUpdated() {
        var data = SpaceUpdatedData.builder().name("s").build();
        var event = event(data, SysAuditObjectType.SPACE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.name", "s");
    }

    @Test
    void spaceVisibilityChanged() {
        var data = SpaceVisibilityChangedData.builder()
                .name("s").from(Visibility.PUBLIC).to(Visibility.PRIVATE).build();
        var event = event(data, SysAuditObjectType.SPACE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.from", Visibility.PUBLIC.name())
                .isEqualTo("$.data.to", Visibility.PRIVATE.name());
    }

    @Test
    void systemRunnerCreated() {
        var data = SystemRunnerCreatedData.builder().runnerId(9L).build();
        var event = event(data, SysAuditObjectType.RUNNER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.runnerId", 9L);
    }

    @Test
    void systemRunnerDeleted() {
        var data = SystemRunnerDeletedData.builder().runnerId(9L).build();
        var event = event(data, SysAuditObjectType.RUNNER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.runnerId", 9L);
    }

    @Test
    void systemRunnerStatusChanged() {
        var data = SystemRunnerStatusChangedData.builder().runnerId(9L).build();
        var event = event(data, SysAuditObjectType.RUNNER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.runnerId", 9L);
    }

    @Test
    void systemRunnerTokenRenewed() {
        var data = SystemRunnerTokenRenewedData.builder().runnerId(9L).build();
        var event = event(data, SysAuditObjectType.RUNNER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.runnerId", 9L);
    }

    @Test
    void systemRunnerUpdated() {
        var data = SystemRunnerUpdatedData.builder().runnerId(9L).build();
        var event = event(data, SysAuditObjectType.RUNNER);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.runnerId", 9L);
    }

    @Test
    void systemVariableCreated() {
        var data = SystemVariableCreatedData.builder().key("TOKEN").masked(true).build();
        var event = event(data, SysAuditObjectType.SYSTEM_VARIABLE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.key", "TOKEN")
                .isEqualTo("$.data.masked", true);
    }

    @Test
    void systemVariableDeleted() {
        var data = SystemVariableDeletedData.builder().key("TOKEN").build();
        var event = event(data, SysAuditObjectType.SYSTEM_VARIABLE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.key", "TOKEN");
    }

    @Test
    void systemVariableUpdated() {
        var data = SystemVariableUpdatedData.builder().key("TOKEN").masked(true).build();
        var event = event(data, SysAuditObjectType.SYSTEM_VARIABLE);

        assertConnectivity(event);
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.data.key", "TOKEN")
                .isEqualTo("$.data.masked", true);
    }
}
