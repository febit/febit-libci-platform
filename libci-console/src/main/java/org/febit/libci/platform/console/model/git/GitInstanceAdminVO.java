/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.git.GitInstanceBaseUrls;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitInstanceQuickLinkReadiness;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "slug",
        "name",
})
public class GitInstanceAdminVO {

    private Long id;
    private String slug;
    private Boolean enabled;
    private GitInstanceKind kind;
    private String name;
    private GitInstanceBaseUrls baseUrls;
    @Nullable
    private String cmdbUid;
    @Nullable
    private Boolean quickLinkEnabled;
    private boolean quickLinkReady;
    @Schema(description = "Configured state only; secrets are never returned")
    @Nullable
    private GitInstanceAdminCredentialVO adminCredential;
    @Schema(description = "Configured state only; secrets are never returned")
    @Nullable
    private GitInstanceOauthCredentialVO oauthCredential;
    @Schema(description = "Configured state only; secrets are never returned")
    @Nullable
    private GitInstanceQuickLinkConfigVO quickLinkConfig;
    @Nullable
    private String description;
    @Nullable
    private String createdBy;
    @Nullable
    private String updatedBy;
    @Nullable
    private Instant deletedAt;
    private Instant createdAt;
    private Instant updatedAt;

    public static GitInstanceAdminVO of(GitInstancePO po, @Nullable String oauthRedirectUri) {
        var vo = new GitInstanceAdminVO();
        vo.setId(po.getId());
        vo.setSlug(po.getSlug());
        vo.setEnabled(po.getEnabled());
        vo.setKind(po.getKind());
        vo.setName(po.getName());
        vo.setBaseUrls(po.getBaseUrls());
        vo.setCmdbUid(po.getCmdbUid());
        vo.setQuickLinkEnabled(po.getQuickLinkEnabled());
        vo.setQuickLinkReady(GitInstanceQuickLinkReadiness.isReady(
                po.getKind(),
                po.getAdminCredential(),
                po.getOauthCredential(),
                po.getQuickLinkConfig()
        ));
        if (po.getKind().isGitea()) {
            vo.setAdminCredential(GitInstanceAdminCredentialVO.of(po.getAdminCredential()));
            vo.setQuickLinkConfig(GitInstanceQuickLinkConfigVO.of(po.getQuickLinkConfig()));
        }
        vo.setOauthCredential(GitInstanceOauthCredentialVO.of(po.getOauthCredential(), oauthRedirectUri));
        vo.setDescription(po.getDescription());
        vo.setCreatedBy(po.getCreatedBy());
        vo.setUpdatedBy(po.getUpdatedBy());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setDeletedAt(po.getDeletedAt());
        return vo;
    }
}
