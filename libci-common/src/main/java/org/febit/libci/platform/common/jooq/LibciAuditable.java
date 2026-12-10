/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.jooq;

import org.febit.boot.auth.AuthSubject;
import org.febit.boot.model.IAuditable;

import org.febit.libci.platform.common.util.Millis;

public interface LibciAuditable extends IAuditable {

    default void created(AuthSubject auth) {
        var code = auth.identifier();
        var now = Millis.now();
        setCreatedAt(now);
        setUpdatedAt(now);
        setCreatedBy(code);
        setUpdatedBy(code);
    }

    default void updated(AuthSubject auth) {
        var code = auth.identifier();
        var now = Millis.now();
        setUpdatedAt(now);
        setUpdatedBy(code);
    }
}
