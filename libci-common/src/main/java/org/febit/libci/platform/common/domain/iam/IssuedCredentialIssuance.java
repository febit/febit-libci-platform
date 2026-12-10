/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.iam;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Locale;

@lombok.Builder(
        builderClassName = "Builder"
)
public record IssuedCredentialIssuance(
        @lombok.NonNull IssuedCredentialSubjectType subjectType,
        @lombok.NonNull String subjectId,
        @Nullable String rotationGroup,
        @Nullable IssuedCredentialScope scopeType,
        @Nullable String scopeId,
        @lombok.NonNull String name,
        @lombok.NonNull Instant expiresAt,
        @Nullable String signingKeyId
) {

    /** Derives the rotation-group key from a subject: generations of one identity supersede each other. */
    public static String rotationGroupOf(IssuedCredentialSubjectType subjectType, String subjectId) {
        return subjectType.name().toLowerCase(Locale.ROOT) + ":" + subjectId;
    }
}
