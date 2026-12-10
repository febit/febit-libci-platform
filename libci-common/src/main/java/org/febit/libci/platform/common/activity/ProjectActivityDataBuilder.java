/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.activity;

import org.febit.libci.platform.common.domain.activity.ProjectActivityData;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.operation.ObjectRef;

public interface ProjectActivityDataBuilder {

    ProjectActivityData build();

    default ProjectActivityEvent.Builder toEvent(long projectId, ObjectRef ref) {
        var data = this.build();
        var type = data.type();
        return ProjectActivityEvent.builder()
                .projectId(projectId)
                .eventType(type)
                .objectType(type.objectType())
                .objectId(ref.id())
                .objectLabel(ref.label())
                .data(data);
    }
}
