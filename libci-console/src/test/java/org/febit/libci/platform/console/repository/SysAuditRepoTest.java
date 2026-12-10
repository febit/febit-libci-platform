/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.OperationAction;
import org.febit.libci.platform.common.domain.operation.OperationOutcome;
import org.febit.libci.platform.common.domain.operation.OperationSeverity;
import org.febit.libci.platform.console.assembler.SubjectNames;
import org.febit.libci.platform.console.model.audit.SysAuditFilter;
import org.febit.libci.platform.console.model.audit.data.LoginFailedData;
import org.febit.libci.platform.console.model.audit.data.PermissionGrantedData;
import org.febit.libci.platform.console.model.audit.data.SystemRunnerCreatedData;
import org.febit.libci.platform.console.repository.dao.SysAuditDao;
import org.febit.libci.platform.jmodel.po.SysAuditPO;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SysAuditRepoTest {

    @Mock
    private SysAuditDao dao;
    @Mock
    private SubjectNames subjectNames;

    @InjectMocks
    private SysAuditRepo repo;

    @Captor
    private ArgumentCaptor<SysAuditPO> poCaptor;

    @Test
    void derivesSeverityAndDimensionsFromType() {
        var type = SysAuditType.PERMISSION_GRANTED;

        repo.save(SysAuditEvent.builder()
                .eventType(type)
                .objectType(type.objectType())
                .actor(new ActorImpl(ActorType.USER, "user:7", null))
                .objectId("7")
                .objectLabel("alice")
                .data(PermissionGrantedData.builder()
                        .permissions(List.of("libci:any:admin"))
                        .build())
                .build());

        verify(dao).insert(poCaptor.capture());
        var po = poCaptor.getValue();
        assertEquals(OperationSeverity.CRITICAL, po.getSeverity());
        assertEquals(OperationAction.UPDATE, po.getAction());
        assertEquals(OperationOutcome.SUCCESS, po.getOutcome());
        assertEquals("user:7", po.getActorRef());
        assertThat(po.getData()).containsEntry("permissions", List.of("libci:any:admin"));
    }

    @Test
    void unauthenticatedActionLeavesTheActorColumnsEmpty() {
        var type = SysAuditType.AUTH_LOGIN_FAILED;

        repo.save(SysAuditEvent.builder()
                .eventType(type)
                .objectType(type.objectType())
                .objectLabel("ghost")
                .data(LoginFailedData.builder()
                        .username("ghost")
                        .reason(LoginFailedData.Reason.NOT_FOUND)
                        .build())
                .build());

        verify(dao).insert(poCaptor.capture());
        var po = poCaptor.getValue();
        assertNull(po.getActorType());
        assertNull(po.getActorRef());
        assertEquals(OperationSeverity.ELEVATED, po.getSeverity());
        assertEquals(OperationOutcome.FAILURE, po.getOutcome());
    }

    @Test
    void actionWithoutACallerLeavesTheActorColumnsEmpty() {
        var type = SysAuditType.SYSTEM_RUNNER_CREATED;

        repo.save(SysAuditEvent.builder()
                .eventType(type)
                .objectType(type.objectType())
                .objectId("42")
                .objectLabel("runner-42")
                .data(SystemRunnerCreatedData.builder().runnerId(42L).build())
                .build());

        verify(dao).insert(poCaptor.capture());
        var po = poCaptor.getValue();
        assertNull(po.getActorType());
        assertNull(po.getActorRef());
        verifyNoInteractions(subjectNames);
    }

    @Test
    void externalActorIsNamedByIdentityWithoutAnAccountLookup() {
        var type = SysAuditType.SYSTEM_RUNNER_CREATED;

        repo.save(SysAuditEvent.builder()
                .eventType(type)
                .objectType(type.objectType())
                .actor(new ActorImpl(ActorType.EXTERNAL, "external:octocat", null))
                .objectId("3")
                .objectLabel("runner-3")
                .data(SystemRunnerCreatedData.builder().runnerId(3L).build())
                .build());

        verify(dao).insert(poCaptor.capture());
        var po = poCaptor.getValue();
        assertEquals("external:octocat", po.getActorRef());
        verifyNoInteractions(subjectNames);
    }

    @Test
    void searchReturnsTheStoredActorRef() {
        var po = new SysAuditPO();
        po.setId(UUID.randomUUID());
        po.setActorType(ActorType.USER);
        po.setActorRef("user:7");
        var form = new SysAuditFilter();
        when(dao.keyset(5, form)).thenReturn(List.of(po));

        var page = repo.search(5, form);

        assertThat(page.rows()).hasSize(1);
        assertThat(page.rows().getFirst().getActorRef()).isEqualTo("user:7");
        verifyNoInteractions(subjectNames);
    }
}
