/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.credential;

import org.febit.libci.platform.common.domain.iam.IssuedCredentialIssuance;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;

public interface IssuedCredentialRegistry {

    Long nextId();

    /**
     * Records a standalone credential. Multiple active credentials may share the same subject.
     * The issuance must not carry a rotation group; use {@link #supersede} for generational credentials.
     */
    void register(Long id, IssuedCredentialIssuance issuance);

    /**
     * Records a generational credential, revoking the active credential in the same rotation group first.
     * The issuance must carry a rotation group derived from its subject. The unique index on (rotation_group)
     * where active is the database-level guard: a concurrent supersede is reported as a rotation conflict
     * instead of leaving two actives.
     */
    void supersede(Long id, IssuedCredentialIssuance issuance);

    /** Revokes a single credential by its id. */
    boolean revoke(Long id);

    /** Revokes every active credential of a subject, regardless of rotation group. */
    int revokeBySubject(IssuedCredentialSubjectType subjectType, String subjectId);

    /** Revokes every active credential in a scope, regardless of subject or rotation group. */
    int revokeByScope(IssuedCredentialScope scopeType, String scopeId);
}
