/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.iam;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.jmodel.table.TIssuedCredential;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(IssuedCredentialOrderMapping.class)
public class IssuedCredentialFilter implements SearchForm {

    @Nullable
    @Size(max = 120)
    @Keyword(value = {
            TIssuedCredential.Columns.NAME,
    }, ignoreCase = true)
    private String q;

    @Nullable
    @IsNotNull(TIssuedCredential.Columns.REVOKED_AT)
    private Boolean revoked = Boolean.FALSE;

    @Nullable
    @Equals(TIssuedCredential.Columns.SUBJECT_TYPE)
    private IssuedCredentialSubjectType subjectType;

    @Nullable
    @Size(max = 64)
    @Equals(TIssuedCredential.Columns.SUBJECT_ID)
    private String subjectId;

    @Nullable
    @Size(max = 128)
    @Equals(TIssuedCredential.Columns.ROTATION_GROUP)
    private String rotationGroup;

    @Nullable
    @Equals(TIssuedCredential.Columns.SCOPE_TYPE)
    private IssuedCredentialScope scopeType;

    @Nullable
    @Size(max = 128)
    @Equals(TIssuedCredential.Columns.SCOPE_ID)
    private String scopeId;

    @Nullable
    @Size(max = 64)
    @Equals(TIssuedCredential.Columns.SIGNING_KEY_ID)
    private String signingKeyId;

}
