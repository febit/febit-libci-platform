/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.mq;

import org.apache.commons.lang3.StringUtils;
import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.auth.SubjectIds;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.*;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.web.ActorKeys;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.webhook.repository.dao.GitRepoDao;
import org.febit.libci.platform.workflow.client.WfPipelineApi;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;

import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PipelineTriggerEventListenerTest {

    private static final Long REPO_ID = 9101L;
    private static final UUID EVENT_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";
    private static final String DELIVERY_ID = "delivery-1";

    @Mock
    private WfPipelineApi workflowApi;
    @Mock
    private GitRepoDao gitRepoDao;

    @InjectMocks
    private PipelineTriggerEventListener listener;

    @Nullable
    private Actor scopedActor;

    @BeforeEach
    void setUp() {
        var repo = new GitRepoPO();
        repo.setId(REPO_ID);
        lenient().when(gitRepoDao.findById(REPO_ID)).thenReturn(repo);
    }

    private static PushEvent event(GitEventKind action, @Nullable String commitSha, boolean protectedContext) {
        return event(action, commitSha, protectedContext, EventActor.builder().login("alice").build());
    }

    private static PushEvent event(
            GitEventKind action, @Nullable String commitSha, boolean protectedContext, EventActor sender) {
        var context = EventContext.builder()
                .traceId(EVENT_ID)
                .deliveryId(DELIVERY_ID)
                .version(EventContext.V1)
                .provider(GitInstanceKind.GITEA_CE)
                .repository(Repository.builder().id(REPO_ID).fullPath("acme/demo").build())
                .webhookId(61L)
                .sender(sender)
                .action(action)
                .protectedContext(protectedContext)
                .build();
        return PushEvent.builder()
                .context(context)
                .branch(new Ref("refs/heads/main", commitSha))
                .totalCommits(1)
                .build();
    }

    private static Message messageOf(GitEvent event) {
        var props = new MessageProperties();
        props.setMessageId("msg-1");
        var sender = event.sender();
        var login = StringUtils.firstNonBlank(sender.login(), sender.name(), sender.email());
        if (login != null) {
            props.setHeader(ActorKeys.HEADER_NAME, Actors.encode(new ActorImpl(
                    ActorType.EXTERNAL, SubjectIds.of(SubjectKind.EXTERNAL, login), null
            )));
        }
        var form = PipelineTriggerParams.builder()
                .gitRepoId(event.gitRepoId())
                .ref(event.ref())
                .commitSha(event.commitSha())
                .source(event.kind().source())
                .protectedContext(event.context().protectedContext())
                .traceId(event.traceId().toString())
                .traceIdExclusive(true)
                .deliveryId(event.context().deliveryId())
                .kind(event.kind())
                .event(event)
                .build();
        return new Message(JacksonUtils.jsonify(form).getBytes(StandardCharsets.UTF_8), props);
    }

    private static Message malformedMessage() {
        return new Message("{not-json".getBytes(StandardCharsets.UTF_8), new MessageProperties());
    }

    @Test
    void on_discardsUnparseableMessage() {
        listener.on(malformedMessage());

        verifyNoInteractions(workflowApi);
    }

    @Test
    void on_discardsTriggerForUnlinkedRepo() {
        when(gitRepoDao.findById(REPO_ID)).thenReturn(null);

        assertDoesNotThrow(() -> listener.on(messageOf(event(GitEventKind.PUSH, SHA, false))));

        verifyNoInteractions(workflowApi);
    }

    @Test
    void on_discardsTriggerForArchivedRepo() {
        var repo = new GitRepoPO();
        repo.setId(REPO_ID);
        repo.setArchived(true);
        when(gitRepoDao.findById(REPO_ID)).thenReturn(repo);

        assertDoesNotThrow(() -> listener.on(messageOf(event(GitEventKind.PUSH, SHA, false))));

        verifyNoInteractions(workflowApi);
    }

    @Test
    void on_triggersWorkflowForPushEvent() {
        when(workflowApi.trigger(any())).thenReturn(IResponse.ok(PipelineStub.of(7L)));

        listener.on(messageOf(event(GitEventKind.PUSH, SHA, true)));

        var captor = ArgumentCaptor.forClass(PipelineTriggerParams.class);
        verify(workflowApi).trigger(captor.capture());
        var form = captor.getValue();
        assertEquals(REPO_ID, form.gitRepoId());
        assertEquals("refs/heads/main", form.ref());
        assertEquals(SHA, form.commitSha());
        assertEquals(PipelineSource.PUSH, form.source());
        assertEquals(Boolean.TRUE, form.protectedContext());
        assertEquals(EVENT_ID.toString(), form.traceId());
        assertEquals(Boolean.TRUE, form.traceIdExclusive());
        assertEquals(DELIVERY_ID, form.deliveryId());
        assertEquals(GitEventKind.PUSH, form.kind());
        assertNotNull(form.event());
    }

    @Test
    void on_mapsMergeRequestActionToMergeRequestSource() {
        when(workflowApi.trigger(any())).thenReturn(IResponse.ok(PipelineStub.of(7L)));

        listener.on(messageOf(event(GitEventKind.MERGE_REQUEST_OPENED, SHA, false)));

        var captor = ArgumentCaptor.forClass(PipelineTriggerParams.class);
        verify(workflowApi).trigger(captor.capture());
        assertEquals(PipelineSource.MERGE_REQUEST_EVENT, captor.getValue().source());
    }

    @Test
    void on_triggersWithoutActorScopeWhenActorHeaderIsMalformed() {
        when(workflowApi.trigger(any())).thenAnswer(invocation -> {
            scopedActor = Actors.SCOPE.get().orElse(null);
            return IResponse.ok(PipelineStub.of(7L));
        });
        var message = messageOf(event(GitEventKind.PUSH, SHA, false));
        message.getMessageProperties().setHeader(ActorKeys.HEADER_NAME, "not-base64@@@");

        listener.on(message);

        assertNull(scopedActor);
        verify(workflowApi).trigger(any());
    }

    @Test
    void on_scopesActorFromEventSender() {
        when(workflowApi.trigger(any())).thenAnswer(invocation -> {
            scopedActor = Actors.SCOPE.get().orElse(null);
            return IResponse.ok(PipelineStub.of(7L));
        });

        listener.on(messageOf(event(GitEventKind.PUSH, SHA, false)));

        var actor = assertInstanceOf(Actor.class, scopedActor);
        assertEquals("external:alice", actor.identifier());
        assertEquals(ActorType.EXTERNAL, actor.type());
        assertNull(actor.sourceIp());
    }

    @Test
    void on_clearsActorScopeAfterTrigger() {
        when(workflowApi.trigger(any())).thenReturn(IResponse.ok(PipelineStub.of(7L)));

        listener.on(messageOf(event(GitEventKind.PUSH, SHA, false)));

        assertTrue(Actors.SCOPE.get().isEmpty());
    }

    @Test
    void on_triggersWithoutActorScopeWhenSenderHasNoUsableName() {
        when(workflowApi.trigger(any())).thenAnswer(invocation -> {
            scopedActor = Actors.SCOPE.get().orElse(null);
            return IResponse.ok(PipelineStub.of(7L));
        });

        listener.on(messageOf(event(GitEventKind.PUSH, SHA, false, EventActor.builder().build())));

        assertNull(scopedActor);
        verify(workflowApi).trigger(any());
    }

    @TableTest("""
        Scenario               | status | code
        bad request            | 400    | BAD_REQUEST
        validation failure     | 400    | ILLEGAL_ARG
        missing input variable | 400    | WORKFLOW_PLAN_INPUTS_VAR_REQUIRED
        unknown client code    | 400    | NEW_CLIENT_REJECTION
        unauthorized           | 401    | UNAUTHORIZED
        forbidden              | 403    | FORBIDDEN
        resource missing       | 404    | NOT_FOUND
        pipeline state missing | 404    | LIFECYCLE_PIPELINE_NOT_FOUND
        payload too large      | 413    | WEBHOOK_PAYLOAD_TOO_LARGE
        empty plan             | 422    | WORKFLOW_PLAN_EMPTY
        invalid profile        | 422    | WORKFLOW_PROFILE_INVALID
        already initialized    | 422    | LIFECYCLE_PIPELINE_ALREADY_INITIALIZED
        state disallows action | 422    | LIFECYCLE_PIPELINE_DISALLOWED_BY_STATE
        """)
    void on_discardsCallerFailure(int status, String code) {
        when(workflowApi.trigger(any())).thenReturn(IResponse.<PipelineStub>failed(status, code, "rejected"));

        assertDoesNotThrow(() -> listener.on(messageOf(event(GitEventKind.PUSH, SHA, false))));
    }

    @TableTest("""
        Scenario              | status | code
        request timeout       | 408    | REQUEST_TIMEOUT
        plan conflict         | 409    | WORKFLOW_PLAN_CONFLICT
        state race            | 409    | LIFECYCLE_PIPELINE_STATE_CONFLICT
        cas conflict          | 409    | LIFECYCLE_PIPELINE_CAS_FAILED
        stage not ready       | 409    | LIFECYCLE_STAGE_NOT_READY
        too early             | 425    | TOO_EARLY
        rate limited          | 429    | RATE_LIMITED
        server failure        | 500    | SYSTEM
        job plan inconsistent | 500    | LIFECYCLE_JOB_PLAN_INCONSISTENT
        unknown server code   | 500    | NEW_SERVER_FAILURE
        bad gateway           | 502    | UPSTREAM_UNAVAILABLE
        runtime unreadable    | 503    | LIFECYCLE_PIPELINE_RUNTIME_UNREADABLE
        gateway timeout       | 504    | UPSTREAM_TIMEOUT
        missing code          | 500    |
        blank code            | 500    | ""
        """)
    void on_requeuesNonPermanentStatus(int status, String code) {
        when(workflowApi.trigger(any())).thenReturn(IResponse.<PipelineStub>failed(status, code, "failed"));

        assertThrows(IllegalStateException.class,
                () -> listener.on(messageOf(event(GitEventKind.PUSH, SHA, false))));
    }

    @Test
    void on_requeuesUnrecognizedStatus() {
        when(workflowApi.trigger(any())).thenReturn(IResponse.<PipelineStub>failed(418, "UNKNOWN_CODE", "failed"));

        assertThrows(IllegalStateException.class,
                () -> listener.on(messageOf(event(GitEventKind.PUSH, SHA, false))));
    }

    @Test
    void on_classifiesByStatusNotCode() {
        when(workflowApi.trigger(any()))
                .thenReturn(IResponse.<PipelineStub>failed(422, "WORKFLOW_PLAN_EMPTY", "empty"))
                .thenReturn(IResponse.<PipelineStub>failed(500, "WORKFLOW_PLAN_EMPTY", "empty"));

        assertDoesNotThrow(() -> listener.on(messageOf(event(GitEventKind.PUSH, SHA, false))));
        assertThrows(IllegalStateException.class,
                () -> listener.on(messageOf(event(GitEventKind.PUSH, SHA, false))));
    }

    @Test
    void on_requeuesWithDiagnosticFailure() {
        when(workflowApi.trigger(any()))
                .thenReturn(IResponse.<PipelineStub>failed(503, "LIFECYCLE_PIPELINE_RUNTIME_UNREADABLE", "retry later"));

        assertThatThrownBy(() -> listener.on(messageOf(event(GitEventKind.PUSH, SHA, false))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("LIFECYCLE_PIPELINE_RUNTIME_UNREADABLE")
                .hasMessageContaining("503");
    }

    @Test
    void on_requeuesWhenCallThrows() {
        when(workflowApi.trigger(any())).thenThrow(new RuntimeException("down"));

        assertThrows(RuntimeException.class,
                () -> listener.on(messageOf(event(GitEventKind.PUSH, SHA, false))));
    }
}
