/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.audit;

import org.febit.libci.platform.common.domain.audit.SysAuditData;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.operation.ObjectRef;

public interface SysAuditDataBuilder {

    SysAuditData build();

    default SysAuditEvent.Builder toEvent(ObjectRef ref) {
        var data = this.build();
        var type = data.type();
        return SysAuditEvent.builder()
                .eventType(type)
                .objectType(type.objectType())
                .objectId(ref.id())
                .objectLabel(ref.label())
                .data(data);
    }
}
