/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.credential;

import org.febit.boot.util.AuthErrors;

import org.febit.libci.platform.common.domain.auth.AppAuth;

import org.jspecify.annotations.Nullable;

import java.util.Collection;

/**
 * Revocation and expiry live only in the ledger row: they never travel inside the token, so a revoked credential
 * stays cryptographically valid until {@code exp}.
 */
public interface IssuedCredentialChecker {

    boolean isActive(Long credentialId);

    /**
     * Drop cached active decisions after a ledger revocation or rotation.
     */
    void invalidate(Long credentialId);

    default void invalidate(Collection<Long> credentialIds) {
        credentialIds.forEach(this::invalidate);
    }

    @Nullable
    default Long requireActive(AppAuth auth) {
        var attrs = auth.attrs();
        var credentialId = attrs == null ? null : attrs.credentialId();
        if (credentialId != null && !isActive(credentialId)) {
            throw AuthErrors.INVALID_TOKEN.exception(
                    "Token credential is no longer active: credentialId=" + credentialId
            );
        }
        return credentialId;
    }
}
