/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.iam;

import com.fasterxml.jackson.annotation.JsonIgnore;

import org.febit.libci.platform.common.credential.CredentialUsage;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.console.model.aware.GitRepoAware;
import org.febit.libci.platform.console.model.aware.ProjectAware;
import org.febit.libci.platform.console.model.aware.RunnerAware;
import org.febit.libci.platform.console.model.lite.GitRepoLiteVO;
import org.febit.libci.platform.console.model.lite.ProjectLiteVO;
import org.febit.libci.platform.console.model.lite.RunnerLiteVO;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
public class IssuedCredentialAdminVO implements ProjectAware, GitRepoAware, RunnerAware {

    @Nullable
    private Long id;
    @Nullable
    private IssuedCredentialSubjectType subjectType;
    @Nullable
    private String subjectId;
    @Nullable
    private String rotationGroup;
    @Nullable
    private IssuedCredentialScope scopeType;
    @Nullable
    private String scopeId;
    @Nullable
    private String name;
    @Nullable
    private Instant expiresAt;
    @Nullable
    private String signingKeyId;
    @Nullable
    private Instant createdAt;
    @Nullable
    private String createdBy;
    @Nullable
    private Instant revokedAt;
    @Nullable
    private String revokedBy;
    @Nullable
    private Instant lastUsedAt;
    @Nullable
    private Long hitsLastHour;
    @Nullable
    private ProjectLiteVO project;
    @Nullable
    private GitRepoLiteVO gitRepo;
    @Nullable
    private RunnerLiteVO runner;

    public static IssuedCredentialAdminVO of(IssuedCredentialPO po) {
        return of(po, null);
    }

    public static IssuedCredentialAdminVO of(IssuedCredentialPO po, @Nullable CredentialUsage usage) {
        var lastUsedMs = usage == null ? 0L : usage.lastUsedMs();
        var vo = new IssuedCredentialAdminVO();
        vo.setId(po.getId());
        vo.setSubjectType(po.getSubjectType());
        vo.setSubjectId(po.getSubjectId());
        vo.setRotationGroup(po.getRotationGroup());
        vo.setScopeType(po.getScopeType());
        vo.setScopeId(po.getScopeId());
        vo.setName(po.getName());
        vo.setExpiresAt(po.getExpiresAt());
        vo.setSigningKeyId(po.getSigningKeyId());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setCreatedBy(po.getCreatedBy());
        vo.setRevokedAt(po.getRevokedAt());
        vo.setRevokedBy(po.getRevokedBy());
        vo.setLastUsedAt(lastUsedMs <= 0 ? null : Instant.ofEpochMilli(lastUsedMs));
        vo.setHitsLastHour(usage == null ? null : usage.hitsLastHour());
        return vo;
    }

    @JsonIgnore
    @Override
    @Nullable
    public Long getProjectId() {
        return scopeType == IssuedCredentialScope.PROJECT ? parseId(scopeId) : null;
    }

    @JsonIgnore
    @Override
    @Nullable
    public Long getGitRepoId() {
        return scopeType == IssuedCredentialScope.GIT_REPO ? parseId(scopeId) : null;
    }

    @JsonIgnore
    @Override
    @Nullable
    public Long getRunnerId() {
        return subjectType == IssuedCredentialSubjectType.RUNNER ? parseId(subjectId) : null;
    }

    @Nullable
    private static Long parseId(@Nullable String value) {
        return value == null ? null : Long.valueOf(value);
    }
}
