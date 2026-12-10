/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.iam;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TIssuedCredential;

import java.time.Instant;

@lombok.Getter
public class IssuedCredentialOrderMapping {

    @CriterionMapping(TIssuedCredential.Columns.ID)
    private Long id;
    @CriterionMapping(TIssuedCredential.Columns.EXPIRES_AT)
    private Instant expiresAt;
    @CriterionMapping(TIssuedCredential.Columns.CREATED_AT)
    private Instant createdAt;
}
