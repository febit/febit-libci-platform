/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console;

import org.febit.lang.jackson.JacksonUtils;
import org.mockito.ArgumentCaptor;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.operation.ActorType;

import lombok.experimental.UtilityClass;

import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.verify;

@UtilityClass
public class EventAssertions {

    public static ProjectActivityEvent captureActivity(Activities activities) {
        var captor = ArgumentCaptor.forClass(ProjectActivityEvent.Builder.class);
        verify(activities).publish(captor.capture());
        return captor.getValue().build();
    }

    public static ProjectActivityEvent captureActivityAfterCommit(Activities activities) {
        var captor = ArgumentCaptor.forClass(ProjectActivityEvent.Builder.class);
        verify(activities).publishAfterCommit(captor.capture());
        return captor.getValue().build();
    }

    public static SysAuditEvent captureAudit(Audits audits) {
        var captor = ArgumentCaptor.forClass(SysAuditEvent.Builder.class);
        verify(audits).publish(captor.capture());
        return captor.getValue().build();
    }

    public static SysAuditEvent captureAuditAfterCommit(Audits audits) {
        var captor = ArgumentCaptor.forClass(SysAuditEvent.Builder.class);
        verify(audits).publishAfterCommit(captor.capture());
        return captor.getValue().build();
    }

    public static void assertActivity(
            ProjectActivityEvent event,
            ProjectActivityType expectedType,
            Long expectedProjectId,
            Class<?> expectedDataType
    ) {
        assertEquals(expectedType, event.eventType());
        assertEquals(expectedProjectId, event.projectId());
        assertInstanceOf(expectedDataType, event.data());
    }

    public static void assertAudit(SysAuditEvent event, SysAuditType expectedType, Class<?> expectedDataType) {
        assertEquals(expectedType, event.eventType());
        assertInstanceOf(expectedDataType, event.data());
    }

    public static void assertConnectivity(ProjectActivityEvent event) {
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isNotNull("$.data")
                .isEqualTo("$.projectId", event.projectId())
                .isNotNull("$.eventType")
                .isEqualTo("$.objectType", event.objectType().name())
                .isEqualTo("$.actor.type", ActorType.USER.name())
                .isEqualTo("$.data.type", event.eventType().name());
    }

    public static void assertConnectivity(SysAuditEvent event) {
        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isNotNull("$.data")
                .isNotNull("$.eventType")
                .isEqualTo("$.objectType", event.objectType().name())
                .isEqualTo("$.actor.type", ActorType.USER.name())
                .isEqualTo("$.data.type", event.eventType().name());
    }
}
