/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.credential;

import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
public class IssuedCredentialVO {

    @Nullable
    private Long id;
    @Nullable
    private String name;
    @Nullable
    private IssuedCredentialSubjectType subjectType;
    @Nullable
    private String subjectId;
    @Nullable
    private IssuedCredentialScope scopeType;
    @Nullable
    private String scopeId;
    @Nullable
    private Instant expiresAt;

    public static IssuedCredentialVO of(IssuedCredentialPO po) {
        var vo = new IssuedCredentialVO();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setSubjectType(po.getSubjectType());
        vo.setSubjectId(po.getSubjectId());
        vo.setScopeType(po.getScopeType());
        vo.setScopeId(po.getScopeId());
        vo.setExpiresAt(po.getExpiresAt());
        return vo;
    }
}
