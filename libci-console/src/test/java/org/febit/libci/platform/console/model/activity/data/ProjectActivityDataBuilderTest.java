/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.activity.data;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.activity.ProjectActivityObjectType;
import org.febit.libci.platform.common.domain.operation.ObjectRef;

import static org.junit.jupiter.api.Assertions.*;

class ProjectActivityDataBuilderTest {

    @Test
    void toEventCarriesDataAndObjectRef() {
        var builder = ProjectCreatedData.builder()
                .name("proj")
                .visibility(Visibility.PUBLIC);
        var data = builder.build();

        var event = builder.toEvent(7L, ObjectRef.of("11", "proj")).build();

        assertEquals(7L, event.projectId());
        assertEquals(data.type(), event.eventType());
        assertEquals(ProjectActivityObjectType.PROJECT, event.objectType());
        assertEquals("11", event.objectId());
        assertEquals("proj", event.objectLabel());
        assertEquals(data, event.data());
    }

    @Test
    void toEventLeavesActorUnset() {
        var event = ProjectCreatedData.builder()
                .name("proj")
                .visibility(Visibility.PRIVATE)
                .toEvent(7L, ObjectRef.of("11", "proj"))
                .build();

        assertNull(event.actor());
    }
}
