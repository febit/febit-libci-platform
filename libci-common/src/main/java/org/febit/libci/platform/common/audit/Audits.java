/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.audit;

import org.febit.libci.platform.common.domain.audit.SysAuditEvent;

public interface Audits {

    void publish(SysAuditEvent.Builder builder);

    void publishAfterCommit(SysAuditEvent.Builder builder);
}
