/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.ci.CiVariableKind;
import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.jmodel.po.CiVariablePO;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
})
public class CiVariableVO {

    private Long id;
    private CiVariableScope scope;
    @Nullable
    private Long projectId;
    @Nullable
    private Long gitRepoId;
    private CiVariableKind kind;
    private String key;
    @Schema(description = "Plaintext only when explicitly requested by a privileged caller")
    @Nullable
    private SecretString rawValue;
    @Nullable
    private String namespace;
    @Nullable
    private Boolean isProtected;
    @Nullable
    private Boolean isMasked;
    @Nullable
    private Boolean isRaw;
    @Nullable
    private Boolean isHidden;
    @Nullable
    private String description;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;

    /** Sealed ciphertext for a masked, non-hidden variable; never serialized. */
    @JsonIgnore
    @Nullable
    private CipherPayload sealed;

    public static CiVariableVO ofMarked(CiVariablePO po) {
        var vo = new CiVariableVO();
        vo.setId(po.getId());
        vo.setScope(po.getScope());
        vo.setProjectId(po.getProjectId());
        vo.setGitRepoId(po.getGitRepoId());
        vo.setKind(po.getKind());
        vo.setKey(po.getKey());
        // Hidden variables never echo plaintext, regardless of how the value is stored.
        vo.setRawValue(Boolean.TRUE.equals(po.getHidden()) || Boolean.TRUE.equals(po.getMasked())
                ? null
                : SecretString.ofNullable(po.getRawValue()));
        vo.setNamespace(po.getNamespace());
        vo.setIsProtected(po.getProtected());
        vo.setIsMasked(po.getMasked());
        vo.setIsRaw(po.getRaw());
        vo.setIsHidden(po.getHidden());
        vo.setDescription(po.getDescription());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setCreatedBy(po.getCreatedBy());
        vo.setUpdatedBy(po.getUpdatedBy());
        if (Boolean.TRUE.equals(po.getMasked()) && !Boolean.TRUE.equals(po.getHidden())) {
            vo.setSealed(po.getEncryptedValue());
        }
        return vo;
    }

    @JsonIgnore
    @Nullable
    public CipherPayload getSealed() {
        return sealed;
    }
}
